package com.smartpolice.biz.cases.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CaseUpdateRequest {

    @NotBlank(message = "案件名称不能为空")
    @Size(max = 100, message = "案件名称长度不能超过 100")
    private String name;

    @NotBlank(message = "案件类型不能为空")
    @Size(max = 32, message = "案件类型长度不能超过 32")
    private String caseType;

    @NotNull(message = "立案时间不能为空")
    private LocalDateTime filingTime;

    /** 目标状态；不传表示不改变状态，传入时按状态机校验：不允许回退与越级 */
    private String status;

    private Long alarmId;
    private Long placeId;
    private Long deptId;
    private Long officerId;

    @DecimalMin(value = "0", message = "涉案金额不能为负数")
    private BigDecimal amount;

    private String description;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
