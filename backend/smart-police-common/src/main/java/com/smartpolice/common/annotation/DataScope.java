package com.smartpolice.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据权限注解。标注在 Mapper 查询方法上，由 MyBatis-Plus 的
 * {@code DataPermissionInterceptor} 在 SQL 解析阶段追加部门/本人过滤条件。
 *
 * <pre>
 * &#64;DataScope(deptAlias = "a")
 * Page&lt;Alarm&gt; selectAlarmPage(Page&lt;Alarm&gt; page, &#64;Param("q") AlarmQuery q);
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataScope {

    /** 部门字段所在表别名 */
    String deptAlias() default "";

    /** 「仅本人」时用户字段所在表别名 */
    String userAlias() default "";

    /** 「仅本人」时使用的用户字段 */
    String userColumn() default "create_by";

    /** userColumn 是否为用户 ID 字段；false 表示账号字段（create_by） */
    boolean userIdColumn() default false;
}
