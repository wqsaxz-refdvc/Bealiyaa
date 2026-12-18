package com.smartpolice.common.constant;

/**
 * 安全相关常量。
 */
public final class SecurityConstants {

    private SecurityConstants() {
    }

    /** 认证请求头 */
    public static final String AUTHORIZATION_HEADER = "Authorization";
    /** 令牌前缀 */
    public static final String TOKEN_PREFIX = "Bearer ";
    /** 令牌摘要（用于黑名单与单点登录） */
    public static final String CLAIM_TOKEN_ID = "jti";
    /** 令牌类型：访问令牌 */
    public static final String TOKEN_TYPE_ACCESS = "access";
    /** 令牌类型：刷新令牌 */
    public static final String TOKEN_TYPE_REFRESH = "refresh";
    /** 超级管理员角色编码 */
    public static final String SUPER_ADMIN_ROLE = "super_admin";
    /** 超级管理员权限通配符 */
    public static final String ALL_PERMISSION = "*:*:*";
}
