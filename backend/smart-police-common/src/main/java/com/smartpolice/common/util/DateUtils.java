package com.smartpolice.common.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 日期工具。
 */
public final class DateUtils {

    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private DateUtils() {
    }

    public static String format(LocalDateTime time) {
        return time == null ? null : time.format(DATE_TIME);
    }

    public static String format(LocalDate date) {
        return date == null ? null : date.format(DATE);
    }

    public static String compact(LocalDate date) {
        return date == null ? null : date.format(COMPACT_DATE);
    }
}
