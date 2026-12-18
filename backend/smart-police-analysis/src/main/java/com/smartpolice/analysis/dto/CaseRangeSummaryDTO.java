package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 综合报表：时间范围内案件汇总行。
 */
@Data
public class CaseRangeSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long caseTotal;
    private Long caseClosed;
}
