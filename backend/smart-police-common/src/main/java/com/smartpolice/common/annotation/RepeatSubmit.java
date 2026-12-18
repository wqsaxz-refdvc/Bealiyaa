package com.smartpolice.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 防重复提交注解。
 * <p>同一用户对同一接口提交相同参数时，在 {@code interval} 秒内只放行第一次。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RepeatSubmit {

    /** 间隔时间（秒） */
    int interval() default 5;

    /** 触发时的提示 */
    String message() default "请勿重复提交";
}
