package com.smartpolice.common.util;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 敏感字段加解密测试。
 * <p>重点验证两件事：能原样解回来；相同明文两次加密结果不同（随机 IV），
 * 后者决定了「不能用密文做等值查询」，也是设计摘要列的原因。</p>
 */
class AesUtilsTest {

    private static final String KEY = "SmartPoliceAes16";

    @BeforeAll
    static void setUp() {
        AesUtils.configure(KEY);
    }

    @Test
    @DisplayName("加密后能解密回原文")
    void shouldDecryptBackToPlainText() {
        String plain = "110101199001011234";

        String cipher = AesUtils.encrypt(plain);

        assertThat(cipher).isNotBlank().isNotEqualTo(plain);
        assertThat(AesUtils.decrypt(cipher)).isEqualTo(plain);
    }

    @Test
    @DisplayName("相同明文两次加密结果不同（随机 IV）")
    void shouldProduceDifferentCipherForSamePlainText() {
        String plain = "13812345678";

        String first = AesUtils.encrypt(plain);
        String second = AesUtils.encrypt(plain);

        assertThat(first).isNotEqualTo(second);
        assertThat(AesUtils.decrypt(first)).isEqualTo(plain);
        assertThat(AesUtils.decrypt(second)).isEqualTo(plain);
    }

    @Test
    @DisplayName("中文与特殊字符可正常加解密")
    void shouldSupportUnicode() {
        String plain = "报警人：张三，地址：北京市朝阳区某某街道12号";

        assertThat(AesUtils.decrypt(AesUtils.encrypt(plain))).isEqualTo(plain);
    }

    @Test
    @DisplayName("null 与空串原样返回，不抛异常")
    void shouldPassThroughNullAndEmpty() {
        assertThat(AesUtils.encrypt(null)).isNull();
        assertThat(AesUtils.encrypt("")).isEmpty();
        assertThat(AesUtils.decrypt(null)).isNull();
        assertThat(AesUtils.decrypt("")).isEmpty();
    }

    @Test
    @DisplayName("脏数据解密失败返回 null，不中断整个查询")
    void shouldReturnNullForBrokenCipherText() {
        assertThat(AesUtils.decrypt("这不是密文")).isNull();
    }
}
