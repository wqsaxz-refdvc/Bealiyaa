package com.smartpolice.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 敏感信息脱敏类型。
 */
@Getter
@AllArgsConstructor
public enum SensitiveType {

    /** 身份证号：保留前 6 后 4 */
    ID_CARD,
    /** 手机号：保留前 3 后 4 */
    PHONE,
    /** 姓名：保留姓氏 */
    NAME,
    /** 地址：保留前 8 个字符 */
    ADDRESS;

    public static String mask(SensitiveType type, String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        return switch (type) {
            case ID_CARD -> value.length() >= 10
                    ? value.substring(0, 6) + "********" + value.substring(value.length() - 4)
                    : "********";
            case PHONE -> value.length() >= 7
                    ? value.substring(0, 3) + "****" + value.substring(value.length() - 4)
                    : "****";
            case NAME -> value.length() <= 1 ? "*" : value.charAt(0) + "*".repeat(value.length() - 1);
            case ADDRESS -> value.length() <= 8 ? "***" : value.substring(0, 8) + "***";
        };
    }
}
