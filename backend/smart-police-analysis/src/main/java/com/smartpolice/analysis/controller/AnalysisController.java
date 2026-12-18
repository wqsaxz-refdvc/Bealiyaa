package com.smartpolice.analysis.controller;

import com.smartpolice.analysis.service.AnalysisService;
import com.smartpolice.analysis.vo.NameValueVO;
import com.smartpolice.analysis.vo.ReportOverviewVO;
import com.smartpolice.analysis.vo.TrendPointVO;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "统计分析")
@RestController
@RequestMapping("/analysis")
@RequiredArgsConstructor
public class AnalysisController {

    private final AnalysisService analysisService;

    @Operation(summary = "警情类型分布")
    @GetMapping("/alarm-type")
    @PreAuthorize("@ss.hasPermi('analysis:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:alarm-type", count = 60, period = 60, type = LimitType.USER)
    public Result<List<NameValueVO>> alarmType(@RequestParam(required = false) String beginTime,
                                               @RequestParam(required = false) String endTime) {
        return Result.ok(analysisService.alarmTypeDist(beginTime, endTime));
    }

    @Operation(summary = "案件状态分布")
    @GetMapping("/case-status")
    @PreAuthorize("@ss.hasPermi('analysis:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:case-status", count = 60, period = 60, type = LimitType.USER)
    public Result<List<NameValueVO>> caseStatus() {
        return Result.ok(analysisService.caseStatusDist());
    }

    @Operation(summary = "月度警情趋势")
    @GetMapping("/monthly-trend")
    @PreAuthorize("@ss.hasPermi('analysis:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:monthly-trend", count = 60, period = 60, type = LimitType.USER)
    public Result<List<TrendPointVO>> monthlyTrend(@RequestParam(required = false, defaultValue = "6") Integer months) {
        return Result.ok(analysisService.monthlyTrend(months));
    }

    @Operation(summary = "人员类别分布")
    @GetMapping("/person-type")
    @PreAuthorize("@ss.hasPermi('analysis:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:person-type", count = 60, period = 60, type = LimitType.USER)
    public Result<List<NameValueVO>> personType() {
        return Result.ok(analysisService.personTypeDist());
    }

    @Operation(summary = "场所风险分布")
    @GetMapping("/place-risk")
    @PreAuthorize("@ss.hasPermi('analysis:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:place-risk", count = 60, period = 60, type = LimitType.USER)
    public Result<List<NameValueVO>> placeRisk() {
        return Result.ok(analysisService.placeRiskDist());
    }

    @Operation(summary = "各部门警情数")
    @GetMapping("/dept-alarm")
    @PreAuthorize("@ss.hasPermi('analysis:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:dept-alarm", count = 60, period = 60, type = LimitType.USER)
    public Result<List<NameValueVO>> deptAlarm(@RequestParam(required = false) String beginTime,
                                               @RequestParam(required = false) String endTime) {
        return Result.ok(analysisService.deptAlarmDist(beginTime, endTime));
    }

    @Operation(summary = "综合报表（时间范围内的关键指标）")
    @GetMapping("/report/overview")
    @PreAuthorize("@ss.hasPermi('analysis:report:view')")
    @Log(title = "统计分析", businessType = BusinessType.QUERY)
    @RateLimit(key = "analysis:report-overview", count = 30, period = 60, type = LimitType.USER)
    public Result<ReportOverviewVO> reportOverview(@RequestParam(required = false) String beginTime,
                                                   @RequestParam(required = false) String endTime,
                                                   @RequestParam(required = false) String granularity) {
        return Result.ok(analysisService.reportOverview(beginTime, endTime, granularity));
    }
}
