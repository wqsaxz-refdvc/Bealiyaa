package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RepeatSubmit;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.Result;
import com.smartpolice.system.domain.dto.ResetPasswordRequest;
import com.smartpolice.system.domain.dto.UserCreateRequest;
import com.smartpolice.system.domain.dto.UserQuery;
import com.smartpolice.system.domain.dto.UserUpdateRequest;
import com.smartpolice.system.domain.vo.OptionVO;
import com.smartpolice.system.domain.vo.UserVO;
import com.smartpolice.system.service.SysUserService;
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

import java.util.List;

@Tag(name = "用户管理")
@RestController
@RequestMapping("/system/users")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService userService;

    @Operation(summary = "分页查询用户")
    @GetMapping
    @PreAuthorize("@ss.hasPermi('system:user:query')")
    public Result<PageResult<UserVO>> page(@Valid UserQuery query) {
        return Result.ok(userService.page(query));
    }

    @Operation(summary = "用户下拉选项")
    @GetMapping("/options")
    @PreAuthorize("@ss.hasPermi('system:user:query')")
    public Result<List<OptionVO>> options() {
        return Result.ok(userService.options());
    }

    @Operation(summary = "用户详情")
    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:user:query')")
    public Result<UserVO> detail(@PathVariable Long id) {
        return Result.ok(userService.get(id));
    }

    @Operation(summary = "新增用户")
    @PostMapping
    @PreAuthorize("@ss.hasPermi('system:user:add')")
    @RepeatSubmit
    @Log(title = "用户管理", businessType = BusinessType.INSERT, saveParam = false)
    public Result<Long> create(@Valid @RequestBody UserCreateRequest request) {
        return Result.ok(userService.create(request));
    }

    @Operation(summary = "修改用户")
    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        userService.update(id, request);
        return Result.ok();
    }

    @Operation(summary = "删除用户")
    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('system:user:delete')")
    @Log(title = "用户管理", businessType = BusinessType.DELETE)
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "重置密码")
    @PutMapping("/{id}/password/reset")
    @PreAuthorize("@ss.hasPermi('system:user:resetPwd')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE, saveParam = false)
    public Result<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(id, request.getPassword());
        return Result.ok();
    }
}
