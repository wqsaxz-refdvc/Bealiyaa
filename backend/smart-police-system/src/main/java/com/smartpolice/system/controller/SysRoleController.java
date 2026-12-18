package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.domain.PageQuery;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.RoleSaveRequest;
import com.smartpolice.system.domain.entity.SysRole;
import com.smartpolice.system.service.SysRoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "角色管理")
@RestController
@RequestMapping("/system/roles")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService roleService;

    @Operation(summary = "分页查询角色")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    public Result<PageResult<SysRole>> page(@Valid PageQuery pageQuery,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String status) {
        return Result.ok(roleService.page(pageQuery, keyword, status));
    }

    @Operation(summary = "全部角色（下拉选项）")
    @GetMapping("/all")
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    public Result<List<SysRole>> all() {
        return Result.ok(roleService.listAll());
    }

    @Operation(summary = "角色详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    public Result<SysRole> detail(@PathVariable Long id) {
        return Result.ok(roleService.getById(id));
    }

    @Operation(summary = "角色已分配的菜单 ID")
    @GetMapping("/{id}/menu-ids")
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    public Result<List<Long>> menuIds(@PathVariable Long id) {
        return Result.ok(roleService.listMenuIds(id));
    }

    @Operation(summary = "角色自定义数据范围部门 ID")
    @GetMapping("/{id}/dept-ids")
    @PreAuthorize("@ss.hasPermi('system:role:query')")
    public Result<List<Long>> deptIds(@PathVariable Long id) {
        return Result.ok(roleService.listDeptIds(id));
    }

    @Operation(summary = "新增角色")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('system:role:add')")
    @RepeatSubmit
    @Log(title = "角色管理", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody RoleSaveRequest request) {
        return Result.ok(roleService.create(request));
    }

    @Operation(summary = "修改角色")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest request) {
        roleService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除角色")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:role:delete')")
    @Log(title = "角色管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return Result.ok();
    }
}
