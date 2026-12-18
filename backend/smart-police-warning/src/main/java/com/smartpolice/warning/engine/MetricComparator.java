package com.smartpolice.warning.engine;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

/**
 * 指标阈值比较工具。
 *
 * <p>所有执行器对 {@code compare_op} 与 {@code threshold} 的判断都收敛到这里，
 * 避免同一个运算符在多个执行器里各写一份 if-else；新增运算符只需在这里扩展。</p>
 */
public final class MetricComparator {

    private static final Set<String> SUPPORTED_OPS = Set.of("GT", "GTE", "LT", "LTE", "EQ");

    private MetricComparator() {
    }

    /**
     * 判断统计值是否满足「统计值 op 阈值」。指标值为整数计数，统一转成 BigDecimal 比较以避免精度问题。
     *
     * @param metricValue 统计值
     * @param compareOp   比较运算符：GT / GTE / LT / LTE / EQ
     * @param threshold   阈值
     * @return 是否命中；参数缺失返回 false，未知运算符抛 IllegalArgumentException
     */
    public static boolean matches(long metricValue, String compareOp, BigDecimal threshold) {
        return matches(BigDecimal.valueOf(metricValue), compareOp, threshold);
    }

    public static boolean matches(BigDecimal metricValue, String compareOp, BigDecimal threshold) {
        if (metricValue == null || threshold == null || compareOp == null || compareOp.isBlank()) {
            return false;
        }
        int cmp = metricValue.compareTo(threshold);
        return switch (normalize(compareOp)) {
            case "GT" -> cmp > 0;
            case "GTE" -> cmp >= 0;
            case "LT" -> cmp < 0;
            case "LTE" -> cmp <= 0;
            case "EQ" -> cmp == 0;
            default -> throw new IllegalArgumentException("不支持的比较运算符: " + compareOp);
        };
    }

    /** 校验比较运算符是否受支持（规则保存时使用） */
    public static boolean isSupportedOp(String compareOp) {
        return compareOp != null && SUPPORTED_OPS.contains(normalize(compareOp));
    }

    /** 统一转大写去空白，兼容前端传入小写运算符 */
    public static String normalize(String compareOp) {
        return compareOp == null ? "" : compareOp.trim().toUpperCase(Locale.ROOT);
    }

    /** 生成用于预警文案的条件描述，例如 「GTE 5」 显示为 「≥ 5」 */
    public static String describe(String compareOp, BigDecimal threshold) {
        String op = switch (normalize(compareOp)) {
            case "GT" -> ">";
            case "GTE" -> "≥";
            case "LT" -> "<";
            case "LTE" -> "≤";
            case "EQ" -> "=";
            default -> normalize(compareOp);
        };
        String value = threshold == null ? "-" : threshold.stripTrailingZeros().toPlainString();
        return op + " " + value;
    }
}
