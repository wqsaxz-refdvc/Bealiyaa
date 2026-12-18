package com.smartpolice.system.domain.vo;

import lombok.Data;

@Data
public class TokenVO {

    private String accessToken;
    private String refreshToken;
    private String tokenType = "Bearer";
    /** 访问令牌剩余有效秒数 */
    private long expiresIn;

    public TokenVO(String accessToken, String refreshToken, long expiresIn) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresIn = expiresIn;
    }
}
