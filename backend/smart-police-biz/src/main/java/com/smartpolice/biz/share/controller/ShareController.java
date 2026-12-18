package com.smartpolice.biz.share.controller;

import com.smartpolice.biz.share.dto.ShareApplyRequest;
import com.smartpolice.biz.share.dto.ShareApproveRequest;
import com.smartpolice.biz.share.dto.ShareQuery;
import com.smartpolice.biz.share.service.ShareService;
import com.smartpolice.biz.share.vo.ShareDataVO;
import com.smartpolice.biz.share.vo.ShareRecordVO;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "数据共享")
@RestController
@RequestMapping("/shares")
@RequiredArgsConstructor
public class ShareController {

    private final ShareService shareService;

    @Operation(summary = "分页查询共享记录")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('share:apply:query')")
    public Result<PageResult<ShareRecordVO>> page(@Valid ShareQuery query) {
        return Result.ok(shareService.page(query));
    }

    @Operation(summary = "共享记录详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('share:apply:query')")
    public Result<ShareRecordVO> detail(@PathVariable Long id) {
        return Result.ok(shareService.get(id));
    }

    @Operation(summary = "发起共享申请")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('share:apply:add')")
    @RepeatSubmit
    @Log(title = "数据共享", businessType = BusinessType.INSERT)
    public Result<Long> apply(@Valid @RequestBody ShareApplyRequest request) {
        return Result.ok(shareService.apply(request));
    }

    @Operation(summary = "审批共享申请")
    @PutMapping("/{id}/approve")
    @PreAuthorize("@ss.hasPermi('share:approve:handle')")
    @Log(title = "数据共享", businessType = BusinessType.HANDLE)
    public Result<Void> approve(@PathVariable Long id, @Valid @RequestBody ShareApproveRequest request) {
        shareService.approve(id, request);
        return Result.ok();
    }

    @Operation(summary = "接收方确认接收")
    @PutMapping("/{id}/receive")
    @PreAuthorize("@ss.hasPermi('share:apply:query')")
    @Log(title = "数据共享", businessType = BusinessType.HANDLE)
    public Result<Void> receive(@PathVariable Long id) {
        shareService.receive(id);
        return Result.ok();
    }

    @Operation(summary = "查看共享数据快照（脱敏）")
    @GetMapping("/{id}/data")
    @PreAuthorize("@ss.hasPermi('share:apply:query')")
    public Result<List<ShareDataVO>> data(@PathVariable Long id) {
        return Result.ok(shareService.data(id));
    }
}
