package com.smartpolice.common.constant;

/**
 * Redis 键前缀约定。
 * <p>统一格式：{业务域}:{对象}:{标识}，便于按前缀扫描与清理，也便于在 Redis 中做监控。</p>
 */
public final class RedisKeyConstants {

    private RedisKeyConstants() {
    }

    /** 登录会话：键为访问令牌的 jti，值为 LoginUser；同一账号允许多端同时在线 */
    public static final String LOGIN_TOKEN = "auth:token:";
    /** 刷新令牌，值为用户 ID */
    public static final String LOGIN_REFRESH = "auth:refresh:";
    /**
     * 用户会话索引：Redis Set，成员为 a:{accessJti} 与 r:{refreshJti}。
     * 只删除单个令牌时无法知道同一用户还有哪些会话，有了索引才能在禁用账号、改角色/部门、改密码时一次性全部撤销。
     */
    public static final String LOGIN_USER_TOKENS = "auth:user-tokens:";
    /**
     * 访问令牌与刷新令牌的配对关系：键为 access jti，值为 refresh jti。
     * 登出接口只拿到访问令牌，需要靠它找到同一会话的刷新令牌并一并撤销，避免登出后刷新令牌还能换新票。
     */
    public static final String LOGIN_TOKEN_PAIR = "auth:pair:";
    /** 登录失败次数 */
    public static final String LOGIN_FAIL = "auth:fail:";
    /** 限流计数 */
    public static final String RATE_LIMIT = "limit:";
    /** 防重复提交 */
    public static final String REPEAT_SUBMIT = "repeat:";
    /** 数据字典缓存 */
    public static final String DICT = "cache:dict:";
    /** 驾驶舱统计缓存 */
    public static final String DASHBOARD = "cache:dashboard:";
    /** 预警规则缓存 */
    public static final String WARN_RULE = "cache:warn:rule";
    /** 预警去重 */
    public static final String WARN_DEDUP = "warn:dedup:";
    /** 分布式锁：预警扫描 */
    public static final String LOCK_WARN_SCAN = "lock:warn:scan:";
    /** 分布式锁：驾驶舱缓存重建 */
    public static final String LOCK_DASHBOARD = "lock:dashboard:";
    /** 号段缓存 */
    public static final String SEQUENCE = "seq:";
}
