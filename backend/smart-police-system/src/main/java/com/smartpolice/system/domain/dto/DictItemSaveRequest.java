package com.smartpolice.system.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DictItemSaveRequest {

    @NotNull(message = "所属字典类型不能为空")
    private Long dictTypeId;

    @NotBlank(message = "字典项编码不能为空")
    private String code;

    @NotBlank(message = "字典项名称不能为空")
    private String name;

    private String value;
    private Integer sortOrder;
    private String status;
    private String remark;
}
