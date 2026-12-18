package com.smartpolice.warning.engine;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.warning.entity.WarnRule;
import com.smartpolice.warning.mapper.WarnRuleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 预警规则缓存。
 *
 * <p>规则扫描频率高（最小的每 5 分钟一次，手动扫描也会触发），而规则本身很少变动，
 * 因此把「全部启用规则」缓存在 Redis 的 {@code cache:warn:rule} 键下，规则新增、修改、启停、删除时主动清理。
 * 缓存值使用可反序列化的 ArrayList；TTL 只作为缓存清理失败时的自愈兜底，不依赖 TTL 保证一致性。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WarnRuleCache {

    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    private final RedisTemplate<String, Object> redisTemplate;
    private final WarnRuleMapper ruleMapper;

    /**
     * 获取全部启用的规则（按 sort_order, id 升序）。
     * Redis 不可用时降级为直接查库，保证扫描任务在缓存故障时仍可工作。
     */
    public List<WarnRule> getEnabledRules() {
        try {
            Object cached = redisTemplate.opsForValue().get(RedisKeyConstants.WARN_RULE);
            if (cached instanceof List<?> list) {
                List<WarnRule> rules = new ArrayList<>(list.size());
                for (Object item : list) {
                    if (item instanceof WarnRule rule) {
                        rules.add(rule);
                    }
                }
                return rules;
            }
        } catch (DataAccessException e) {
            log.warn("读取预警规则缓存失败，降级查询数据库: {}", e.getMessage());
            return loadEnabledFromDb();
        }
        List<WarnRule> rules = loadEnabledFromDb();
        try {
            // 空列表也要写入缓存，避免规则全部停用时每次都穿透到数据库
            redisTemplate.opsForValue().set(RedisKeyConstants.WARN_RULE, new ArrayList<>(rules), CACHE_TTL);
        } catch (DataAccessException e) {
            log.warn("写入预警规则缓存失败，本次直接使用数据库结果: {}", e.getMessage());
        }
        return rules;
    }

    /**
     * 在启用规则中查找指定规则；返回 null 表示规则不存在、已删除或已停用。
     */
    public WarnRule findEnabled(Long ruleId) {
        if (ruleId == null) {
            return null;
        }
        for (WarnRule rule : getEnabledRules()) {
            if (ruleId.equals(rule.getId())) {
                return rule;
            }
        }
        return null;
    }

    /**
     * 清理规则缓存。规则变更后调用；Redis 异常时只记录日志，等待 TTL 过期自愈。
     */
    public void evict() {
        try {
            redisTemplate.delete(RedisKeyConstants.WARN_RULE);
        } catch (DataAccessException e) {
            log.warn("清理预警规则缓存失败，将在 TTL 到期后自动恢复: {}", e.getMessage());
        }
    }

    private List<WarnRule> loadEnabledFromDb() {
        return ruleMapper.selectList(Wrappers.<WarnRule>lambdaQuery()
                .eq(WarnRule::getIsEnabled, 1)
                .orderByAsc(WarnRule::getSortOrder)
                .orderByAsc(WarnRule::getId));
    }
}
