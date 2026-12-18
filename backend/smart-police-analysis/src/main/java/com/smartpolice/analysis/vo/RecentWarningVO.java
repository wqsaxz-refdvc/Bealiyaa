package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 驾驶舱最新预警条目。
 */
@Data
public class RecentWarningVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String code;
    private String title;
    private String ruleName;
    private String level;
    private String status;
    private Long deptId;
    private String deptName;
    private LocalDateTime createTime;
}
