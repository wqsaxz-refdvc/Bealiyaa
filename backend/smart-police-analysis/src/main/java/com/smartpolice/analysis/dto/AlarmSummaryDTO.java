package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 驾驶舱警情区间汇总行（今日 / 昨日 / 近 7 日）。
 *
 * <p>总量与待处理数已改为读预计算的维度汇总表 stat_alarm_dim，不再由本 DTO 承载；
 * 保留的三个字段都只扫近 7 天区间，走 idx_alarm_time 范围扫描。</p>
 */
@Data
public class AlarmSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long todayAlarms;
    private Long yesterdayAlarms;
    private Long weekAlarms;
}
