package com.smartpolice.common.annotation;

import com.smartpolice.common.enums.LimitType;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口限流注解。基于 Redis + Lua 实现滑动时间窗计数，集群环境下全局生效。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /** 业务键，留空则使用「类名:方法名」 */
    String key() default "";

    /** 时间窗内允许的最大请求数 */
    int count() default 20;

    /** 时间窗长度（秒） */
    int period() default 60;

    /** 限流维度 */
    LimitType type() default LimitType.DEFAULT;

    /** 触发限流时的提示 */
    String message() default "请求过于频繁，请稍后再试";
}
