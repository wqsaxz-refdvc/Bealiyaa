package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.OperLogQuery;
import com.smartpolice.system.domain.entity.SysOperLog;
import com.smartpolice.system.service.SysOperLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "操作日志")
@RestController
@RequestMapping("/system/operlogs")
@RequiredArgsConstructor
public class SysOperLogController {

    private final SysOperLogService operLogService;

    @Operation(summary = "分页查询操作日志")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('system:operlog:query')")
    public Result<PageResult<SysOperLog>> page(@Valid OperLogQuery query) {
        return Result.ok(operLogService.page(query));
    }

    @Operation(summary = "删除操作日志")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:operlog:delete')")
    @Log(title = "操作日志", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        operLogService.delete(id);
        return Result.ok();
    }
}
