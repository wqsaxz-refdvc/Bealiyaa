package com.smartpolice.warning.engine;

import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.DateUtils;
import com.smartpolice.common.util.JsonUtils;
import com.smartpolice.system.service.CodeGenerator;
import com.smartpolice.warning.constant.WarnConstants;
import com.smartpolice.warning.entity.WarnHandleLog;
import com.smartpolice.warning.entity.WarnRecord;
import com.smartpolice.warning.entity.WarnRule;
import com.smartpolice.warning.mapper.WarnHandleLogMapper;
import com.smartpolice.warning.mapper.WarnRecordMapper;
import com.smartpolice.warning.notify.SseNotificationService;
import com.smartpolice.warning.vo.WarnScanResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 预警引擎：规则扫描的编排者。
 *
 * <p>一次扫描的完整链路：</p>
 * <ol>
 *   <li><b>取规则</b>：从 Redis 缓存读取启用规则（{@link WarnRuleCache}），按 {@code rule_type} 选择执行器；</li>
 *   <li><b>加锁</b>：以 {@code lock:warn:scan:{ruleId}} 为键获取 Redisson 分布式锁，
 *       拿不到锁说明其他实例正在扫描同一条规则，本实例直接跳过，保证多实例部署下不重复扫描；</li>
 *   <li><b>执行器统计</b>：执行器按规则参数查询指标并判断阈值，产出候选预警（{@link WarningCandidate}）；</li>
 *   <li><b>去重第一道</b>：Redis SETNX {@code warn:dedup:{dedupKey}}，TTL = dedup_hours，快速挡掉窗口内重复命中；</li>
 *   <li><b>落库 + 去重第二道</b>：在事务内写 warn_record（PENDING）与一条 CREATE 处置流水；
 *       warn_record.active_key 唯一索引保证同一去重键最多一条未结案预警，插入冲突（DuplicateKeyException）静默跳过；</li>
 *   <li><b>推送</b>：事务提交后通过 SSE 推送给责任部门在线用户，推送失败不影响预警落库。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WarningEngine {

    private final WarnRuleCache ruleCache;
    private final RuleExecutorRegistry executorRegistry;
    private final WarnRecordMapper recordMapper;
    private final WarnHandleLogMapper handleLogMapper;
    private final CodeGenerator codeGenerator;
    private final RedissonClient redissonClient;
    private final StringRedisTemplate stringRedisTemplate;
    private final TransactionTemplate transactionTemplate;
    private final SseNotificationService sseNotificationService;

    /**
     * 扫描全部启用规则，返回成功/失败/跳过规则数与新增预警条数。
     * 单条规则异常不再被静默当成 0 条吞掉：失败规则会计入失败数并记录错误日志，便于排障。
     */
    public WarnScanResultVO scanAll() {
        long start = System.currentTimeMillis();
        List<WarnRule> rules = ruleCache.getEnabledRules();
        WarnScanResultVO result = new WarnScanResultVO();
        result.setTotalRules(rules.size());
        int created = 0;
        int success = 0;
        int failed = 0;
        int skipped = 0;
        List<String> failedCodes = new ArrayList<>();
        for (WarnRule rule : rules) {
            ScanOutcome outcome = scanRuleInternal(rule);
            created += outcome.created();
            if (outcome.failed()) {
                failed++;
                failedCodes.add(rule.getCode());
            } else if (outcome.skipped()) {
                skipped++;
            } else {
                success++;
            }
        }
        result.setSuccessRules(success);
        result.setFailedRules(failed);
        result.setSkippedRules(skipped);
        result.setCreatedWarnings(created);
        result.setFailedRuleCodes(failedCodes);
        long cost = System.currentTimeMillis() - start;
        if (failed > 0) {
            log.warn("预警全量扫描完成 规则数={} 成功={} 失败={} 跳过={} 新增预警={} 失败规则={} 耗时={}ms",
                    rules.size(), success, failed, skipped, created, failedCodes, cost);
        } else {
            log.info("预警全量扫描完成 规则数={} 成功={} 跳过={} 新增预警={} 耗时={}ms",
                    rules.size(), success, skipped, created, cost);
        }
        return result;
    }

    /**
     * 扫描单条规则（Quartz 按规则触发的入口）。
     *
     * @param ruleId 规则 ID
     * @return 本次新增的预警条数；规则不存在或已停用返回 0
     */
    public int scanRule(Long ruleId) {
        WarnRule rule = ruleCache.findEnabled(ruleId);
        if (rule == null) {
            log.debug("预警规则[{}]不存在或已停用，跳过扫描", ruleId);
            return 0;
        }
        return scanRuleInternal(rule).created();
    }

    /**
     * 单条规则的扫描主体：分布式锁 + 执行器 + 候选落库。
     * 单条规则失败只记录日志并标记为失败，不中断全量扫描中的其他规则。
     */
    private ScanOutcome scanRuleInternal(WarnRule rule) {
        if (rule.getIsEnabled() == null || rule.getIsEnabled() != 1) {
            return ScanOutcome.ofSkipped();
        }
        RuleExecutor executor = executorRegistry.get(rule.getRuleType());
        if (executor == null) {
            log.warn("预警规则[{}]类型 {} 没有对应的执行器，无法扫描（已支持: {}）",
                    rule.getCode(), rule.getRuleType(), executorRegistry.supportedTypes());
            return ScanOutcome.ofFailed();
        }

        // 1. 每条规则一把分布式锁：多实例同时触发时只有一个实例真正扫描
        RLock lock = redissonClient.getLock(RedisKeyConstants.LOCK_WARN_SCAN + rule.getId());
        boolean locked;
        try {
            locked = lock.tryLock();
        } catch (Exception e) {
            // 锁服务不可用时放弃本轮扫描，宁可漏扫一轮也不在多实例下重复扫描；计入失败便于排障
            log.warn("预警规则[{}]获取扫描锁失败，跳过本轮: {}", rule.getCode(), e.getMessage());
            return ScanOutcome.ofFailed();
        }
        if (!locked) {
            log.info("预警规则[{}]正在被其他实例或线程扫描，跳过本轮", rule.getCode());
            return ScanOutcome.ofSkipped();
        }

        try {
            long start = System.currentTimeMillis();
            LocalDateTime now = LocalDateTime.now();
            List<WarningCandidate> candidates = executor.execute(rule, now);
            int created = 0;
            for (WarningCandidate candidate : candidates) {
                if (createWarning(rule, candidate)) {
                    created++;
                }
            }
            log.info("预警扫描完成 ruleCode={} 耗时={}ms 命中={} 新增预警={}",
                    rule.getCode(), System.currentTimeMillis() - start, candidates.size(), created);
            return ScanOutcome.ofSuccess(created);
        } catch (Exception e) {
            log.error("预警规则[{}]扫描失败: {}", rule.getCode(), e.getMessage(), e);
            return ScanOutcome.ofFailed();
        } finally {
            try {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            } catch (Exception e) {
                log.warn("预警规则[{}]释放扫描锁失败: {}", rule.getCode(), e.getMessage());
            }
        }
    }

    /**
     * 把单个候选预警落库。返回 true 表示新增了一条预警。
     */
    private boolean createWarning(WarnRule rule, WarningCandidate candidate) {
        String dedupKey = candidate.getDedupKey();
        String dedupRedisKey = RedisKeyConstants.WARN_DEDUP + dedupKey;
        // 第一道去重：Redis SETNX，TTL = dedup_hours。Redis 不可用时放行，交给数据库唯一索引兜底
        if (!acquireDedup(dedupRedisKey, dedupHours(rule))) {
            log.debug("预警去重命中(Redis) ruleCode={} dedupKey={}", rule.getCode(), dedupKey);
            return false;
        }

        WarnRecord record = buildRecord(rule, candidate);
        try {
            transactionTemplate.executeWithoutResult(status -> {
                recordMapper.insert(record);
                insertCreateLog(record, rule);
            });
        } catch (DuplicateKeyException e) {
            // 第二道去重：warn_record.active_key 唯一索引拦截「同一去重键已有未结案预警」的并发插入
            log.info("预警唯一索引拦截重复预警 ruleCode={} dedupKey={}，静默跳过", rule.getCode(), dedupKey);
            return false;
        } catch (Exception e) {
            // 非重复冲突（如数据库不可用）：释放去重键，允许本轮之后的扫描重试，避免被白白压制 dedup_hours
            releaseDedupKey(dedupRedisKey);
            throw e;
        }

        // 推送是尽力而为，失败只记日志，不影响已落库的预警
        pushToDept(record);
        return true;
    }

    private WarnRecord buildRecord(WarnRule rule, WarningCandidate candidate) {
        WarnRecord record = new WarnRecord();
        record.setCode(codeGenerator.nextCode("WARN"));
        record.setRuleId(rule.getId());
        record.setRuleCode(rule.getCode());
        record.setRuleName(rule.getName());
        record.setTitle(truncate(candidate.getTitle(), 200));
        record.setLevel(rule.getLevel());
        record.setStatus(WarnConstants.STATUS_PENDING);
        record.setDedupKey(candidate.getDedupKey());
        record.setContent(candidate.getContent());
        record.setPayload(candidate.getPayload() == null ? null : JsonUtils.toJson(candidate.getPayload()));
        record.setRelatedAlarmId(candidate.getRelatedAlarmId());
        record.setRelatedPlaceId(candidate.getRelatedPlaceId());
        record.setRelatedPersonId(candidate.getRelatedPersonId());
        record.setDeptId(candidate.getDeptId());
        return record;
    }

    /**
     * 写入 CREATE 流水。定时任务线程没有登录上下文，操作人记为 system。
     */
    private void insertCreateLog(WarnRecord record, WarnRule rule) {
        WarnHandleLog handleLog = new WarnHandleLog();
        handleLog.setRecordId(record.getId());
        handleLog.setAction(WarnConstants.ACTION_CREATE);
        handleLog.setFromStatus(null);
        handleLog.setToStatus(WarnConstants.STATUS_PENDING);
        LoginUser user = SecurityUtils.getLoginUser();
        handleLog.setUserId(user == null ? null : user.getUserId());
        handleLog.setUserName(operatorName(user));
        handleLog.setNote("规则[" + rule.getCode() + "]扫描命中，生成预警");
        handleLog.setCreateTime(LocalDateTime.now());
        handleLogMapper.insert(handleLog);
    }

    /**
     * 责任部门在线用户推送新预警。推送数据只包含列表展示所需字段。
     */
    private void pushToDept(WarnRecord record) {
        try {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", record.getId());
            data.put("code", record.getCode());
            data.put("ruleId", record.getRuleId());
            data.put("ruleCode", record.getRuleCode());
            data.put("ruleName", record.getRuleName());
            data.put("title", record.getTitle());
            data.put("level", record.getLevel());
            data.put("status", record.getStatus());
            data.put("deptId", record.getDeptId());
            data.put("createTime", DateUtils.format(record.getCreateTime() == null ? LocalDateTime.now() : record.getCreateTime()));
            sseNotificationService.pushToDept(record.getDeptId(), record.getAssigneeId(),
                    SseNotificationService.EVENT_WARNING, data);
        } catch (Exception e) {
            log.warn("预警[{}] SSE 推送失败（预警已正常落库）: {}", record.getCode(), e.getMessage());
        }
    }

    private boolean acquireDedup(String redisKey, int hours) {
        try {
            Boolean acquired = stringRedisTemplate.opsForValue()
                    .setIfAbsent(redisKey, "1", Duration.ofHours(hours));
            return Boolean.TRUE.equals(acquired);
        } catch (DataAccessException e) {
            log.warn("Redis 去重不可用，降级由数据库唯一索引兜底: {}", e.getMessage());
            return true;
        }
    }

    private void releaseDedupKey(String redisKey) {
        try {
            stringRedisTemplate.delete(redisKey);
        } catch (Exception e) {
            log.warn("释放预警去重键失败 {}: {}", redisKey, e.getMessage());
        }
    }

    private int dedupHours(WarnRule rule) {
        Integer hours = rule.getDedupHours();
        return hours == null || hours <= 0 ? 24 : hours;
    }

    private String operatorName(LoginUser user) {
        if (user == null) {
            return "system";
        }
        return StringUtils.hasText(user.getNickName()) ? user.getNickName() : user.getUsername();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    /** 单条规则的扫描结果：created 新增预警数，failed 执行异常/配置错误，skipped 停用或锁被占用跳过 */
    private record ScanOutcome(int created, boolean failed, boolean skipped) {

        static ScanOutcome ofSuccess(int created) {
            return new ScanOutcome(created, false, false);
        }

        static ScanOutcome ofFailed() {
            return new ScanOutcome(0, true, false);
        }

        static ScanOutcome ofSkipped() {
            return new ScanOutcome(0, false, true);
        }
    }
}
