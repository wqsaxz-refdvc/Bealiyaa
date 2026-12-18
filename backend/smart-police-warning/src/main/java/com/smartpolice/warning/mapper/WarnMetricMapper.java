package com.smartpolice.warning.mapper;

import com.smartpolice.warning.engine.MetricItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 预警指标统计 Mapper（只读）。
 *
 * <p>预警模块不依赖 biz 模块的实体与 Service，指标统计直接以 SQL 读取 {@code biz_*} 表，
 * 避免与业务模块产生编译期耦合；所有查询都带时间范围条件，命中
 * {@code idx_alarm_place_time}、{@code idx_alarm_time}、{@code idx_person_type_risk} 等索引。
 * 统计区间统一为 {@code [beginTime, endTime)}，左闭右开避免边界重复计数。</p>
 */
@Mapper
public interface WarnMetricMapper {

    /**
     * 按场所统计时间窗内警情数（规则类型 PLACE_RISK，指标 ALARM_COUNT）。
     *
     * @param deptId    非空时只统计该管辖部门的场所（scope_type = DEPT）
     * @param placeType 非空时只统计该场所类别（scope_type = PLACE_TYPE）
     * @param sampleSize 每个对象最多保留的样本警情 ID 数
     */
    List<MetricItem> countPlaceAlarms(@Param("beginTime") LocalDateTime beginTime,
                                      @Param("endTime") LocalDateTime endTime,
                                      @Param("deptId") Long deptId,
                                      @Param("placeType") String placeType,
                                      @Param("sampleSize") int sampleSize);

    /**
     * 按重点人员统计时间窗内作为嫌疑人关联的案件数（规则类型 PERSON_RISK，指标 SUSPECT_CASE_COUNT）。
     *
     * @param deptId 非空时只统计该管辖部门的人员（scope_type = DEPT）
     */
    List<MetricItem> countPersonSuspectCases(@Param("beginTime") LocalDateTime beginTime,
                                             @Param("endTime") LocalDateTime endTime,
                                             @Param("deptId") Long deptId,
                                             @Param("sampleSize") int sampleSize);

    /**
     * 按接警部门统计时间窗内警情数（规则类型 ALARM_FREQ，指标 TOTAL_ALARM_COUNT / URGENT_ALARM_COUNT）。
     *
     * @param deptId     非空时只统计该部门（scope_type = DEPT）
     * @param urgentOnly true 时只统计紧急程度为 URGENT 的警情（指标 URGENT_ALARM_COUNT）
     */
    List<MetricItem> countDeptAlarms(@Param("beginTime") LocalDateTime beginTime,
                                     @Param("endTime") LocalDateTime endTime,
                                     @Param("deptId") Long deptId,
                                     @Param("urgentOnly") boolean urgentOnly,
                                     @Param("sampleSize") int sampleSize);

    /**
     * 按「报警地址 + 接警部门」统计时间窗内警情数（规则类型 ALARM_CLUSTER，指标 SAME_ADDRESS_ALARM_COUNT）。
     *
     * @param deptId 非空时只统计该部门接警的警情（scope_type = DEPT）
     */
    List<MetricItem> countAddressAlarms(@Param("beginTime") LocalDateTime beginTime,
                                        @Param("endTime") LocalDateTime endTime,
                                        @Param("deptId") Long deptId,
                                        @Param("sampleSize") int sampleSize);
}
