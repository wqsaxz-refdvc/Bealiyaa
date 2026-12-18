package com.smartpolice.analysis.mapper;

import com.smartpolice.analysis.dto.AlarmSummaryDTO;
import com.smartpolice.analysis.dto.CaseSummaryDTO;
import com.smartpolice.analysis.dto.PersonSummaryDTO;
import com.smartpolice.analysis.dto.PlaceSummaryDTO;
import com.smartpolice.analysis.dto.WarningSummaryDTO;
import com.smartpolice.analysis.vo.NameValueVO;
import com.smartpolice.analysis.vo.RecentAlarmVO;
import com.smartpolice.analysis.vo.RecentWarningVO;
import com.smartpolice.analysis.vo.TrendPointVO;
import com.smartpolice.common.annotation.DataScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 驾驶舱统计 Mapper。
 *
 * <p>本模块不依赖 biz / warning 模块的实体与 Mapper，只通过只读聚合 SQL 直接访问业务表，
 * 避免并行开发时的编译耦合；所有查询方法都标注 {@link DataScope}，
 * 由 MyBatis-Plus 数据权限拦截器按登录人范围改写 SQL，别名与 XML 中的主表别名一一对应。</p>
 *
 * <p>「仅本人」口径与各业务模块保持一致：
 * 警情 = handle_user_id（本人承办）、案件 = officer_id（本人承办）、
 * 人员/场所/物品 = create_by（本人创建）、预警 = assignee_id（本人承办）。</p>
 */
@Mapper
public interface DashboardMapper {

    /**
     * 警情总量、今日、昨日、近 7 日、待处理一次聚合完成。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    AlarmSummaryDTO selectAlarmSummary(@Param("todayStart") LocalDateTime todayStart,
                                       @Param("tomorrowStart") LocalDateTime tomorrowStart,
                                       @Param("yesterdayStart") LocalDateTime yesterdayStart,
                                       @Param("weekStart") LocalDateTime weekStart);

    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    CaseSummaryDTO selectCaseSummary();

    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    PersonSummaryDTO selectPersonSummary();

    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    PlaceSummaryDTO selectPlaceSummary();

    @DataScope(deptAlias = "i", userAlias = "i", userColumn = "create_by")
    long countItems();

    @DataScope(deptAlias = "w", userAlias = "w", userColumn = "assignee_id", userIdColumn = true)
    WarningSummaryDTO selectWarningSummary();

    /**
     * 按日警情趋势，区间左闭右开；只返回有数据的日期，补零由服务层完成。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<TrendPointVO> selectDailyTrend(@Param("begin") LocalDateTime begin, @Param("end") LocalDateTime end);

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectAlarmTypeDist();

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectAlarmStatusDist();

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectAlarmSourceDist();

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<NameValueVO> selectDeptAlarmRank();

    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    List<NameValueVO> selectPlaceRiskDist();

    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    List<NameValueVO> selectCaseStatusDist();

    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<RecentAlarmVO> selectRecentAlarms();

    @DataScope(deptAlias = "w", userAlias = "w", userColumn = "assignee_id", userIdColumn = true)
    List<RecentWarningVO> selectRecentWarnings();
}
