package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.DeptSaveRequest;
import com.smartpolice.system.domain.entity.SysDept;
import com.smartpolice.system.domain.vo.DeptVO;
import com.smartpolice.system.service.SysDeptService;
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

@Tag(name = "部门管理")
@RestController
@RequestMapping("/system/depts")
@RequiredArgsConstructor
public class SysDeptController {

    private final SysDeptService deptService;

    @Operation(summary = "部门树")
    @GetMapping("/tree")
    @PreAuthorize("@ss.hasPermi('system:dept:query')")
    public Result<List<DeptVO>> tree(@RequestParam(required = false) String name,
                                     @RequestParam(required = false) String status) {
        return Result.ok(deptService.tree(name, status));
    }

    @Operation(summary = "全部部门（下拉选项）")
    @GetMapping("/all")
    @PreAuthorize("@ss.hasPermi('system:dept:query')")
    public Result<List<SysDept>> all() {
        return Result.ok(deptService.listAll());
    }

    @Operation(summary = "新增部门")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('system:dept:add')")
    @RepeatSubmit
    @Log(title = "部门管理", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody DeptSaveRequest request) {
        return Result.ok(deptService.create(request));
    }

    @Operation(summary = "修改部门")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:dept:edit')")
    @Log(title = "部门管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody DeptSaveRequest request) {
        deptService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除部门")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:dept:delete')")
    @Log(title = "部门管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        deptService.delete(id);
        return Result.ok();
    }
}
