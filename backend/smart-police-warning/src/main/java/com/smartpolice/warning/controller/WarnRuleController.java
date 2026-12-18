package com.smartpolice.warning.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.warning.dto.WarnRuleQuery;
import com.smartpolice.warning.dto.WarnRuleSaveRequest;
import com.smartpolice.warning.dto.WarnRuleToggleRequest;
import com.smartpolice.warning.service.WarnRuleService;
import com.smartpolice.warning.vo.WarnRuleVO;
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

@Tag(name = "预警规则")
@RestController
@RequestMapping("/warnings/rules")
@RequiredArgsConstructor
public class WarnRuleController {

    private final WarnRuleService ruleService;

    @Operation(summary = "分页查询预警规则")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('warning:rule:query')")
    public Result<PageResult<WarnRuleVO>> page(@Valid WarnRuleQuery query) {
        return Result.ok(ruleService.page(query));
    }

    @Operation(summary = "预警规则详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('warning:rule:query')")
    public Result<WarnRuleVO> detail(@PathVariable Long id) {
        return Result.ok(ruleService.get(id));
    }

    @Operation(summary = "新增预警规则")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('warning:rule:add')")
    @RepeatSubmit
    @Log(title = "预警规则", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody WarnRuleSaveRequest request) {
        return Result.ok(ruleService.create(request));
    }

    @Operation(summary = "修改预警规则")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('warning:rule:edit')")
    @Log(title = "预警规则", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody WarnRuleSaveRequest request) {
        ruleService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除预警规则")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('warning:rule:delete')")
    @Log(title = "预警规则", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        ruleService.delete(id);
        return Result.ok();
    }

    /**
     * 启停规则。同时兼容查询参数 {@code ?enabled=true} 与 JSON 请求体 {@code {"enabled": true}}，
     * 因为接口契约只约定了参数名 enabled，没有限定传递位置。
     */
    @Operation(summary = "启停预警规则")
    @PutMapping("/{id}/toggle")
    @PreAuthorize("@ss.hasPermi('warning:rule:toggle')")
    @Log(title = "预警规则", businessType = BusinessType.UPDATE)
    public Result<Void> toggle(@PathVariable Long id,
                               @RequestParam(value = "enabled", required = false) Boolean enabled,
                               @RequestBody(required = false) WarnRuleToggleRequest request) {
        Boolean target = enabled != null ? enabled : (request == null ? null : request.getEnabled());
        ruleService.toggle(id, target);
        return Result.ok();
    }
}
