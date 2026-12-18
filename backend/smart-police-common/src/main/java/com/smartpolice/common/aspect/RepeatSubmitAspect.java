package com.smartpolice.common.aspect;

import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 防重复提交切面。
 *
 * <p>以「用户 + 方法 + 参数摘要」为键做 Redis SETNX，在指定间隔内只放行第一次请求，
 * 典型场景是用户连续点击「保存」按钮造成重复数据。</p>
 *
 * <p>业务处理失败时主动释放标记，允许用户立即修正后重新提交；
 * Redis 不可用时放行（与限流一致的取舍）。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RepeatSubmitAspect {

    private final StringRedisTemplate redisTemplate;

    @Around("@annotation(repeatSubmit)")
    public Object around(ProceedingJoinPoint joinPoint, RepeatSubmit repeatSubmit) throws Throwable {
        String key = buildKey(joinPoint);
        boolean acquired;
        try {
            acquired = Boolean.TRUE.equals(redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", Duration.ofSeconds(repeatSubmit.interval())));
        } catch (DataAccessException e) {
            log.warn("防重复提交组件不可用，本次请求放行: {}", e.getMessage());
            return joinPoint.proceed();
        }
        if (!acquired) {
            throw new ServiceException(ResultCode.REPEAT_SUBMIT, repeatSubmit.message());
        }
        boolean success = false;
        try {
            Object result = joinPoint.proceed();
            success = true;
            return result;
        } finally {
            if (!success) {
                redisTemplate.delete(key);
            }
        }
    }

    private String buildKey(ProceedingJoinPoint joinPoint) {
        String method = joinPoint.getSignature().getDeclaringType().getSimpleName()
                + "." + joinPoint.getSignature().getName();
        String params = Arrays.stream(joinPoint.getArgs())
                .filter(arg -> !(arg instanceof HttpServletRequest) && !(arg instanceof HttpServletResponse))
                .map(JsonUtils::toJson)
                .collect(Collectors.joining(","));
        String digest = DigestUtils.md5DigestAsHex(params.getBytes(StandardCharsets.UTF_8));
        return RedisKeyConstants.REPEAT_SUBMIT + SecurityUtils.getUserId() + ":" + method + ":" + digest;
    }
}
