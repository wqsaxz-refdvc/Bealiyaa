package com.smartpolice.analysis.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 驾驶舱人员汇总行。
 */
@Data
public class PersonSummaryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long totalPersons;
    private Long keyPersons;
}
