package com.smartpolice.common.util;

import com.smartpolice.common.enums.SensitiveType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 脱敏规则测试。
 */
class MaskUtilsTest {

    @Test
    @DisplayName("身份证保留前 6 后 4")
    void shouldMaskIdCard() {
        assertThat(SensitiveType.mask(SensitiveType.ID_CARD, "110101199001011234"))
                .isEqualTo("110101********1234");
    }

    @Test
    @DisplayName("手机号保留前 3 后 4")
    void shouldMaskPhone() {
        assertThat(SensitiveType.mask(SensitiveType.PHONE, "13812345678"))
                .isEqualTo("138****5678");
    }

    @Test
    @DisplayName("姓名只保留姓氏")
    void shouldMaskName() {
        assertThat(SensitiveType.mask(SensitiveType.NAME, "张三")).isEqualTo("张*");
        assertThat(SensitiveType.mask(SensitiveType.NAME, "欧阳修")).isEqualTo("欧**");
        assertThat(SensitiveType.mask(SensitiveType.NAME, "王")).isEqualTo("*");
    }

    @Test
    @DisplayName("地址保留前 8 个字符")
    void shouldMaskAddress() {
        assertThat(SensitiveType.mask(SensitiveType.ADDRESS, "北京市朝阳区某某街道12号"))
                .isEqualTo("北京市朝阳区某某***");
    }

    @Test
    @DisplayName("长度不足时整体掩码，不泄漏短号码")
    void shouldMaskShortValueCompletely() {
        assertThat(SensitiveType.mask(SensitiveType.ID_CARD, "12345")).isEqualTo("********");
        assertThat(SensitiveType.mask(SensitiveType.PHONE, "12345")).isEqualTo("****");
    }

    @Test
    @DisplayName("null 与空白原样返回")
    void shouldPassThroughNullAndBlank() {
        assertThat(SensitiveType.mask(SensitiveType.PHONE, null)).isNull();
        assertThat(SensitiveType.mask(SensitiveType.PHONE, "  ")).isEqualTo("  ");
    }

    @Test
    @DisplayName("自由文本中的手机号、身份证被掩码")
    void shouldMaskSensitiveTextInLogParams() {
        String text = "报警人电话13812345678，身份证110101199001011234";

        String masked = MaskUtils.maskSensitiveText(text);

        assertThat(masked).isEqualTo("报警人电话138****5678，身份证110101********1234");
    }

    @ParameterizedTest(name = "普通文本不应被误伤：{0}")
    @CsvSource({
            "订单号20261219000123",
            "金额1381234567890元",
            "无敏感信息"
    })
    @DisplayName("长数字串中的片段不会被误判为手机号")
    void shouldNotMaskNonSensitiveDigits(String text) {
        assertThat(MaskUtils.maskSensitiveText(text)).isEqualTo(text);
    }
}
