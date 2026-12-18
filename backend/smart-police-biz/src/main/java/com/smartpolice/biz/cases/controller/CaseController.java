package com.smartpolice.biz.cases.controller;

import com.smartpolice.biz.cases.dto.CaseCreateRequest;
import com.smartpolice.biz.cases.dto.CasePersonRequest;
import com.smartpolice.biz.cases.dto.CaseQuery;
import com.smartpolice.biz.cases.dto.CaseUpdateRequest;
import com.smartpolice.biz.cases.service.CaseService;
import com.smartpolice.biz.cases.vo.CaseVO;
import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.enums.LimitType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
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
import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "案件管理")
@RestController
@RequestMapping("/cases")
@RequiredArgsConstructor
public class CaseController {

    private final CaseService caseService;

    @Operation(summary = "分页查询案件")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('case:query')")
    public Result<PageResult<CaseVO>> page(@Valid CaseQuery query) {
        return Result.ok(caseService.page(query));
    }

    @Operation(summary = "案件详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('case:query')")
    public Result<CaseVO> detail(@PathVariable Long id) {
        return Result.ok(caseService.get(id));
    }

    @Operation(summary = "新增案件")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('case:add')")
    @RepeatSubmit
    @Log(title = "案件管理", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody CaseCreateRequest request) {
        return Result.ok(caseService.create(request));
    }

    @Operation(summary = "修改案件")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('case:edit')")
    @Log(title = "案件管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CaseUpdateRequest request) {
        caseService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除案件")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('case:delete')")
    @Log(title = "案件管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        caseService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "覆盖式保存关联人员")
    @PutMapping("/{id}/persons")
    @PreAuthorize("@ss.hasPermi('case:person')")
    @Log(title = "案件管理", businessType = BusinessType.UPDATE)
    public Result<Void> savePersons(@PathVariable Long id,
                                    @Valid @RequestBody List<CasePersonRequest> persons) {
        caseService.savePersons(id, persons);
        return Result.ok();
    }

    @Operation(summary = "案件结案")
    @PostMapping("/{id}/close")
    @PreAuthorize("@ss.hasPermi('case:close')")
    @Log(title = "案件管理", businessType = BusinessType.HANDLE)
    public Result<Void> close(@PathVariable Long id) {
        caseService.close(id);
        return Result.ok();
    }

    @Operation(summary = "导出案件列表")
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermi('case:query')")
    @RateLimit(key = "case:export", count = 5, period = 60, type = LimitType.USER)
    @Log(title = "案件管理", businessType = BusinessType.EXPORT)
    public void export(@Valid CaseQuery query, HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename("案件列表.xlsx", StandardCharsets.UTF_8).build().toString());
        caseService.export(query, response.getOutputStream());
    }
}
