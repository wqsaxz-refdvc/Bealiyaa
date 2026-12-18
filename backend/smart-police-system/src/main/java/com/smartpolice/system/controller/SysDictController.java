package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.domain.PageQuery;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.DictItemSaveRequest;
import com.smartpolice.system.domain.dto.DictTypeSaveRequest;
import com.smartpolice.system.domain.entity.SysDictItem;
import com.smartpolice.system.domain.entity.SysDictType;
import com.smartpolice.system.domain.vo.DictItemVO;
import com.smartpolice.system.service.SysDictService;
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

import java.util.List;

@Tag(name = "数据字典")
@RestController
@RequestMapping("/system/dict")
@RequiredArgsConstructor
public class SysDictController {

    private final SysDictService dictService;

    @Operation(summary = "分页查询字典类型")
    @GetMapping("/types")
    @PreAuthorize("@ss.hasPermi('system:dict:query')")
    public Result<PageResult<SysDictType>> pageTypes(@Valid PageQuery pageQuery,
                                                     @RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) String status) {
        return Result.ok(dictService.pageTypes(pageQuery, keyword, status));
    }

    @Operation(summary = "全部字典类型")
    @GetMapping("/types/all")
    @PreAuthorize("@ss.hasPermi('system:dict:query')")
    public Result<List<SysDictType>> allTypes() {
        return Result.ok(dictService.listTypes());
    }

    @Operation(summary = "字典类型下的字典项")
    @GetMapping("/types/{id}/items")
    @PreAuthorize("@ss.hasPermi('system:dict:query')")
    public Result<List<SysDictItem>> items(@PathVariable Long id) {
        return Result.ok(dictService.listItems(id));
    }

    @Operation(summary = "按字典编码获取字典项（带缓存，登录用户均可访问）")
    @GetMapping("/data/{typeCode}")
    public Result<List<DictItemVO>> data(@PathVariable String typeCode) {
        return Result.ok(dictService.itemsByTypeCode(typeCode));
    }

    @Operation(summary = "新增字典类型")
    @PostMapping("/types")
    @PreAuthorize("@ss.hasPermi('system:dict:add')")
    @RepeatSubmit
    @Log(title = "字典管理", businessType = BusinessType.INSERT)
    public Result<Long> createType(@Valid @RequestBody DictTypeSaveRequest request) {
        return Result.ok(dictService.createType(request));
    }

    @Operation(summary = "修改字典类型")
    @PutMapping("/types/{id}")
    @PreAuthorize("@ss.hasPermi('system:dict:edit')")
    @Log(title = "字典管理", businessType = BusinessType.UPDATE)
    public Result<Void> updateType(@PathVariable Long id, @Valid @RequestBody DictTypeSaveRequest request) {
        dictService.updateType(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除字典类型")
    @DeleteMapping("/types/{id}")
    @PreAuthorize("@ss.hasPermi('system:dict:delete')")
    @Log(title = "字典管理", businessType = BusinessType.DELETE)
    public Result<Void> deleteType(@PathVariable Long id) {
        dictService.deleteType(id);
        return Result.ok();
    }

    @Operation(summary = "新增字典项")
    @PostMapping("/items")
    @PreAuthorize("@ss.hasPermi('system:dict:add')")
    @RepeatSubmit
    @Log(title = "字典管理", businessType = BusinessType.INSERT)
    public Result<Long> createItem(@Valid @RequestBody DictItemSaveRequest request) {
        return Result.ok(dictService.createItem(request));
    }

    @Operation(summary = "修改字典项")
    @PutMapping("/items/{id}")
    @PreAuthorize("@ss.hasPermi('system:dict:edit')")
    @Log(title = "字典管理", businessType = BusinessType.UPDATE)
    public Result<Void> updateItem(@PathVariable Long id, @Valid @RequestBody DictItemSaveRequest request) {
        dictService.updateItem(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除字典项")
    @DeleteMapping("/items/{id}")
    @PreAuthorize("@ss.hasPermi('system:dict:delete')")
    @Log(title = "字典管理", businessType = BusinessType.DELETE)
    public Result<Void> deleteItem(@PathVariable Long id) {
        dictService.deleteItem(id);
        return Result.ok();
    }
}
