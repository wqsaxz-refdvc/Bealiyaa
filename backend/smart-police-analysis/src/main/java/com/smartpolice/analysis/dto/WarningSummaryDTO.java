package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 驾驶舱预警汇总行。
 */
@Data
public class WarningSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long pendingWarnings;
}
