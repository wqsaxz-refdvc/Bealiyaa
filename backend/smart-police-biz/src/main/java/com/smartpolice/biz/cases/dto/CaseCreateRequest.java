package com.smartpolice.biz.cases.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CaseCreateRequest {

    @NotBlank(message = "案件名称不能为空")
    @Size(max = 100, message = "案件名称长度不能超过 100")
    private String name;

    @NotBlank(message = "案件类型不能为空")
    @Size(max = 32, message = "案件类型长度不能超过 32")
    private String caseType;

    @NotNull(message = "立案时间不能为空")
    private LocalDateTime filingTime;

    /** 初始状态，缺省为 NOT_FILED；新建仅允许 NOT_FILED / FILED，避免绕过状态机 */
    private String status;

    /** 来源警情 ID，传入时校验存在 */
    private Long alarmId;

    /** 案发场所 ID，传入时校验存在 */
    private Long placeId;

    /** 办案部门 ID，缺省取当前登录人部门；显式指定时需在数据范围内 */
    private Long deptId;

    /** 承办民警 ID，缺省取当前登录人 */
    private Long officerId;

    @DecimalMin(value = "0", message = "涉案金额不能为负数")
    private BigDecimal amount;

    private String description;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
