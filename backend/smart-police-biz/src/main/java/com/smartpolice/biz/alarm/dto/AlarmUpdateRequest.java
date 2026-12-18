package com.smartpolice.biz.alarm.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 修改警情请求。字段与新增一致，编号、状态由系统维护，不接受前端传入。
 */
@Data
public class AlarmUpdateRequest {

    @NotBlank(message = "警情标题不能为空")
    @Size(max = 100, message = "警情标题长度不能超过 100")
    private String title;

    @NotBlank(message = "警情类型不能为空")
    @Size(max = 32, message = "警情类型长度不能超过 32")
    private String alarmType;

    @NotNull(message = "报警时间不能为空")
    private LocalDateTime alarmTime;

    private Long placeId;

    /**
     * 修改时是否显式传入了 placeId（含显式 null）。
     * 接口约定「不传 = 保持原关联，传 null = 解除关联」，Jackson 对省略字段不会调用 setter，
     * 仅凭 placeId 字段值无法区分两种语义，因此在 setter 中记录字段是否出现。
     */
    @JsonIgnore
    private boolean placeIdPresent;

    @JsonSetter("placeId")
    public void setPlaceId(Long placeId) {
        this.placeId = placeId;
        this.placeIdPresent = true;
    }

    @JsonIgnore
    public boolean isPlaceIdPresent() {
        return placeIdPresent;
    }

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
