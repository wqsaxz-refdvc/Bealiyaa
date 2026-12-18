package com.smartpolice.common.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.smartpolice.common.util.AesUtils;
import com.smartpolice.common.util.HashUtils;
import com.smartpolice.common.util.ServletUtils;

/**
 * 安全相关的密钥配置。
 * <p>密钥从配置文件或环境变量读取，启动时一次性注入到加解密工具中。
 * 密钥不落库、不进日志、不提交仓库（本地配置写在 application-local.yml）。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "smartpolice.security")
public class SecurityProperties {

    /** AES 密钥，长度必须为 16 字节（128 位） */
    private String aesKey;

    /** HMAC 摘要密钥，用于敏感字段的精确查询 */
    private String hmacKey;

    /** JWT 签名密钥，HS256 要求至少 32 字节 */
    private String jwtSecret;

    /** 访问令牌有效期（秒） */
    private long accessTokenExpire = 1800;

    /** 刷新令牌有效期（秒） */
    private long refreshTokenExpire = 604800;

    /** 允许的连续登录失败次数，超过后锁定账号 */
    private int maxLoginFail = 5;

    /** 登录失败计数与锁定的时长（秒） */
    private int loginLockSeconds = 600;

    /**
     * 是否采信 X-Forwarded-For 等代理头获取客户端 IP。
     * 默认 false：这些请求头可被客户端任意伪造，直接采信会让按 IP 的限流与审计日志失效；
     * 只有部署在受控反向代理（代理会覆盖写入该头）之后才应开启。
     */
    private boolean trustForwardedFor = false;

    @PostConstruct
    public void init() {
        if (!StringUtils.hasText(aesKey) || aesKey.length() != 16) {
            throw new IllegalStateException("smartpolice.security.aes-key 必须配置且长度为 16 个字符");
        }
        if (!StringUtils.hasText(hmacKey)) {
            throw new IllegalStateException("smartpolice.security.hmac-key 必须配置");
        }
        if (!StringUtils.hasText(jwtSecret) || jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("smartpolice.security.jwt-secret 必须配置且不少于 32 字节");
        }
        AesUtils.configure(aesKey);
        HashUtils.configure(hmacKey);
        ServletUtils.configureTrustForwardedFor(trustForwardedFor);
    }
}
