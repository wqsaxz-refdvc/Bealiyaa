package com.smartpolice.analysis.support;

import com.smartpolice.common.constant.RedisKeyConstants;

/**
 * 统计模块 Redis 缓存键。
 *
 * <p>驾驶舱前缀复用 common 的 {@link RedisKeyConstants#DASHBOARD}；
 * 分析类缓存 common 未预留，前缀定义在本模块内，避免为了加一个常量去修改公共模块。
 * 键结构统一为 {@code cache:{域}:{指标}:{数据范围签名}[:{参数}]}，
 * 手动刷新接口按 {@code cache:dashboard:*} 与 {@code cache:analysis:*} 两个模式扫描清理。</p>
 */
public final class AnalysisCacheKeys {

    private AnalysisCacheKeys() {
    }

    /** 分析类缓存前缀 */
    public static final String ANALYSIS_PREFIX = "cache:analysis:";

    /** 手动刷新要清理的全部缓存模式 */
    public static final String[] ALL_CACHE_PATTERNS = {
            RedisKeyConstants.DASHBOARD + "*",
            ANALYSIS_PREFIX + "*"
    };

    public static String dashboardOverview(String scope) {
        return RedisKeyConstants.DASHBOARD + "overview:" + scope;
    }

    public static String alarmType(String scope, String range) {
        return ANALYSIS_PREFIX + "alarm-type:" + scope + ":" + range;
    }

    public static String caseStatus(String scope) {
        return ANALYSIS_PREFIX + "case-status:" + scope;
    }

    public static String monthlyTrend(String scope, int months) {
        return ANALYSIS_PREFIX + "monthly-trend:" + scope + ":" + months;
    }

    public static String personType(String scope) {
        return ANALYSIS_PREFIX + "person-type:" + scope;
    }

    public static String placeRisk(String scope) {
        return ANALYSIS_PREFIX + "place-risk:" + scope;
    }

    public static String deptAlarm(String scope, String range) {
        return ANALYSIS_PREFIX + "dept-alarm:" + scope + ":" + range;
    }

    public static String reportOverview(String scope, String granularity, String range) {
        return ANALYSIS_PREFIX + "report-overview:" + scope + ":" + granularity + ":" + range;
    }
}
