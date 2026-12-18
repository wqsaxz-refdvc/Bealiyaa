package com.smartpolice.common.util;

import com.smartpolice.common.enums.SensitiveType;

import java.util.regex.Pattern;

/**
 * 脱敏工具。
 */
public final class MaskUtils {

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(1[3-9]\\d)(\\d{4})(\\d{4})(?!\\d)");
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)(\\d{6})\\d{8}(\\d{3}[\\dXx])(?!\\d)");

    private MaskUtils() {
    }

    public static String mask(SensitiveType type, String value) {
        return SensitiveType.mask(type, value);
    }

    /**
     * 对任意文本中的手机号、身份证号做掩码处理，用于操作日志参数等场景。
     *
     * @param text 原始文本
     * @return 脱敏后的文本
     */
    public static String maskSensitiveText(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String result = PHONE.matcher(text).replaceAll("$1****$3");
        return ID_CARD.matcher(result).replaceAll("$1********$2");
    }
}
