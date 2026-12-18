package com.smartpolice.system.controller;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.annotation.RateLimit;
import com.smartpolice.common.constant.SecurityConstants;
import com.smartpolice.common.enums.BusinessType;
import com.smartpolice.common.enums.LimitType;
import com.smartpolice.common.result.Result;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.system.domain.dto.LoginRequest;
import com.smartpolice.system.domain.dto.PasswordUpdateRequest;
import com.smartpolice.system.domain.dto.RefreshRequest;
import com.smartpolice.system.domain.vo.RouterVO;
import com.smartpolice.system.domain.vo.TokenVO;
import com.smartpolice.system.domain.vo.UserInfoVO;
import com.smartpolice.system.service.AuthService;
import com.smartpolice.system.service.SysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "认证管理", description = "登录、登出、令牌刷新、当前用户信息")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SysUserService userService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    @RateLimit(key = "auth:login", count = 10, period = 60, type = LimitType.IP,
            message = "登录尝试过于频繁，请 1 分钟后再试")
    public Result<TokenVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "登出")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        String header = request.getHeader(SecurityConstants.AUTHORIZATION_HEADER);
        if (header != null && header.startsWith(SecurityConstants.TOKEN_PREFIX)) {
            authService.logout(header.substring(SecurityConstants.TOKEN_PREFIX.length()).trim());
        }
        return Result.ok();
    }

    @Operation(summary = "刷新访问令牌")
    @PostMapping("/refresh")
    public Result<TokenVO> refresh(@Valid @RequestBody RefreshRequest request) {
        return Result.ok(authService.refresh(request.getRefreshToken()));
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/info")
    public Result<UserInfoVO> info() {
        return Result.ok(authService.getInfo());
    }

    @Operation(summary = "获取当前用户的动态路由")
    @GetMapping("/routers")
    public Result<List<RouterVO>> routers() {
        return Result.ok(authService.getRouters());
    }

    @Operation(summary = "修改自己的密码")
    @PutMapping("/password")
    @Log(title = "个人中心", businessType = BusinessType.UPDATE, saveParam = false)
    public Result<Void> changePassword(@Valid @RequestBody PasswordUpdateRequest request) {
        userService.changePassword(SecurityUtils.getUserId(), request);
        return Result.ok();
    }
}
