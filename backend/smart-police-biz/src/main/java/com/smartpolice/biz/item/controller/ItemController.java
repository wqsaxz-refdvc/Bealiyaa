package com.smartpolice.biz.item.controller;

import com.smartpolice.biz.item.dto.ItemCreateRequest;
import com.smartpolice.biz.item.dto.ItemQuery;
import com.smartpolice.biz.item.dto.ItemUpdateRequest;
import com.smartpolice.biz.item.service.ItemService;
import com.smartpolice.biz.item.vo.ItemVO;
import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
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
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "物品管理")
@RestController
@RequestMapping("/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    @Operation(summary = "分页查询物品")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('item:query')")
    public Result<PageResult<ItemVO>> page(@Valid ItemQuery query) {
        return Result.ok(itemService.page(query));
    }

    @Operation(summary = "物品详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('item:query')")
    public Result<ItemVO> detail(@PathVariable Long id) {
        return Result.ok(itemService.get(id));
    }

    @Operation(summary = "新增物品")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('item:add')")
    @RepeatSubmit
    @Log(title = "物品管理", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody ItemCreateRequest request) {
        return Result.ok(itemService.create(request));
    }

    @Operation(summary = "修改物品")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('item:edit')")
    @Log(title = "物品管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody ItemUpdateRequest request) {
        itemService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除物品")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('item:delete')")
    @Log(title = "物品管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        itemService.delete(id);
        return Result.ok();
    }
}
