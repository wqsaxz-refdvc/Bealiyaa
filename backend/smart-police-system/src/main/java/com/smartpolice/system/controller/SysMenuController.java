package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.MenuSaveRequest;
import com.smartpolice.system.domain.vo.MenuVO;
import com.smartpolice.system.service.SysMenuService;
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

@Tag(name = "菜单管理")
@RestController
@RequestMapping("/system/menus")
@RequiredArgsConstructor
public class SysMenuController {

    private final SysMenuService menuService;

    @Operation(summary = "菜单树")
    @GetMapping("/tree")
    @PreAuthorize("@ss.hasPermi('system:menu:query')")
    public Result<List<MenuVO>> tree(@RequestParam(required = false) String name,
                                     @RequestParam(required = false) String status) {
        return Result.ok(menuService.tree(name, status));
    }

    @Operation(summary = "新增菜单")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('system:menu:add')")
    @RepeatSubmit
    @Log(title = "菜单管理", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody MenuSaveRequest request) {
        return Result.ok(menuService.create(request));
    }

    @Operation(summary = "修改菜单")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:menu:edit')")
    @Log(title = "菜单管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody MenuSaveRequest request) {
        menuService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除菜单")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:menu:delete')")
    @Log(title = "菜单管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        menuService.delete(id);
        return Result.ok();
    }
}
