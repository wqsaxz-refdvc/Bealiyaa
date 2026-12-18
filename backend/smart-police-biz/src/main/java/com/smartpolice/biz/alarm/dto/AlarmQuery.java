package com.smartpolice.biz.alarm.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 警情查询条件（分页、游标、导出共用）。
 *
 * <p>时间参数用字符串接收，由服务层统一解析，兼容前端回传的
 * {@code yyyy-MM-dd HH:mm:ss}（与 JSON 输出一致）以及 ISO/日期格式，
 * 避免查询参数绑定格式与 JSON 输出格式不一致导致 400。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AlarmQuery extends PageQuery {

    private String code;
    private String title;
    private String alarmType;
    private String level;
    private String status;
    private Long deptId;
    private Long placeId;
    private String beginTime;
    private String endTime;

    /** 仅看我承办的警情 */
    private Boolean onlyMine;

    /** 内部字段：解析后的时间范围，Mapper 使用 */
    @JsonIgnore
    private LocalDateTime beginTimeValue;

    @JsonIgnore
    private LocalDateTime endTimeValue;

    /** 内部字段：onlyMine 生效时填充当前登录用户 ID，Mapper 使用 */
    @JsonIgnore
    private Long handleUserId;
}
