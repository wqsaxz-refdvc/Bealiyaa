package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 综合报表：预警处置效率汇总行。
 */
@Data
public class WarningEfficiencyDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long total;
    private Long resolved;
    private BigDecimal avgResponseMinutes;
    private BigDecimal avgResolveMinutes;
}
