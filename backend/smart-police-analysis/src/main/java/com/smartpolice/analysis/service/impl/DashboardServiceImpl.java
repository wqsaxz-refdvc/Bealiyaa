package com.smartpolice.analysis.service.impl;

import com.smartpolice.analysis.dto.AlarmSummaryDTO;
import com.smartpolice.analysis.dto.CaseSummaryDTO;
import com.smartpolice.analysis.dto.PersonSummaryDTO;
import com.smartpolice.analysis.dto.PlaceSummaryDTO;
import com.smartpolice.analysis.dto.WarningSummaryDTO;
import com.smartpolice.analysis.mapper.DashboardMapper;
import com.smartpolice.analysis.service.AlarmDimStatRefresher;
import com.smartpolice.analysis.service.DashboardService;
import com.smartpolice.analysis.support.AnalysisCacheKeys;
import com.smartpolice.analysis.support.DataScopeSignature;
import com.smartpolice.analysis.support.StatsCacheTemplate;
import com.smartpolice.analysis.vo.DashboardVO;
import com.smartpolice.analysis.vo.NameValueVO;
import com.smartpolice.analysis.vo.RecentAlarmVO;
import com.smartpolice.analysis.vo.RecentWarningVO;
import com.smartpolice.analysis.vo.TrendPointVO;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.util.DateUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    /**
     * 驾驶舱基础过期时间 3 分钟：首页可容忍分钟级延迟，换来聚合查询频率大幅下降。
     */
    private static final long CACHE_TTL_SECONDS = 180L;
    /**
     * TTL 随机抖动上限（秒）：不同数据范围的缓存不会在同一秒集中失效，避免缓存雪崩。
     */
    private static final long CACHE_TTL_JITTER_SECONDS = 60L;
    private static final int TREND_DAYS = 30;
    private static final int WEEK_DAYS = 7;

    private final DashboardMapper dashboardMapper;
    private final StatsCacheTemplate cacheTemplate;
    private final AlarmDimStatRefresher dimStatRefresher;

    @Override
    public DashboardVO overview() {
        // 缓存 key 必须带数据范围签名：不同部门/个人看到的总览数字不同，共用 key 会造成越权展示
        String scope = DataScopeSignature.current();
        return cacheTemplate.getOrLoad(AnalysisCacheKeys.dashboardOverview(scope),
                CACHE_TTL_SECONDS, CACHE_TTL_JITTER_SECONDS, DashboardVO.class, this::buildOverview);
    }

    /**
     * 回源组装驾驶舱。每个指标都由一条聚合 SQL 完成，不在 Java 里循环查库；
     * 时间边界在进入缓存模板的加载器后才计算，保证重建时使用的是当前日期。
     */
    private DashboardVO buildOverview() {
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime yesterdayStart = today.minusDays(1).atStartOfDay();
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        LocalDateTime weekStart = today.minusDays(WEEK_DAYS - 1L).atStartOfDay();
        LocalDateTime trendStart = today.minusDays(TREND_DAYS - 1L).atStartOfDay();

        // 汇总表为空说明定时重算还没跑过（应用刚启动，或重算任务异常），先同步补算一次；
        // 否则会把 0 当成真实统计结果写进 3 分钟的 Redis 缓存
        if (dimStatRefresher.isEmpty()) {
            log.warn("警情维度汇总表为空，先同步重算一次再组装驾驶舱");
            dimStatRefresher.refresh();
        }
        Long totalAlarms = dashboardMapper.selectAlarmTotal();
        Long pendingAlarms = dashboardMapper.selectAlarmPending();
        AlarmSummaryDTO alarm = dashboardMapper.selectAlarmRangeSummary(todayStart, yesterdayStart, tomorrowStart, weekStart);
        CaseSummaryDTO cases = dashboardMapper.selectCaseSummary();
        PersonSummaryDTO persons = dashboardMapper.selectPersonSummary();
        PlaceSummaryDTO places = dashboardMapper.selectPlaceSummary();
        long totalItems = dashboardMapper.countItems();
        WarningSummaryDTO warnings = dashboardMapper.selectWarningSummary();

        List<TrendPointVO> trend30d = fillDailyTrend(today, dashboardMapper.selectDailyTrend(trendStart, tomorrowStart));
        // 7 日趋势直接截取 30 日结果的最后 7 天，少查一次库，也保证两个趋势口径完全一致
        List<TrendPointVO> trend7d = new ArrayList<>(trend30d.subList(trend30d.size() - WEEK_DAYS, trend30d.size()));

        List<NameValueVO> alarmTypeDist = dashboardMapper.selectAlarmTypeDist();
        List<NameValueVO> alarmStatusDist = dashboardMapper.selectAlarmStatusDist();
        List<NameValueVO> alarmSourceDist = dashboardMapper.selectAlarmSourceDist();
        List<NameValueVO> caseStatusDist = dashboardMapper.selectCaseStatusDist();
        List<NameValueVO> deptAlarmRank = dashboardMapper.selectDeptAlarmRank();
        List<NameValueVO> riskLevelDist = dashboardMapper.selectPlaceRiskDist();
        List<RecentAlarmVO> recentAlarms = dashboardMapper.selectRecentAlarms();
        List<RecentWarningVO> recentWarnings = dashboardMapper.selectRecentWarnings();

        DashboardVO vo = new DashboardVO();
        // ---- 9.8 节契约字段 ----
        vo.setTotalAlarms(totalAlarms);
        vo.setTodayAlarms(alarm.getTodayAlarms());
        vo.setPendingAlarms(pendingAlarms);
        vo.setTotalCases(cases.getTotalCases());
        vo.setOngoingCases(cases.getOngoingCases());
        vo.setTotalPersons(persons.getTotalPersons());
        vo.setKeyPersons(persons.getKeyPersons());
        vo.setTotalPlaces(places.getTotalPlaces());
        vo.setHighRiskPlaces(places.getHighRiskPlaces());
        vo.setTotalItems(totalItems);
        vo.setPendingWarnings(warnings.getPendingWarnings());
        vo.setRecentAlarms(recentAlarms);
        vo.setRecentWarnings(recentWarnings);
        vo.setTrend7d(trend7d);
        vo.setAlarmTypeDist(alarmTypeDist);
        vo.setCaseStatusDist(caseStatusDist);
        // ---- 扩展字段 ----
        vo.setYesterdayAlarms(alarm.getYesterdayAlarms());
        vo.setWeekAlarms(alarm.getWeekAlarms());
        vo.setAlarmGrowthRate(growthRate(alarm.getTodayAlarms(), alarm.getYesterdayAlarms()));
        vo.setTrend30d(trend30d);
        vo.setAlarmStatusDist(alarmStatusDist);
        vo.setAlarmSourceDist(alarmSourceDist);
        vo.setDeptAlarmRank(deptAlarmRank);
        vo.setRiskLevelDist(riskLevelDist);
        vo.setStatUpdatedAt(dashboardMapper.selectStatUpdatedAt());
        return vo;
    }

    /**
     * 把「有数据的日期」按最近 30 天补齐，缺失日期计 0，保证折线图横轴连续。
     */
    private List<TrendPointVO> fillDailyTrend(LocalDate today, List<TrendPointVO> rows) {
        Map<String, Long> counts = new HashMap<>(Math.max(16, rows.size() * 2));
        for (TrendPointVO row : rows) {
            counts.put(row.getDate(), row.getCount() == null ? 0L : row.getCount());
        }
        List<TrendPointVO> result = new ArrayList<>(TREND_DAYS);
        for (int i = TREND_DAYS - 1; i >= 0; i--) {
            String date = today.minusDays(i).format(DateUtils.DATE);
            result.add(new TrendPointVO(date, counts.getOrDefault(date, 0L)));
        }
        return result;
    }

    /**
     * 今日较昨日环比增长率（%）。
     * 昨日为 0 时除法没有意义：今日也为 0 记 0.00；今日大于 0 记 100.00（表示从无到有），
     * 避免返回 Infinity/NaN 让前端图表渲染异常。
     */
    private BigDecimal growthRate(Long today, Long yesterday) {
        long t = today == null ? 0L : today;
        long y = yesterday == null ? 0L : yesterday;
        if (y == 0L) {
            return BigDecimal.valueOf(t == 0L ? 0L : 100L).setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(t - y)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(y), 2, RoundingMode.HALF_UP);
    }

    @Override
    public long refreshCache() {
        try {
            return cacheTemplate.clearByPatterns(AnalysisCacheKeys.ALL_CACHE_PATTERNS);
        } catch (DataAccessException e) {
            log.error("刷新统计缓存失败", e);
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "统计缓存刷新失败，请稍后重试");
        }
    }
}
