package com.smartpolice.common.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * HMAC-SHA256 摘要。
 * <p>敏感字段加密后无法做等值查询，因此在写入时额外计算一份带密钥的摘要列，
 * 查询时按摘要匹配。既支持精确查询，又避免明文落库。</p>
 */
public final class HashUtils {

    private static final String ALGORITHM = "HmacSHA256";

    private static byte[] key;

    private HashUtils() {
    }

    public static void configure(String hmacKey) {
        key = hmacKey.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 计算摘要。
     *
     * @param plain 明文，null 或空串返回 null
     * @return 64 位十六进制摘要
     */
    public static String hash(String plain) {
        if (plain == null || plain.isBlank()) {
            return null;
        }
        if (key == null) {
            throw new IllegalStateException("HashUtils 尚未初始化密钥");
        }
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(plain.trim().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("摘要计算失败", e);
        }
    }
}
