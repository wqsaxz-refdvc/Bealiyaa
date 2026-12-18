package com.smartpolice.system.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.List;

@Data
public class RoleSaveRequest {

    @NotBlank(message = "角色编码不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9_]{1,31}$", message = "角色编码需以小写字母开头，由小写字母、数字、下划线组成")
    private String code;

    @NotBlank(message = "角色名称不能为空")
    private String name;

    @NotBlank(message = "数据范围不能为空")
    @Pattern(regexp = "^[1-5]$", message = "数据范围取值需为 1-5")
    private String dataScope;

    @NotNull(message = "排序号不能为空")
    private Integer sortOrder;

    private String status;
    private String remark;

    /** 角色拥有的菜单与权限 */
    private List<Long> menuIds;

    /** 数据范围为「自定义部门」时生效 */
    private List<Long> deptIds;
}
