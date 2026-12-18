package com.smartpolice.analysis.support;

import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.util.DateUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 统计接口时间参数解析工具。
 *
 * <p>与业务查询（AlarmQuery / CaseQuery）保持一致，同时兼容
 * {@code yyyy-MM-dd HH:mm:ss}、ISO-8601、{@code yyyy-MM-dd} 三种前端常见传参格式。
 * 统计区间统一为左闭右开 {@code [beginTime, endTime)}，
 * 按天/周/月分桶时边界时刻的记录只会落到一个桶里，不会重复计数。</p>
 *
 * <p>结束时间只传日期（如 2026-12-19）时按次日零点处理，
 * 这样用户选择「结束日期」当天也能被统计进来，符合自然语言里的区间直觉。</p>
 */
public final class AnalysisTimeUtils {

    private static final DateTimeFormatter RANGE_KEY = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private AnalysisTimeUtils() {
    }

    public static LocalDateTime parseBegin(String text) {
        return parse(text, "beginTime", false);
    }

    public static LocalDateTime parseEnd(String text) {
        return parse(text, "endTime", true);
    }

    public static void validateRange(LocalDateTime begin, LocalDateTime end) {
        if (begin != null && end != null && !begin.isBefore(end)) {
            throw ServiceException.badRequest("beginTime 必须早于 endTime");
        }
    }

    /** 把区间规范化为缓存 key 片段，null 表示该端不设边界 */
    public static String rangeKey(LocalDateTime begin, LocalDateTime end) {
        return (begin == null ? "all" : begin.format(RANGE_KEY))
                + "_"
                + (end == null ? "all" : end.format(RANGE_KEY));
    }

    private static LocalDateTime parse(String text, String fieldName, boolean endBoundary) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String value = text.trim();
        try {
            return LocalDateTime.parse(value, DateUtils.DATE_TIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试 ISO-8601 格式
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException ignored) {
            // 继续尝试纯日期格式
        }
        try {
            LocalDate date = LocalDate.parse(value, DateUtils.DATE);
            return endBoundary ? date.plusDays(1).atStartOfDay() : date.atStartOfDay();
        } catch (DateTimeParseException e) {
            throw ServiceException.badRequest(fieldName + " 时间格式不正确，应为 yyyy-MM-dd HH:mm:ss 或 yyyy-MM-dd");
        }
    }
}
