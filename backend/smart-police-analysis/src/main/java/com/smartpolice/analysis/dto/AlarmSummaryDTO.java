package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 驾驶舱警情汇总行（一条 SQL 条件聚合的承载体）。
 */
@Data
public class AlarmSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long totalAlarms;
    private Long todayAlarms;
    private Long yesterdayAlarms;
    private Long weekAlarms;
    private Long pendingAlarms;
}
