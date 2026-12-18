package com.smartpolice.system.controller;

import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.LoginLogQuery;
import com.smartpolice.system.domain.entity.SysLoginLog;
import com.smartpolice.system.service.SysLoginLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "登录日志")
@RestController
@RequestMapping("/system/loginlogs")
@RequiredArgsConstructor
public class SysLoginLogController {

    private final SysLoginLogService loginLogService;

    @Operation(summary = "分页查询登录日志")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('system:loginlog:query')")
    public Result<PageResult<SysLoginLog>> page(@Valid LoginLogQuery query) {
        return Result.ok(loginLogService.page(query));
    }
}
