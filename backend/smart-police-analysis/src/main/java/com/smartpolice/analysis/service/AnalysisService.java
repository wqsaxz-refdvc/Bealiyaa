package com.smartpolice.analysis.service;

import com.smartpolice.analysis.vo.NameValueVO;
import com.smartpolice.analysis.vo.ReportOverviewVO;
import com.smartpolice.analysis.vo.TrendPointVO;

import java.util.List;

/**
 * 统计分析服务。所有方法的结果都受当前登录人数据范围约束。
 */
public interface AnalysisService {

    /**
     * 警情类型分布，beginTime/endTime 可选。
     */
    List<NameValueVO> alarmTypeDist(String beginTime, String endTime);

    List<NameValueVO> caseStatusDist();

    /**
     * 月度警情趋势，months 默认 6，返回的月份连续且缺失月份补 0。
     */
    List<TrendPointVO> monthlyTrend(Integer months);

    List<NameValueVO> personTypeDist();

    List<NameValueVO> placeRiskDist();

    /**
     * 各部门警情数，beginTime/endTime 可选。
     */
    List<NameValueVO> deptAlarmDist(String beginTime, String endTime);

    /**
     * 综合报表：时间范围内的关键指标与拆解数据。
     *
     * @param beginTime   开始时间，缺省为结束时间前 30 天
     * @param endTime     结束时间，缺省为明日零点（即统计到今天结束）
     * @param granularity 趋势粒度 DAY / WEEK / MONTH，缺省 DAY
     */
    ReportOverviewVO reportOverview(String beginTime, String endTime, String granularity);
}
