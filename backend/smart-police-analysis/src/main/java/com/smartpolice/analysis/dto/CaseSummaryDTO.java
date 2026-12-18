package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 驾驶舱案件汇总行。
 */
@Data
public class CaseSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long totalCases;
    private Long ongoingCases;
}
