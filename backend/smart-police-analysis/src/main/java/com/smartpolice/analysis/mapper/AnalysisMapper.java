package com.smartpolice.analysis.mapper;

import com.smartpolice.analysis.dto.AlarmRangeSummaryDTO;
import com.smartpolice.analysis.dto.CaseRangeSummaryDTO;
import com.smartpolice.analysis.dto.WarningEfficiencyDTO;
import com.smartpolice.analysis.vo.AlarmTypeDeptVO;
import com.smartpolice.analysis.vo.CaseTypeStatVO;
import com.smartpolice.analysis.vo.NameValueVO;
import com.smartpolice.analysis.vo.PlaceAlarmVO;
import com.smartpolice.analysis.vo.TrendPointVO;
import com.smartpolice.analysis.vo.WarningLevelStatVO;
import com.smartpolice.common.annotation.DataScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 统计分析报表 Mapper。
 *
 * <p>每个方法都标注 {@link DataScope}，统计 SQL 由拦截器按登录人数据范围追加过滤条件，
 * 与列表查询共用同一套权限规则；所有查询均为只读聚合，不写业务数据。</p>
 */
@Mapper
public interface AnalysisMapper {

    /**
     * 警情类型分布，begin/end 可为空；会被「/analysis/alarm-type」与综合报表复用。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectAlarmTypeDist(@Param("begin") LocalDateTime begin, @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    List<NameValueVO> selectCaseStatusDist();

    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    List<NameValueVO> selectPersonTypeDist();

    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    List<NameValueVO> selectPlaceRiskDist();

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectDeptAlarmDist(@Param("begin") LocalDateTime begin, @Param("end") LocalDateTime end);

    /**
     * 警情趋势。granularity 只接受 DAY / WEEK / MONTH（由服务层枚举校验后传入），
     * XML 中用 choose 选择固定的日期格式表达式，不拼接外部字符串。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<TrendPointVO> selectAlarmTrend(@Param("begin") LocalDateTime begin,
                                        @Param("end") LocalDateTime end,
                                        @Param("granularity") String granularity);

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    AlarmRangeSummaryDTO selectAlarmRangeSummary(@Param("begin") LocalDateTime begin,
                                                 @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<AlarmTypeDeptVO> selectAlarmTypeDeptCross(@Param("begin") LocalDateTime begin,
                                                   @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    CaseRangeSummaryDTO selectCaseRangeSummary(@Param("begin") LocalDateTime begin,
                                               @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    List<CaseTypeStatVO> selectCaseTypeStats(@Param("begin") LocalDateTime begin,
                                             @Param("end") LocalDateTime end);

    /**
     * 场所警情排行以警情为主表，数据权限按「警情口径」过滤，保证与警情列表可见范围一致。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<PlaceAlarmVO> selectPlaceAlarmRank(@Param("begin") LocalDateTime begin,
                                            @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectAlarmPeakHours(@Param("begin") LocalDateTime begin,
                                           @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "w", userAlias = "w", userColumn = "assignee_id", userIdColumn = true)
    WarningEfficiencyDTO selectWarningEfficiency(@Param("begin") LocalDateTime begin,
                                                 @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "w", userAlias = "w", userColumn = "assignee_id", userIdColumn = true)
    List<WarningLevelStatVO> selectWarningEfficiencyByLevel(@Param("begin") LocalDateTime begin,
                                                            @Param("end") LocalDateTime end);
}
