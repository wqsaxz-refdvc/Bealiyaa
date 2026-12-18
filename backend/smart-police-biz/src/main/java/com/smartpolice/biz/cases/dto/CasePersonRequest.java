package com.smartpolice.biz.cases.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CasePersonRequest {

    @NotNull(message = "人员ID不能为空")
    private Long personId;

    @NotBlank(message = "人员角色不能为空")
    @Size(max = 16, message = "人员角色长度不能超过 16")
    private String roleType;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;
}
