package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 综合报表：时间范围内警情汇总行。
 */
@Data
public class AlarmRangeSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long alarmTotal;
    private Long pendingAlarms;
    private Long closedAlarms;
}
