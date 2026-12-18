package com.smartpolice.warning.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.enums.LimitType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.warning.dto.WarnAssignRequest;
import com.smartpolice.warning.dto.WarnHandleRequest;
import com.smartpolice.warning.dto.WarnRecordQuery;
import com.smartpolice.warning.dto.WarnReviewRequest;
import com.smartpolice.warning.engine.WarningEngine;
import com.smartpolice.warning.service.WarnRecordService;
import com.smartpolice.warning.vo.WarnRecordDetailVO;
import com.smartpolice.warning.vo.WarnRecordVO;
import com.smartpolice.warning.vo.WarnScanResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "预警记录")
@RestController
@RequestMapping("/warnings/records")
@RequiredArgsConstructor
public class WarnRecordController {

    private final WarnRecordService recordService;
    private final WarningEngine warningEngine;

    @Operation(summary = "分页查询预警记录")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('warning:record:query')")
    public Result<PageResult<WarnRecordVO>> page(@Valid WarnRecordQuery query) {
        return Result.ok(recordService.page(query));
    }

    @Operation(summary = "预警记录详情（含处置流水）")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('warning:record:query')")
    public Result<WarnRecordDetailVO> detail(@PathVariable Long id) {
        return Result.ok(recordService.detail(id));
    }

    /**
     * 手动全量扫描是重操作（逐条规则聚合查询），同时做用户维度限流与防重复提交；
     * 返回成功/失败规则数与新增预警数，便于排障时定位是哪条规则失败。
     */
    @Operation(summary = "手动触发一次全量预警扫描")
    @PostMapping("/scan")
    @PreAuthorize("@ss.hasPermi('warning:rule:toggle')")
    @RateLimit(key = "warnings:scan", count = 3, period = 60, type = LimitType.USER,
            message = "预警扫描过于频繁，请稍后再试")
    @RepeatSubmit(interval = 10, message = "预警扫描正在执行，请勿重复提交")
    @Log(title = "预警扫描", businessType = BusinessType.OTHER)
    public Result<WarnScanResultVO> scan() {
        return Result.ok(warningEngine.scanAll());
    }

    @Operation(summary = "派发预警")
    @PostMapping("/{id}/assign")
    @PreAuthorize("@ss.hasPermi('warning:record:assign')")
    @Log(title = "预警处置", businessType = BusinessType.HANDLE)
    public Result<Void> assign(@PathVariable Long id, @Valid @RequestBody WarnAssignRequest request) {
        recordService.assign(id, request);
        return Result.ok();
    }

    @Operation(summary = "接单处理")
    @PostMapping("/{id}/handle")
    @PreAuthorize("@ss.hasPermi('warning:record:handle')")
    @Log(title = "预警处置", businessType = BusinessType.HANDLE)
    public Result<Void> handle(@PathVariable Long id, @Valid @RequestBody(required = false) WarnHandleRequest request) {
        recordService.handle(id, request);
        return Result.ok();
    }

    @Operation(summary = "提交复核")
    @PostMapping("/{id}/submit-review")
    @PreAuthorize("@ss.hasPermi('warning:record:handle')")
    @Log(title = "预警处置", businessType = BusinessType.HANDLE)
    public Result<Void> submitReview(@PathVariable Long id,
                                     @Valid @RequestBody(required = false) WarnHandleRequest request) {
        recordService.submitReview(id, request);
        return Result.ok();
    }

    @Operation(summary = "复核（通过/退回）")
    @PostMapping("/{id}/review")
    @PreAuthorize("@ss.hasPermi('warning:record:review')")
    @Log(title = "预警处置", businessType = BusinessType.HANDLE)
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody WarnReviewRequest request) {
        recordService.review(id, request);
        return Result.ok();
    }

    @Operation(summary = "关闭预警")
    @PostMapping("/{id}/close")
    @PreAuthorize("@ss.hasPermi('warning:record:close')")
    @Log(title = "预警处置", businessType = BusinessType.HANDLE)
    public Result<Void> close(@PathVariable Long id, @Valid @RequestBody(required = false) WarnHandleRequest request) {
        recordService.close(id, request);
        return Result.ok();
    }
}
