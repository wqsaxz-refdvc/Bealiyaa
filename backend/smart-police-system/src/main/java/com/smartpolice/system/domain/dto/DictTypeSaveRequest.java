package com.smartpolice.system.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DictTypeSaveRequest {

    @NotBlank(message = "字典编码不能为空")
    private String code;

    @NotBlank(message = "字典名称不能为空")
    private String name;

    private Integer sortOrder;
    private String status;
    private String remark;
}
