package com.smartpolice.common.annotation;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.smartpolice.common.enums.SensitiveType;
import com.smartpolice.common.serializer.SensitiveSerializer;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 敏感字段脱敏注解。标注在 VO 字段上，序列化时按当前登录人的权限决定输出明文还是掩码。
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@JacksonAnnotationsInside
@JsonSerialize(using = SensitiveSerializer.class)
public @interface Sensitive {

    /** 脱敏类型 */
    SensitiveType type();

    /** 查看明文所需的权限标识，留空表示一律脱敏 */
    String permission() default "";
}
