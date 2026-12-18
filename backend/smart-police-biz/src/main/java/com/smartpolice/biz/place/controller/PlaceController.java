package com.smartpolice.biz.place.controller;

import com.smartpolice.biz.place.dto.PlaceCreateRequest;
import com.smartpolice.biz.place.dto.PlaceQuery;
import com.smartpolice.biz.place.dto.PlaceUpdateRequest;
import com.smartpolice.biz.place.service.PlaceService;
import com.smartpolice.biz.place.vo.PlaceImportResultVO;
import com.smartpolice.biz.place.vo.PlaceVO;
import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.enums.LimitType;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Tag(name = "场所管理")
@RestController
@RequestMapping("/places")
@RequiredArgsConstructor
public class PlaceController {

    private final PlaceService placeService;

    @Operation(summary = "分页查询场所")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('place:query')")
    public Result<PageResult<PlaceVO>> page(@Valid PlaceQuery query) {
        return Result.ok(placeService.page(query));
    }

    @Operation(summary = "场所下拉列表")
    @GetMapping("/all")
    @PreAuthorize("@ss.hasPermi('place:query')")
    public Result<List<PlaceVO>> all() {
        return Result.ok(placeService.all());
    }

    @Operation(summary = "场所详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('place:query')")
    public Result<PlaceVO> detail(@PathVariable Long id) {
        return Result.ok(placeService.get(id));
    }

    @Operation(summary = "新增场所")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('place:add')")
    @RepeatSubmit
    @Log(title = "场所管理", businessType = BusinessType.INSERT)
    public Result<Long> create(@Valid @RequestBody PlaceCreateRequest request) {
        return Result.ok(placeService.create(request));
    }

    @Operation(summary = "修改场所")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('place:edit')")
    @Log(title = "场所管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody PlaceUpdateRequest request) {
        placeService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除场所")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('place:delete')")
    @Log(title = "场所管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        placeService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "导入场所")
    @PostMapping("/import")
    @PreAuthorize("@ss.hasPermi('place:add')")
    @RateLimit(key = "place:import", count = 10, period = 60, type = LimitType.USER)
    @Log(title = "场所管理", businessType = BusinessType.IMPORT, saveParam = false)
    public Result<PlaceImportResultVO> importExcel(
            @RequestParam(value = "file", required = false) MultipartFile file) {
        return Result.ok(placeService.importExcel(file));
    }
}
