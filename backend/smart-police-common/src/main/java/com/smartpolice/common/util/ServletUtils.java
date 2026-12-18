package com.smartpolice.common.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Servlet 上下文工具。
 */
public final class ServletUtils {

    private ServletUtils() {
    }

    public static HttpServletRequest getRequest() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes == null ? null : attributes.getRequest();
    }

    /**
     * 是否信任 X-Forwarded-For 等代理头，由 smartpolice.security.trust-forwarded-for 在启动时注入。
     * 默认 false：请求头可被客户端伪造，用于绕过按 IP 的限流或污染审计日志。
     */
    private static volatile boolean trustForwardedFor = false;

    /**
     * 启动时由 SecurityProperties 注入代理头信任开关。
     */
    public static void configureTrustForwardedFor(boolean trust) {
        trustForwardedFor = trust;
    }

    /**
     * 获取客户端 IP。默认只取 request.getRemoteAddr()（传输层真实来源）；
     * 仅当显式开启 trust-forwarded-for 时，才按 X-Forwarded-For、X-Real-IP 等代理头的顺序回退，
     * 此时必须保证入口反向代理会覆盖写入这些头，否则仍可被伪造。
     */
    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        if (trustForwardedFor) {
            String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP"};
            for (String header : headers) {
                String value = request.getHeader(header);
                if (value != null && !value.isBlank() && !"unknown".equalsIgnoreCase(value)) {
                    int comma = value.indexOf(',');
                    return comma > 0 ? value.substring(0, comma).trim() : value.trim();
                }
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null || remoteAddr.isBlank() ? "unknown" : remoteAddr;
    }

    public static String getUserAgent() {
        HttpServletRequest request = getRequest();
        return request == null ? null : request.getHeader("User-Agent");
    }
}
