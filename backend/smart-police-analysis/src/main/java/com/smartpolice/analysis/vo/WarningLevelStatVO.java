package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按预警级别拆分的处置效率。
 */
@Data
public class WarningLevelStatVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 预警级别（字典 WARN_LEVEL 编码） */
    private String level;
    /** 区间内新增预警总数 */
    private Long total;
    /** 已解决数（status 为 RESOLVED / CLOSED） */
    private Long resolved;
    /** 平均响应时长（分钟）：create_time 到 handle_time */
    private BigDecimal avgResponseMinutes;
    /** 平均解决时长（分钟）：create_time 到 resolve_time */
    private BigDecimal avgResolveMinutes;
}
