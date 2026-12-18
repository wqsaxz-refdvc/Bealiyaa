package com.smartpolice.system.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DeptSaveRequest {

    @NotNull(message = "上级部门不能为空")
    private Long parentId;

    @NotBlank(message = "部门编码不能为空")
    private String code;

    @NotBlank(message = "部门名称不能为空")
    private String name;

    private String leader;
    private String phone;
    private Integer sortOrder;
    private String status;
    private Integer shareable;
    private String remark;
}
