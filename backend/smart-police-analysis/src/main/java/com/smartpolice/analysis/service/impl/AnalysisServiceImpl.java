package com.smartpolice.analysis.service.impl;

import com.smartpolice.analysis.dto.AlarmRangeSummaryDTO;
import com.smartpolice.analysis.dto.CaseRangeSummaryDTO;
import com.smartpolice.analysis.dto.TrendGranularity;
import com.smartpolice.analysis.dto.WarningEfficiencyDTO;
import com.smartpolice.analysis.mapper.AnalysisMapper;
import com.smartpolice.analysis.service.AnalysisService;
import com.smartpolice.analysis.support.AnalysisCacheKeys;
import com.smartpolice.analysis.support.AnalysisTimeUtils;
import com.smartpolice.analysis.support.DataScopeSignature;
import com.smartpolice.analysis.support.StatsCacheTemplate;
import com.smartpolice.analysis.support.TrendFiller;
import com.smartpolice.analysis.vo.NameValueVO;
import com.smartpolice.analysis.vo.ReportOverviewVO;
import com.smartpolice.analysis.vo.TrendPointVO;
import com.smartpolice.analysis.vo.WarningEfficiencyVO;
import com.smartpolice.analysis.vo.WarningLevelStatVO;
import com.smartpolice.common.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class AnalysisServiceImpl implements AnalysisService {

    /**
     * 单指标统计图的缓存时间 5 分钟：维度数据变化不频繁，分钟级延迟不影响分析结论。
     */
    private static final long ANALYSIS_TTL_SECONDS = 300L;
    private static final long ANALYSIS_TTL_JITTER_SECONDS = 60L;
    /**
     * 综合报表一次要执行多条聚合查询，计算成本更高，缓存时间适当延长到 10 分钟。
     */
    private static final long REPORT_TTL_SECONDS = 600L;
    private static final long REPORT_TTL_JITTER_SECONDS = 120L;
    private static final int DEFAULT_TREND_MONTHS = 6;
    /** 月度趋势最多回溯 36 个月，防止异常大参数拉取超长区间 */
    private static final int MAX_TREND_MONTHS = 36;
    /** 报表缺省统计天数：与驾驶舱 30 日趋势口径保持一致 */
    private static final int DEFAULT_REPORT_DAYS = 30;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final AnalysisMapper analysisMapper;
    private final StatsCacheTemplate cacheTemplate;

    @Override
    public List<NameValueVO> alarmTypeDist(String beginTime, String endTime) {
        LocalDateTime begin = AnalysisTimeUtils.parseBegin(beginTime);
        LocalDateTime end = AnalysisTimeUtils.parseEnd(endTime);
        AnalysisTimeUtils.validateRange(begin, end);
        String key = AnalysisCacheKeys.alarmType(DataScopeSignature.current(), AnalysisTimeUtils.rangeKey(begin, end));
        return loadList(key, ANALYSIS_TTL_SECONDS, ANALYSIS_TTL_JITTER_SECONDS,
                () -> new ArrayList<>(analysisMapper.selectAlarmTypeDist(begin, end)));
    }

    @Override
    public List<NameValueVO> caseStatusDist() {
        String key = AnalysisCacheKeys.caseStatus(DataScopeSignature.current());
        return loadList(key, ANALYSIS_TTL_SECONDS, ANALYSIS_TTL_JITTER_SECONDS,
                () -> new ArrayList<>(analysisMapper.selectCaseStatusDist()));
    }

    @Override
    public List<TrendPointVO> monthlyTrend(Integer months) {
        int count = months == null ? DEFAULT_TREND_MONTHS : months;
        if (count < 1 || count > MAX_TREND_MONTHS) {
            throw ServiceException.badRequest("months 取值范围为 1 ~ " + MAX_TREND_MONTHS);
        }
        String key = AnalysisCacheKeys.monthlyTrend(DataScopeSignature.current(), count);
        return loadList(key, ANALYSIS_TTL_SECONDS, ANALYSIS_TTL_JITTER_SECONDS, () -> buildMonthlyTrend(count));
    }

    @Override
    public List<NameValueVO> personTypeDist() {
        String key = AnalysisCacheKeys.personType(DataScopeSignature.current());
        return loadList(key, ANALYSIS_TTL_SECONDS, ANALYSIS_TTL_JITTER_SECONDS,
                () -> new ArrayList<>(analysisMapper.selectPersonTypeDist()));
    }

    @Override
    public List<NameValueVO> placeRiskDist() {
        String key = AnalysisCacheKeys.placeRisk(DataScopeSignature.current());
        return loadList(key, ANALYSIS_TTL_SECONDS, ANALYSIS_TTL_JITTER_SECONDS,
                () -> new ArrayList<>(analysisMapper.selectPlaceRiskDist()));
    }

    @Override
    public List<NameValueVO> deptAlarmDist(String beginTime, String endTime) {
        LocalDateTime begin = AnalysisTimeUtils.parseBegin(beginTime);
        LocalDateTime end = AnalysisTimeUtils.parseEnd(endTime);
        AnalysisTimeUtils.validateRange(begin, end);
        String key = AnalysisCacheKeys.deptAlarm(DataScopeSignature.current(), AnalysisTimeUtils.rangeKey(begin, end));
        return loadList(key, ANALYSIS_TTL_SECONDS, ANALYSIS_TTL_JITTER_SECONDS,
                () -> new ArrayList<>(analysisMapper.selectDeptAlarmDist(begin, end)));
    }

    @Override
    public ReportOverviewVO reportOverview(String beginTime, String endTime, String granularity) {
        TrendGranularity gran = parseGranularity(granularity);
        LocalDateTime end = AnalysisTimeUtils.parseEnd(endTime);
        LocalDateTime begin = AnalysisTimeUtils.parseBegin(beginTime);
        if (end == null) {
            // 缺省统计到今天结束：左闭右开区间取明日零点
            end = LocalDate.now().plusDays(1).atStartOfDay();
        }
        if (begin == null) {
            // 缺省看近 30 天（含今天）：end 往前推 30 天整
            begin = end.minusDays(DEFAULT_REPORT_DAYS);
        }
        AnalysisTimeUtils.validateRange(begin, end);

        String scope = DataScopeSignature.current();
        String key = AnalysisCacheKeys.reportOverview(scope, gran.name(), AnalysisTimeUtils.rangeKey(begin, end));
        // lambda 只能捕获 effectively final 变量，这里转存一次
        final LocalDateTime rangeBegin = begin;
        final LocalDateTime rangeEnd = end;
        return cacheTemplate.getOrLoad(key, REPORT_TTL_SECONDS, REPORT_TTL_JITTER_SECONDS, ReportOverviewVO.class,
                () -> buildReport(rangeBegin, rangeEnd, gran));
    }

    /**
     * 综合报表回源：每个子项一条聚合 SQL，Java 只负责补零与百分比换算。
     */
    private ReportOverviewVO buildReport(LocalDateTime begin, LocalDateTime end, TrendGranularity granularity) {
        ReportOverviewVO vo = new ReportOverviewVO();
        vo.setBeginTime(begin);
        vo.setEndTime(end);
        vo.setGranularity(granularity.name());

        AlarmRangeSummaryDTO alarm = analysisMapper.selectAlarmRangeSummary(begin, end);
        CaseRangeSummaryDTO cases = analysisMapper.selectCaseRangeSummary(begin, end);
        WarningEfficiencyDTO warning = analysisMapper.selectWarningEfficiency(begin, end);
        List<WarningLevelStatVO> warningByLevel = analysisMapper.selectWarningEfficiencyByLevel(begin, end);

        long alarmTotal = nvl(alarm.getAlarmTotal());
        vo.setAlarmTotal(alarmTotal);
        vo.setPendingAlarms(nvl(alarm.getPendingAlarms()));
        vo.setClosedAlarms(nvl(alarm.getClosedAlarms()));
        vo.setAlarmClosedRate(percent(alarm.getClosedAlarms(), alarm.getAlarmTotal()));

        long caseTotal = nvl(cases.getCaseTotal());
        vo.setCaseTotal(caseTotal);
        vo.setCaseClosed(nvl(cases.getCaseClosed()));
        vo.setCaseClosureRate(percent(cases.getCaseClosed(), cases.getCaseTotal()));

        long warningTotal = nvl(warning.getTotal());
        long warningResolved = nvl(warning.getResolved());
        vo.setWarningTotal(warningTotal);
        vo.setWarningResolved(warningResolved);
        vo.setWarningResolveRate(percent(warningResolved, warningTotal));

        List<TrendPointVO> trendRows = analysisMapper.selectAlarmTrend(begin, end, granularity.name());
        vo.setAlarmTrend(TrendFiller.fill(granularity, begin, end, trendRows));
        vo.setAlarmTypeDist(analysisMapper.selectAlarmTypeDist(begin, end));
        vo.setAlarmTypeDeptCross(analysisMapper.selectAlarmTypeDeptCross(begin, end));
        vo.setCaseTypeStats(analysisMapper.selectCaseTypeStats(begin, end));
        vo.setPlaceAlarmRank(analysisMapper.selectPlaceAlarmRank(begin, end));
        vo.setAlarmPeakHours(fillHours(analysisMapper.selectAlarmPeakHours(begin, end)));

        WarningEfficiencyVO efficiency = new WarningEfficiencyVO();
        efficiency.setTotal(warningTotal);
        efficiency.setResolved(warningResolved);
        efficiency.setPending(warningTotal - warningResolved);
        efficiency.setResolveRate(percent(warningResolved, warningTotal));
        efficiency.setAvgResponseMinutes(decimal(warning.getAvgResponseMinutes()));
        efficiency.setAvgResolveMinutes(decimal(warning.getAvgResolveMinutes()));
        efficiency.setByLevel(warningByLevel);
        vo.setWarningEfficiency(efficiency);
        return vo;
    }

    /**
     * 月度趋势：按月分桶，SQL 只返回有数据的月份，这里把最近 months 个自然月补齐。
     */
    private List<TrendPointVO> buildMonthlyTrend(int months) {
        YearMonth currentMonth = YearMonth.now();
        YearMonth firstMonth = currentMonth.minusMonths(months - 1L);
        LocalDateTime begin = firstMonth.atDay(1).atStartOfDay();
        LocalDateTime end = currentMonth.plusMonths(1).atDay(1).atStartOfDay();
        List<TrendPointVO> rows = analysisMapper.selectAlarmTrend(begin, end, TrendGranularity.MONTH.name());

        Map<String, Long> counts = new HashMap<>(Math.max(16, rows.size() * 2));
        for (TrendPointVO row : rows) {
            counts.put(row.getDate(), row.getCount() == null ? 0L : row.getCount());
        }
        List<TrendPointVO> result = new ArrayList<>(months);
        for (YearMonth month = firstMonth; !month.isAfter(currentMonth); month = month.plusMonths(1)) {
            // YearMonth.toString() 固定输出 yyyy-MM，与 SQL 的 %Y-%m 分桶键一致
            String key = month.toString();
            result.add(new TrendPointVO(key, counts.getOrDefault(key, 0L)));
        }
        return result;
    }

    /**
     * 高频时段固定返回 00~23 共 24 个点，无警情时段补 0，柱状图不会缺柱。
     */
    private List<NameValueVO> fillHours(List<NameValueVO> rows) {
        Map<String, Long> counts = new HashMap<>(48);
        for (NameValueVO row : rows) {
            counts.put(row.getName(), row.getValue() == null ? 0L : row.getValue());
        }
        List<NameValueVO> result = new ArrayList<>(24);
        for (int hour = 0; hour < 24; hour++) {
            String label = String.format("%02d", hour);
            result.add(new NameValueVO(label, counts.getOrDefault(label, 0L)));
        }
        return result;
    }

    private TrendGranularity parseGranularity(String granularity) {
        if (!StringUtils.hasText(granularity)) {
            return TrendGranularity.DAY;
        }
        try {
            return TrendGranularity.valueOf(granularity.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ServiceException.badRequest("granularity 仅支持 DAY / WEEK / MONTH");
        }
    }

    /**
     * 统一走缓存模板加载列表；集合必须是 ArrayList，缓存序列化后才能正确反序列化回来。
     */
    @SuppressWarnings("unchecked")
    private <T> List<T> loadList(String cacheKey, long baseTtlSeconds, long jitterSeconds,
                                 Supplier<List<T>> loader) {
        return cacheTemplate.getOrLoad(cacheKey, baseTtlSeconds, jitterSeconds, List.class, loader::get);
    }

    private static long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private static BigDecimal decimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : value;
    }

    /**
     * 百分比保留两位小数；分母为 0 时返回 0.00，避免除以零。
     */
    private static BigDecimal percent(Long part, Long total) {
        long denominator = nvl(total);
        if (denominator == 0L) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(nvl(part)).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }
}
