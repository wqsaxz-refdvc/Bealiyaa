package com.smartpolice.warning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.warning.constant.WarnConstants;
import com.smartpolice.warning.dto.WarnRuleQuery;
import com.smartpolice.warning.dto.WarnRuleSaveRequest;
import com.smartpolice.warning.engine.MetricComparator;
import com.smartpolice.warning.engine.RuleExecutorRegistry;
import com.smartpolice.warning.engine.WarnRuleCache;
import com.smartpolice.warning.entity.WarnRule;
import com.smartpolice.warning.mapper.WarnRuleMapper;
import com.smartpolice.warning.scheduler.WarningJobScheduler;
import com.smartpolice.warning.service.WarnRuleService;
import com.smartpolice.warning.vo.WarnRuleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 预警规则服务实现。
 *
 * <p>规则是「配置即生效」的：保存、删除、启停成功后同步清理 Redis 规则缓存并重调度 Quartz 任务；
 * 校验不通过（规则类型未知、运算符非法、Cron 非法等）在写库前就返回明确的 400 错误。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WarnRuleServiceImpl implements WarnRuleService {

    private static final Set<String> SCOPE_TYPES = Set.of(
            WarnConstants.SCOPE_ALL, WarnConstants.SCOPE_DEPT, WarnConstants.SCOPE_PLACE_TYPE);

    private static final Set<String> LEVELS = Set.of(
            WarnConstants.LEVEL_LOW, WarnConstants.LEVEL_MEDIUM, WarnConstants.LEVEL_HIGH, WarnConstants.LEVEL_CRITICAL);

    /**
     * 规则类型与指标键的对应关系，与各执行器解释的语义保持一致；
     * 保存规则时提前拦截「类型和指标不匹配」的配置，避免规则保存成功却永远不会命中。
     * 新增执行器时可在此补充，不补充也不影响运行（执行器会对不支持的指标打警告日志并跳过）。
     */
    private static final Map<String, Set<String>> RULE_TYPE_METRICS = Map.of(
            WarnConstants.RULE_TYPE_PLACE_RISK, Set.of(WarnConstants.METRIC_ALARM_COUNT),
            WarnConstants.RULE_TYPE_PERSON_RISK, Set.of(WarnConstants.METRIC_SUSPECT_CASE_COUNT),
            WarnConstants.RULE_TYPE_ALARM_FREQ, Set.of(
                    WarnConstants.METRIC_TOTAL_ALARM_COUNT, WarnConstants.METRIC_URGENT_ALARM_COUNT),
            WarnConstants.RULE_TYPE_ALARM_CLUSTER, Set.of(WarnConstants.METRIC_SAME_ADDRESS_ALARM_COUNT));

    private final WarnRuleMapper ruleMapper;
    private final RuleExecutorRegistry executorRegistry;
    private final WarnRuleCache ruleCache;
    private final WarningJobScheduler scheduler;

    @Override
    public PageResult<WarnRuleVO> page(WarnRuleQuery query) {
        Page<WarnRule> page = ruleMapper.selectRulePage(query.toPage(), query);
        List<WarnRuleVO> records = page.getRecords().stream().map(WarnRuleVO::from).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public WarnRuleVO get(Long id) {
        return WarnRuleVO.from(requireRule(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(WarnRuleSaveRequest request) {
        WarnRule rule = new WarnRule();
        applyRequest(rule, request, true);
        validate(rule);
        if (codeExists(rule.getCode(), null)) {
            throw ServiceException.conflict("规则编码已存在: " + rule.getCode());
        }
        try {
            ruleMapper.insert(rule);
        } catch (DuplicateKeyException e) {
            // 已逻辑删除的规则仍占用 uk_warn_rule_code 唯一索引，统一转换为明确的业务冲突提示
            throw ServiceException.conflict("规则编码已存在（含已删除的规则）: " + rule.getCode());
        }
        refreshRule(rule);
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, WarnRuleSaveRequest request) {
        requireRule(id);
        WarnRule rule = new WarnRule();
        rule.setId(id);
        applyRequest(rule, request, false);
        validate(rule);
        if (codeExists(rule.getCode(), id)) {
            throw ServiceException.conflict("规则编码已存在: " + rule.getCode());
        }
        try {
            ruleMapper.updateById(rule);
            if (rule.getScopeValue() == null) {
                // updateById 会跳过 null 字段；作用范围改为 ALL 时需显式清空旧的 scope_value
                ruleMapper.update(null, Wrappers.<WarnRule>lambdaUpdate()
                        .eq(WarnRule::getId, id)
                        .set(WarnRule::getScopeValue, null));
            }
        } catch (DuplicateKeyException e) {
            throw ServiceException.conflict("规则编码已存在（含已删除的规则）: " + rule.getCode());
        }
        // 回库读取完整规则（请求中未传的字段保留原值），再用它重调度
        refreshRule(ruleMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        WarnRule existing = ruleMapper.selectById(id);
        if (existing == null) {
            return;
        }
        // 逻辑删除：warn_record 上保存了规则的 code/name 快照，历史预警不受影响
        ruleMapper.deleteById(id);
        runAfterCommit(() -> {
            ruleCache.evict();
            scheduler.unscheduleRule(id);
            log.info("预警规则[{}]已删除并移除调度", existing.getCode());
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long id, Boolean enabled) {
        if (enabled == null) {
            throw ServiceException.badRequest("缺少参数 enabled");
        }
        WarnRule existing = requireRule(id);
        WarnRule update = new WarnRule();
        update.setId(id);
        update.setIsEnabled(enabled ? 1 : 0);
        ruleMapper.updateById(update);
        refreshRule(ruleMapper.selectById(id));
        log.info("预警规则[{}]已{}", existing.getCode(), enabled ? "启用" : "停用");
    }

    /**
     * 规则变更后的统一收尾：清理规则缓存（下次扫描重新加载）并同步 Quartz 调度。
     * 必须放到事务提交之后执行：事务内执行时若后续提交失败回滚，调度已被改成新规则，
     * 且提交前清掉的缓存可能被并发扫描用旧数据重新回填。
     */
    private void refreshRule(WarnRule rule) {
        runAfterCommit(() -> {
            ruleCache.evict();
            scheduler.syncRule(rule);
        });
    }

    /**
     * 在当前事务提交后执行动作；无事务时立即执行。
     * 原生事务同步而不是 @TransactionalEventListener，避免依赖事件发布链路且保证顺序可控。
     */
    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeRun(action);
                }
            });
        } else {
            safeRun(action);
        }
    }

    private void safeRun(Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            // 事务已提交无法回滚，这里必须记录错误并告警，便于人工补偿缓存或调度
            log.error("预警规则事务提交后同步缓存/调度失败，需人工核查规则调度状态", e);
        }
    }

    private WarnRule requireRule(Long id) {
        WarnRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw ServiceException.notFound("预警规则不存在");
        }
        return rule;
    }

    private boolean codeExists(String code, Long excludeId) {
        LambdaQueryWrapper<WarnRule> wrapper = Wrappers.<WarnRule>lambdaQuery()
                .eq(WarnRule::getCode, code)
                .ne(excludeId != null, WarnRule::getId, excludeId);
        Long count = ruleMapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    /**
     * 把请求映射到实体。create 时 isEnabled / sortOrder 缺省填充默认值；update 时缺省字段保持 null（不更新）。
     */
    private void applyRequest(WarnRule rule, WarnRuleSaveRequest request, boolean isCreate) {
        rule.setCode(request.getCode().trim());
        rule.setName(request.getName().trim());
        rule.setRuleType(request.getRuleType().trim().toUpperCase(Locale.ROOT));
        rule.setMetricKey(request.getMetricKey().trim().toUpperCase(Locale.ROOT));
        rule.setCompareOp(MetricComparator.normalize(request.getCompareOp()));
        rule.setThreshold(request.getThreshold());
        rule.setTimeWindowHours(request.getTimeWindowHours());

        String scopeType = StringUtils.hasText(request.getScopeType())
                ? request.getScopeType().trim().toUpperCase(Locale.ROOT)
                : WarnConstants.SCOPE_ALL;
        rule.setScopeType(scopeType);
        rule.setScopeValue(WarnConstants.SCOPE_ALL.equals(scopeType)
                ? null
                : (request.getScopeValue() == null ? null : request.getScopeValue().trim()));

        rule.setLevel(request.getLevel().trim().toUpperCase(Locale.ROOT));
        rule.setCron(request.getCron().trim());
        rule.setDedupHours(request.getDedupHours());
        rule.setIsEnabled(request.getIsEnabled() == null ? (isCreate ? 1 : null) : request.getIsEnabled());
        rule.setSortOrder(request.getSortOrder() == null ? (isCreate ? 0 : null) : request.getSortOrder());
        rule.setDescription(request.getDescription());
        rule.setRemark(request.getRemark());
    }

    /**
     * 语义校验：规则类型是否有执行器、指标键与规则类型是否匹配、比较运算符、作用范围、级别、Cron。
     */
    private void validate(WarnRule rule) {
        if (!executorRegistry.supports(rule.getRuleType())) {
            throw ServiceException.badRequest("不支持的规则类型：" + rule.getRuleType()
                    + "，可选值：" + executorRegistry.supportedTypes());
        }
        Set<String> allowedMetrics = RULE_TYPE_METRICS.get(rule.getRuleType());
        if (allowedMetrics != null && !allowedMetrics.contains(rule.getMetricKey())) {
            throw ServiceException.badRequest("规则类型 " + rule.getRuleType() + " 不支持指标键："
                    + rule.getMetricKey() + "，可选值：" + allowedMetrics);
        }
        if (!MetricComparator.isSupportedOp(rule.getCompareOp())) {
            throw ServiceException.badRequest("不支持的比较运算符：" + rule.getCompareOp()
                    + "，可选值：GT / GTE / LT / LTE / EQ");
        }
        if (!SCOPE_TYPES.contains(rule.getScopeType())) {
            throw ServiceException.badRequest("不支持的作用范围类型：" + rule.getScopeType()
                    + "，可选值：ALL / DEPT / PLACE_TYPE");
        }
        if (WarnConstants.SCOPE_DEPT.equals(rule.getScopeType())) {
            if (!StringUtils.hasText(rule.getScopeValue())) {
                throw ServiceException.badRequest("作用范围为 DEPT 时 scopeValue 必须为部门 ID");
            }
            try {
                Long.parseLong(rule.getScopeValue());
            } catch (NumberFormatException e) {
                throw ServiceException.badRequest("作用范围为 DEPT 时 scopeValue 必须为数字部门 ID");
            }
        }
        if (WarnConstants.SCOPE_PLACE_TYPE.equals(rule.getScopeType()) && !StringUtils.hasText(rule.getScopeValue())) {
            throw ServiceException.badRequest("作用范围为 PLACE_TYPE 时 scopeValue 不能为空（场所类别编码）");
        }
        if (!LEVELS.contains(rule.getLevel())) {
            throw ServiceException.badRequest("不支持的预警级别：" + rule.getLevel()
                    + "，可选值：LOW / MEDIUM / HIGH / CRITICAL");
        }
        scheduler.validateCron(rule.getCron());
    }
}
