package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 驾驶舱场所汇总行。
 */
@Data
public class PlaceSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long totalPlaces;
    private Long highRiskPlaces;
}
