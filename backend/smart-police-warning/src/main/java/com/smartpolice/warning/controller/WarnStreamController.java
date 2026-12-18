package com.smartpolice.warning.controller;

import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.warning.notify.SseNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "预警推送")
@RestController
@RequestMapping("/warnings")
@RequiredArgsConstructor
public class WarnStreamController {

    private final SseNotificationService sseNotificationService;

    /**
     * SSE 实时推送，登录即可访问（令牌通过 {@code ?token=} 传递，JwtAuthenticationFilter 已支持查询参数令牌）。
     *
     * <p>这里故意不声明 {@code produces = text/event-stream}：这样未登录/鉴权失败时
     * GlobalExceptionHandler 仍能按 JSON 返回错误；正常返回 SseEmitter 时 Spring MVC 会自动把
     * Content-Type 设为 text/event-stream。</p>
     */
    @Operation(summary = "订阅预警实时推送（SSE）")
    @GetMapping("/stream")
    public SseEmitter stream() {
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }
        return sseNotificationService.subscribe(user.getUserId());
    }
}
