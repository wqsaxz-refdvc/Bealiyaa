package com.smartpolice.analysis.support;

import com.smartpolice.analysis.dto.TrendGranularity;
import com.smartpolice.analysis.vo.TrendPointVO;
import com.smartpolice.common.util.DateUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 趋势桶补零工具。
 *
 * <p>聚合 SQL 只返回有数据的桶，直接给折线图会导致横轴跳变（例如周末无警情时折线断点）。
 * 这里在 Java 侧按统计粒度补齐空桶为 0，而不是在 SQL 里生成日历表再做 LEFT JOIN，
 * 既保持 SQL 简单可命中索引，也避免为超长区间构造巨大的日历派生表。</p>
 *
 * <p>桶数量超过 {@link #MAX_FILL_BUCKETS} 时不做补零，直接返回 SQL 结果，
 * 防止用户传入超长范围（如按日查询十年）时在内存里构造几十万个点。</p>
 */
public final class TrendFiller {

    private static final int MAX_FILL_BUCKETS = 400;

    private TrendFiller() {
    }

    public static List<TrendPointVO> fill(TrendGranularity granularity, LocalDateTime begin,
                                          LocalDateTime end, List<TrendPointVO> rows) {
        Map<String, Long> counts = new HashMap<>(Math.max(16, rows.size() * 2));
        for (TrendPointVO row : rows) {
            counts.put(row.getDate(), row.getCount() == null ? 0L : row.getCount());
        }
        List<String> buckets = buildBuckets(granularity, begin, end);
        if (buckets == null) {
            return new ArrayList<>(rows);
        }
        List<TrendPointVO> result = new ArrayList<>(buckets.size());
        for (String bucket : buckets) {
            result.add(new TrendPointVO(bucket, counts.getOrDefault(bucket, 0L)));
        }
        return result;
    }

    /**
     * 生成区间内的全部桶键；桶数超限时返回 null 表示放弃补零。
     * end 为开区间边界，实际最后一天取 end 前一纳秒所在的日期。
     */
    private static List<String> buildBuckets(TrendGranularity granularity, LocalDateTime begin, LocalDateTime end) {
        LocalDate firstDay = begin.toLocalDate();
        LocalDate lastDay = end.minusNanos(1).toLocalDate();
        if (lastDay.isBefore(firstDay)) {
            return new ArrayList<>();
        }
        return switch (granularity) {
            case DAY -> buildDayBuckets(firstDay, lastDay);
            case WEEK -> buildWeekBuckets(firstDay, lastDay);
            case MONTH -> buildMonthBuckets(firstDay, lastDay);
        };
    }

    private static List<String> buildDayBuckets(LocalDate firstDay, LocalDate lastDay) {
        List<String> keys = new ArrayList<>();
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            if (keys.size() >= MAX_FILL_BUCKETS) {
                return null;
            }
            keys.add(day.format(DateUtils.DATE));
        }
        return keys;
    }

    /**
     * 按 ISO 周（周一起算）生成桶键 yyyy-Www，与 MySQL 的 DATE_FORMAT(t, '%x-W%v') 对齐：
     * %x 是周所属的周年，跨年周（如 12-31 属于下一年第 1 周）也能落到与 SQL 相同的桶。
     */
    private static List<String> buildWeekBuckets(LocalDate firstDay, LocalDate lastDay) {
        List<String> keys = new ArrayList<>();
        LocalDate weekStart = firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        while (!weekStart.isAfter(lastDay)) {
            if (keys.size() >= MAX_FILL_BUCKETS) {
                return null;
            }
            int weekYear = weekStart.get(IsoFields.WEEK_BASED_YEAR);
            int week = weekStart.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
            keys.add(String.format("%d-W%02d", weekYear, week));
            weekStart = weekStart.plusWeeks(1);
        }
        return keys;
    }

    private static List<String> buildMonthBuckets(LocalDate firstDay, LocalDate lastDay) {
        List<String> keys = new ArrayList<>();
        YearMonth lastMonth = YearMonth.from(lastDay);
        // YearMonth.toString() 固定输出 yyyy-MM，与 SQL 的 %Y-%m 对齐
        for (YearMonth month = YearMonth.from(firstDay); !month.isAfter(lastMonth); month = month.plusMonths(1)) {
            if (keys.size() >= MAX_FILL_BUCKETS) {
                return null;
            }
            keys.add(month.toString());
        }
        return keys;
    }
}
