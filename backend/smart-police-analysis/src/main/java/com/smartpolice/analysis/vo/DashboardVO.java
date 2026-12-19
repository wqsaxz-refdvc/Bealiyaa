package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 驾驶舱总览。
 * <p>字段分两部分：前 17 个是 9.8 节约定的契约字段，名称与类型保持不变；
 * 后半部分是为满足驾驶舱展示补充的扩展字段（环比、30 日趋势、状态/来源分布、部门排行、风险分布），
 * 只增不改，不影响按契约对接的前端。</p>
 */
@Data
public class DashboardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    // ==================== 9.8 节契约字段 ====================

    /** 警情总数 */
    private Long totalAlarms;
    /** 今日警情数 */
    private Long todayAlarms;
    /** 待处理警情数（status = PENDING） */
    private Long pendingAlarms;
    /** 案件总数 */
    private Long totalCases;
    /** 在办案件数（status 为 FILED / INVESTIGATING，不含未立案与已结案） */
    private Long ongoingCases;
    /** 人员总数 */
    private Long totalPersons;
    /** 重点人员数（person_type = KEY_PERSON） */
    private Long keyPersons;
    /** 场所总数 */
    private Long totalPlaces;
    /** 高风险场所数（risk_level = HIGH） */
    private Long highRiskPlaces;
    /** 涉案物品总数 */
    private Long totalItems;
    /** 待处理预警数（未结案状态：PENDING / ASSIGNED / PROCESSING / REVIEWING） */
    private Long pendingWarnings;
    /** 最新 10 条警情 */
    private List<RecentAlarmVO> recentAlarms;
    /** 最新 5 条预警 */
    private List<RecentWarningVO> recentWarnings;
    /** 近 7 日警情趋势（含今日，缺失日期补 0） */
    private List<TrendPointVO> trend7d;
    /** 警情类型分布（全量，name 为字典 ALARM_TYPE 编码） */
    private List<NameValueVO> alarmTypeDist;
    /** 案件状态分布（全量，name 为字典 CASE_STATUS 编码） */
    private List<NameValueVO> caseStatusDist;

    // ==================== 扩展字段 ====================

    /** 昨日警情数，用于环比计算 */
    private Long yesterdayAlarms;
    /** 近 7 日警情数（含今日） */
    private Long weekAlarms;
    /** 今日较昨日环比增长率（%），昨日为 0 且今日大于 0 时记 100.00 */
    private BigDecimal alarmGrowthRate;
    /** 近 30 日警情趋势（含今日，缺失日期补 0） */
    private List<TrendPointVO> trend30d;
    /** 警情状态分布（全量，name 为字典 ALARM_STATUS 编码） */
    private List<NameValueVO> alarmStatusDist;
    /** 警情来源分布（全量，name 为字典 ALARM_SOURCE 编码） */
    private List<NameValueVO> alarmSourceDist;
    /** 各部门警情数排行 Top 10（name 为部门名称） */
    private List<NameValueVO> deptAlarmRank;
    /** 场所风险等级分布（全量，name 为字典 RISK_LEVEL 编码） */
    private List<NameValueVO> riskLevelDist;
    /**
     * 警情维度汇总表最近一次重算时间。
     * <p>总量、待处理、类型/状态/来源分布与部门排行读的是这张预计算表，
     * 前端可据此展示「数据截至」时间；汇总表尚未重算过时为 null。</p>
     */
    private LocalDateTime statUpdatedAt;
}
