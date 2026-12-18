package com.smartpolice.system.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class MenuSaveRequest {

    @NotNull(message = "上级菜单不能为空")
    private Long parentId;

    @NotBlank(message = "菜单名称不能为空")
    private String name;

    @NotNull(message = "排序号不能为空")
    private Integer sortOrder;

    @Pattern(regexp = "^[MCF]$", message = "菜单类型需为 M/C/F")
    @NotBlank(message = "菜单类型不能为空")
    private String menuType;

    private String path;
    private String component;
    private String visible;
    private String icon;
    private String perms;
    private String status;
    private String remark;
}
