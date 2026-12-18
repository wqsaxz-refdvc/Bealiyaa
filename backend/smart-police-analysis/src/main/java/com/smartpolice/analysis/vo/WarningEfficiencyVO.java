package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 预警处置效率。
 * <p>响应时长取 create_time → handle_time，解决时长取 create_time → resolve_time；
 * 只有对应时间非空的记录才参与平均，避免未处理预警把平均值拉低。</p>
 */
@Data
public class WarningEfficiencyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 区间内新增预警总数（按 create_time 落在区间内统计） */
    private Long total;
    /** 已解决数（RESOLVED / CLOSED） */
    private Long resolved;
    /** 未解决数 = total - resolved */
    private Long pending;
    /** 解决率（%）= resolved / total * 100 */
    private BigDecimal resolveRate;
    /** 平均响应时长（分钟） */
    private BigDecimal avgResponseMinutes;
    /** 平均解决时长（分钟） */
    private BigDecimal avgResolveMinutes;
    /** 按级别拆分的处置效率 */
    private List<WarningLevelStatVO> byLevel;
}
