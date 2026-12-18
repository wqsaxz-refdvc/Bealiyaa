package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 案件类型与结案率统计。
 */
@Data
public class CaseTypeStatVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 案件类型（字典 CASE_TYPE 编码） */
    private String caseType;
    /** 该类型案件总数 */
    private Long total;
    /** 已结案数（status = CLOSED） */
    private Long closed;
    /** 结案率（%）= closed / total * 100，保留两位小数 */
    private BigDecimal closureRate;
}
