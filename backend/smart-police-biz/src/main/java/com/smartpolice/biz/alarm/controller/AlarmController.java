package com.smartpolice.biz.alarm.controller;

import com.smartpolice.biz.alarm.dto.AlarmCreateRequest;
import com.smartpolice.biz.alarm.dto.AlarmCursorQuery;
import com.smartpolice.biz.alarm.dto.AlarmHandleRequest;
import com.smartpolice.biz.alarm.dto.AlarmQuery;
import com.smartpolice.biz.alarm.dto.AlarmUpdateRequest;
import com.smartpolice.biz.alarm.service.AlarmService;
import com.smartpolice.biz.alarm.vo.AlarmOptionVO;
import com.smartpolice.biz.alarm.vo.AlarmVO;
import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.enums.LimitType;
import com.smartpolice.common.result.CursorPage;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Tag(name = "警情管理")
@RestController
@RequestMapping("/alarms")
@RequiredArgsConstructor
public class AlarmController {

    private final AlarmService alarmService;

    @Operation(summary = "分页查询警情")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('alarm:query')")
    public Result<PageResult<AlarmVO>> page(@Valid AlarmQuery query) {
        return Result.ok(alarmService.page(query));
    }

    @Operation(summary = "游标分页查询警情")
    @GetMapping("/cursor")
    @PreAuthorize("@ss.hasPermi('alarm:query')")
    public Result<CursorPage<AlarmVO>> cursor(@Valid AlarmCursorQuery query) {
        return Result.ok(alarmService.cursor(query));
    }

    @Operation(summary = "警情下拉选项")
    @GetMapping("/options")
    @PreAuthorize("@ss.hasPermi('alarm:query')")
    public Result<List<AlarmOptionVO>> options() {
        return Result.ok(alarmService.options());
    }

    @Operation(summary = "导出警情")
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermi('alarm:export')")
    @RateLimit(key = "alarm:export", count = 5, period = 60, type = LimitType.USER)
    @Log(title = "警情管理", businessType = BusinessType.EXPORT)
    public void export(@Valid AlarmQuery query, HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String fileName = "警情列表_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx";
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + encoded);
        alarmService.export(query, response.getOutputStream());
    }

    @Operation(summary = "警情详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('alarm:query')")
    public Result<AlarmVO> detail(@PathVariable Long id) {
        return Result.ok(alarmService.get(id));
    }

    @Operation(summary = "新增警情")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('alarm:add')")
    @RepeatSubmit
    @Log(title = "警情管理", businessType = BusinessType.INSERT, saveParam = false)
    public Result<Long> create(@Valid @RequestBody AlarmCreateRequest request) {
        return Result.ok(alarmService.create(request));
    }

    @Operation(summary = "修改警情")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('alarm:edit')")
    @Log(title = "警情管理", businessType = BusinessType.UPDATE, saveParam = false)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AlarmUpdateRequest request) {
        alarmService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除警情")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('alarm:delete')")
    @Log(title = "警情管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        alarmService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "处警/结案")
    @PostMapping("/{id}/handle")
    @PreAuthorize("@ss.hasPermi('alarm:handle')")
    @Log(title = "警情管理", businessType = BusinessType.HANDLE)
    public Result<Void> handle(@PathVariable Long id, @Valid @RequestBody AlarmHandleRequest request) {
        alarmService.handle(id, request);
        return Result.ok();
    }
}
