package com.smartpolice.common.util;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 敏感字段摘要测试。
 */
class HashUtilsTest {

    @BeforeAll
    static void setUp() {
        HashUtils.configure("smart-police-hmac-secret-2026");
    }

    @Test
    @DisplayName("相同明文摘要稳定，可用于等值查询")
    void shouldBeDeterministic() {
        String first = HashUtils.hash("110101199001011234");
        String second = HashUtils.hash("110101199001011234");

        assertThat(first).isEqualTo(second).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    @DisplayName("不同明文摘要不同")
    void shouldDifferForDifferentInput() {
        assertThat(HashUtils.hash("13812345678")).isNotEqualTo(HashUtils.hash("13812345679"));
    }

    @Test
    @DisplayName("首尾空格被忽略，避免同一号码因录入空格查不到")
    void shouldTrimInput() {
        assertThat(HashUtils.hash(" 13812345678 ")).isEqualTo(HashUtils.hash("13812345678"));
    }

    @Test
    @DisplayName("null 与空白返回 null，摘要列允许为空")
    void shouldReturnNullForBlank() {
        assertThat(HashUtils.hash(null)).isNull();
        assertThat(HashUtils.hash("")).isNull();
        assertThat(HashUtils.hash("   ")).isNull();
    }

    @Test
    @DisplayName("更换密钥后摘要不同，避免密钥泄漏后历史摘要被反查")
    void shouldChangeWhenKeyChanges() {
        String before = HashUtils.hash("13812345678");
        HashUtils.configure("another-hmac-secret");
        try {
            assertThat(HashUtils.hash("13812345678")).isNotEqualTo(before);
        } finally {
            HashUtils.configure("smart-police-hmac-secret-2026");
        }
    }
}
