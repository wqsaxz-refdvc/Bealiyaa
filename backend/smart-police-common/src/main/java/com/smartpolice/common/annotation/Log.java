package com.smartpolice.common.annotation;

import com.smartpolice.common.enums.BusinessType;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作审计注解。标注在 Controller 方法上，由 {@code LogAspect} 采集并异步落库。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Log {

    /** 模块名称，如「警情管理」 */
    String title() default "";

    /** 业务类型 */
    BusinessType businessType() default BusinessType.OTHER;

    /** 是否记录请求参数 */
    boolean saveParam() default true;

    /** 是否记录响应结果（结果较大时建议关闭） */
    boolean saveResult() default false;
}
