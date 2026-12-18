package com.smartpolice.system.security;

import com.smartpolice.common.config.SecurityProperties;
import com.smartpolice.common.constant.SecurityConstants;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 令牌的签发与解析。
 *
 * <p>访问令牌与刷新令牌用 {@code type} 声明区分，刷新令牌不能当作访问令牌使用。
 * 令牌本身只携带身份标识，权限信息以 Redis 中的会话为准，
 * 这样角色变更、强制下线可以立即生效，而不必等令牌过期。</p>
 */
@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private final SecurityProperties securityProperties;

    private SecretKey secretKey() {
        return Keys.hmacShaKeyFor(securityProperties.getJwtSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String createAccessToken(Long userId, String username) {
        return createToken(userId, username, SecurityConstants.TOKEN_TYPE_ACCESS,
                securityProperties.getAccessTokenExpire());
    }

    public String createRefreshToken(Long userId, String username) {
        return createToken(userId, username, SecurityConstants.TOKEN_TYPE_REFRESH,
                securityProperties.getRefreshTokenExpire());
    }

    private String createToken(Long userId, String username, String type, long expireSeconds) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireSeconds)))
                .signWith(secretKey())
                .compact();
    }

    /**
     * 解析并校验令牌。
     *
     * @param token 令牌
     * @return 声明信息
     * @throws io.jsonwebtoken.JwtException 签名不合法、令牌过期或格式错误
     */
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(secretKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
