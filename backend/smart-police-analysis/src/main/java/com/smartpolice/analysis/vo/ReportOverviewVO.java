package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 综合报表（时间范围内的关键指标）。
 * <p>报表中心按时间范围一次性汇总警情、案件、预警三条主线的关键指标与拆解数据，
 * 区间统一为左闭右开 {@code [beginTime, endTime)}。</p>
 */
@Data
public class ReportOverviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 实际生效的统计开始时间（含） */
    private LocalDateTime beginTime;
    /** 实际生效的统计结束时间（不含） */
    private LocalDateTime endTime;
    /** 趋势粒度：DAY / WEEK / MONTH */
    private String granularity;

    /** 警情总数（按 alarm_time） */
    private Long alarmTotal;
    /** 待处理警情数 */
    private Long pendingAlarms;
    /** 已结案警情数 */
    private Long closedAlarms;
    /** 警情结案率（%） */
    private BigDecimal alarmClosedRate;

    /** 案件总数（按 filing_time） */
    private Long caseTotal;
    /** 已结案案件数 */
    private Long caseClosed;
    /** 案件结案率（%） */
    private BigDecimal caseClosureRate;

    /** 预警总数（按 create_time） */
    private Long warningTotal;
    /** 已解决预警数 */
    private Long warningResolved;
    /** 预警解决率（%） */
    private BigDecimal warningResolveRate;

    /** 警情趋势（按 granularity 分桶，缺失桶补 0） */
    private List<TrendPointVO> alarmTrend;
    /** 警情类型分布（区间内） */
    private List<NameValueVO> alarmTypeDist;
    /** 警情类型 × 部门交叉统计 */
    private List<AlarmTypeDeptVO> alarmTypeDeptCross;
    /** 案件类型与结案率 */
    private List<CaseTypeStatVO> caseTypeStats;
    /** 场所警情排行 Top 10 */
    private List<PlaceAlarmVO> placeAlarmRank;
    /** 高频报警时段（00~23 时，缺失时段补 0） */
    private List<NameValueVO> alarmPeakHours;
    /** 预警处置效率（整体 + 按级别） */
    private WarningEfficiencyVO warningEfficiency;
}
