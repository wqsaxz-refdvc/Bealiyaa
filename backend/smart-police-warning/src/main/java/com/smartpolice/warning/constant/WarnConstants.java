package com.smartpolice.warning.constant;

/**
 * 预警模块常量：预警状态、处置动作、规则类型、指标键与作用范围。
 *
 * <p>状态与字典 {@code WARN_STATUS} 保持一致，动作与 {@code warn_handle_log.action} 的取值约定一致，
 * 统一收敛在这里，避免魔法字符串散落在引擎、服务和 SQL 之间。</p>
 */
public final class WarnConstants {

    private WarnConstants() {
    }

    /* ---------------- 预警状态（状态机） ---------------- */

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_ASSIGNED = "ASSIGNED";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_REVIEWING = "REVIEWING";
    public static final String STATUS_RESOLVED = "RESOLVED";
    public static final String STATUS_CLOSED = "CLOSED";

    /* ---------------- 处置动作 ---------------- */

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_ASSIGN = "ASSIGN";
    public static final String ACTION_HANDLE = "HANDLE";
    public static final String ACTION_SUBMIT_REVIEW = "SUBMIT_REVIEW";
    public static final String ACTION_REVIEW_PASS = "REVIEW_PASS";
    public static final String ACTION_REVIEW_REJECT = "REVIEW_REJECT";
    public static final String ACTION_CLOSE = "CLOSE";

    /* ---------------- 规则类型（由 RuleExecutor 解释） ---------------- */

    public static final String RULE_TYPE_PLACE_RISK = "PLACE_RISK";
    public static final String RULE_TYPE_PERSON_RISK = "PERSON_RISK";
    public static final String RULE_TYPE_ALARM_FREQ = "ALARM_FREQ";
    public static final String RULE_TYPE_ALARM_CLUSTER = "ALARM_CLUSTER";

    /* ---------------- 指标键（由 RuleExecutor 解释） ---------------- */

    public static final String METRIC_ALARM_COUNT = "ALARM_COUNT";
    public static final String METRIC_URGENT_ALARM_COUNT = "URGENT_ALARM_COUNT";
    public static final String METRIC_TOTAL_ALARM_COUNT = "TOTAL_ALARM_COUNT";
    public static final String METRIC_SAME_ADDRESS_ALARM_COUNT = "SAME_ADDRESS_ALARM_COUNT";
    public static final String METRIC_SUSPECT_CASE_COUNT = "SUSPECT_CASE_COUNT";

    /* ---------------- 作用范围 ---------------- */

    public static final String SCOPE_ALL = "ALL";
    public static final String SCOPE_DEPT = "DEPT";
    public static final String SCOPE_PLACE_TYPE = "PLACE_TYPE";

    /* ---------------- 预警级别 ---------------- */

    public static final String LEVEL_LOW = "LOW";
    public static final String LEVEL_MEDIUM = "MEDIUM";
    public static final String LEVEL_HIGH = "HIGH";
    public static final String LEVEL_CRITICAL = "CRITICAL";
}
