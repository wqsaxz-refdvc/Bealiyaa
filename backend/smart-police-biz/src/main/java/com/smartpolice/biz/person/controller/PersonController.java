package com.smartpolice.biz.person.controller;

import com.smartpolice.biz.person.dto.PersonCreateRequest;
import com.smartpolice.biz.person.dto.PersonQuery;
import com.smartpolice.biz.person.dto.PersonUpdateRequest;
import com.smartpolice.biz.person.service.PersonService;
import com.smartpolice.biz.person.vo.PersonVO;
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

@Tag(name = "人员管理")
@RestController
@RequestMapping("/persons")
@RequiredArgsConstructor
public class PersonController {

    private static final DateTimeFormatter FILE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final PersonService personService;

    @Operation(summary = "分页查询人员")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('person:query')")
    public Result<PageResult<PersonVO>> page(@Valid PersonQuery query) {
        return Result.ok(personService.page(query));
    }

    @Operation(summary = "导出人员数据")
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermi('person:export')")
    @RateLimit(key = "person:export", count = 5, period = 60, type = LimitType.USER, message = "导出过于频繁，请稍后再试")
    @Log(title = "人员管理", businessType = BusinessType.EXPORT)
    public void export(@Valid PersonQuery query, HttpServletResponse response) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String fileName = "人员数据_" + LocalDateTime.now().format(FILE_TIME_FORMATTER) + ".xlsx";
        response.setHeader("Content-Disposition",
                "attachment;filename*=UTF-8''" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        personService.export(query, response.getOutputStream());
    }

    @Operation(summary = "人员详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('person:query')")
    public Result<PersonVO> detail(@PathVariable Long id) {
        return Result.ok(personService.get(id));
    }

    @Operation(summary = "新增人员")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('person:add')")
    @RepeatSubmit
    @Log(title = "人员管理", businessType = BusinessType.INSERT, saveParam = false)
    public Result<Long> create(@Valid @RequestBody PersonCreateRequest request) {
        return Result.ok(personService.create(request));
    }

    @Operation(summary = "修改人员")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('person:edit')")
    @Log(title = "人员管理", businessType = BusinessType.UPDATE, saveParam = false)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody PersonUpdateRequest request) {
        personService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除人员")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('person:delete')")
    @Log(title = "人员管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        personService.delete(id);
        return Result.ok();
    }
}
