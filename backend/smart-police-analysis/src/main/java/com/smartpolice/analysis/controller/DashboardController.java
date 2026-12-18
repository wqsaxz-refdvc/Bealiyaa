package com.smartpolice.analysis.controller;

import com.smartpolice.analysis.service.DashboardService;
import com.smartpolice.analysis.vo.DashboardVO;
import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.enums.LimitType;
import com.smartpolice.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "驾驶舱")
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "驾驶舱总览（Redis 缓存 + 分布式锁防击穿）")
    @GetMapping("/overview")
    @PreAuthorize("@ss.hasPermi('dashboard:view')")
    @Log(title = "驾驶舱", businessType = BusinessType.QUERY)
    @RateLimit(key = "dashboard:overview", count = 60, period = 60, type = LimitType.USER)
    public Result<DashboardVO> overview() {
        return Result.ok(dashboardService.overview());
    }

    @Operation(summary = "手动刷新统计缓存（清理驾驶舱与分析类缓存）")
    @PostMapping("/refresh")
    @PreAuthorize("@ss.hasPermi('dashboard:view')")
    @Log(title = "驾驶舱", businessType = BusinessType.OTHER)
    @RateLimit(key = "dashboard:refresh", count = 1, period = 5, type = LimitType.USER,
            message = "缓存刷新过于频繁，请稍后再试")
    public Result<Long> refresh() {
        return Result.ok(dashboardService.refreshCache());
    }
}
