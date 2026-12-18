package com.smartpolice.warning.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 预警记录分页查询条件。
 *
 * <p>时间参数与系统模块的日志查询保持一致，使用 {@code yyyy-MM-ddTHH:mm:ss}（ISO）格式传递。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WarnRecordQuery extends PageQuery {

    private String code;

    private Long ruleId;

    private String level;

    private String status;

    private Long deptId;

    private Long assigneeId;

    private LocalDateTime beginTime;

    private LocalDateTime endTime;
}
