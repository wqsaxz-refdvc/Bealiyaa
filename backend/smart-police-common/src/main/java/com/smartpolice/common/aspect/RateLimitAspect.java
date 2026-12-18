package com.smartpolice.common.aspect;

import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.ServletUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.UUID;

/**
 * 接口限流切面。
 *
 * <p>算法：基于 Redis ZSet 的滑动时间窗。Lua 脚本保证「清理过期记录 → 计数 → 写入 → 设置过期」
 * 四步的原子性，多实例部署时全局生效。之所以不用固定窗口计数，是因为固定窗口在窗口边界
 * 会放过两倍于阈值的流量。</p>
 *
 * <p>Redis 不可用时选择「失败放行」：限流属于保护性措施，不应因为缓存故障导致整个接口不可用。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private static final DefaultRedisScript<Long> SLIDING_WINDOW_SCRIPT;

    static {
        SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>();
        SLIDING_WINDOW_SCRIPT.setScriptText("""
                redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, ARGV[1] - ARGV[2])
                local current = redis.call('ZCARD', KEYS[1])
                if current >= tonumber(ARGV[3]) then
                    return 0
                end
                redis.call('ZADD', KEYS[1], ARGV[1], ARGV[4])
                redis.call('PEXPIRE', KEYS[1], ARGV[2])
                return 1
                """);
        SLIDING_WINDOW_SCRIPT.setResultType(Long.class);
    }

    private final StringRedisTemplate redisTemplate;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        String key = buildKey(joinPoint, rateLimit);
        long now = System.currentTimeMillis();
        try {
            Long allowed = redisTemplate.execute(
                    SLIDING_WINDOW_SCRIPT,
                    Collections.singletonList(key),
                    String.valueOf(now),
                    String.valueOf(rateLimit.period() * 1000L),
                    String.valueOf(rateLimit.count()),
                    now + "-" + UUID.randomUUID());
            if (allowed == null || allowed == 0L) {
                throw new ServiceException(ResultCode.TOO_MANY_REQUESTS, rateLimit.message());
            }
        } catch (DataAccessException e) {
            log.warn("限流组件不可用，本次请求放行: {}", e.getMessage());
        }
        return joinPoint.proceed();
    }

    private String buildKey(ProceedingJoinPoint joinPoint, RateLimit rateLimit) {
        String bizKey = rateLimit.key().isBlank()
                ? joinPoint.getSignature().getDeclaringType().getSimpleName() + ":" + joinPoint.getSignature().getName()
                : rateLimit.key();
        String dimension = switch (rateLimit.type()) {
            case USER -> String.valueOf(SecurityUtils.getUserId());
            case IP -> ServletUtils.getClientIp(ServletUtils.getRequest());
            case DEFAULT -> "global";
        };
        return RedisKeyConstants.RATE_LIMIT + bizKey + ":" + dimension;
    }
}
