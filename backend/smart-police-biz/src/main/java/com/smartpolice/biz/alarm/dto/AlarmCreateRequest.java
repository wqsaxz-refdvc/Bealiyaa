package com.smartpolice.biz.alarm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 新增警情请求。
 */
@Data
public class AlarmCreateRequest {

    @NotBlank(message = "警情标题不能为空")
    @Size(max = 100, message = "警情标题长度不能超过 100")
    private String title;

    @NotBlank(message = "警情类型不能为空")
    @Size(max = 32, message = "警情类型长度不能超过 32")
    private String alarmType;

    @NotNull(message = "报警时间不能为空")
    private LocalDateTime alarmTime;

    private Long placeId;

    @NotBlank(message = "发生地点不能为空")
    @Size(max = 255, message = "发生地点长度不能超过 255")
    private String address;

    private BigDecimal longitude;
    private BigDecimal latitude;

    @Size(max = 50, message = "报警人长度不能超过 50")
    private String reporter;

    @Size(max = 20, message = "报警人电话长度不能超过 20")
    private String reporterPhone;

    @Size(max = 32, message = "警情来源长度不能超过 32")
    private String source;

    @Size(max = 16, message = "紧急程度长度不能超过 16")
    private String level;

    private String description;

    private Long deptId;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
