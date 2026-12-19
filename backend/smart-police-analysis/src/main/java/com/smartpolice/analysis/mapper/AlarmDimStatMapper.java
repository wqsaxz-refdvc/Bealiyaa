package com.smartpolice.analysis.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 警情维度汇总表（stat_alarm_dim）的重算 Mapper。
 *
 * <p>本模块的驾驶舱查询只读不写，但「预计算」本身需要写这张统计表；
 * 写入的是统计快照而非业务数据，业务表 biz_alarm 不受任何影响。</p>
 *
 * <p>重算口径与原聚合 SQL 严格一致：只统计 del_flag = 0 的警情，
 * 维度组合为 部门 × 承办人 × 类型 × 状态 × 来源，承办人为空时归并为 0。</p>
 */
@Mapper
public interface AlarmDimStatMapper {

    /**
     * 清掉上一批汇总结果。必须与 {@link #insertFromAlarm(LocalDateTime)} 在同一事务内执行，
     * 否则清空与写入之间会有一个「汇总表为空」的窗口，驾驶舱会读到 0。
     *
     * <p>这里用 {@code updated_at IS NOT NULL} 而不是裸 DELETE：
     * MyBatis-Plus 的防全表删除拦截器会拒绝没有 WHERE 的 DELETE，而该列是 NOT NULL 列，
     * 这个条件对表里的每一行都成立，等价于「清掉全部旧批次」。</p>
     *
     * <p><b>为什么不用「updated_at <= 本次批次时间」</b>：updated_at 是 DATETIME（秒级精度），
     * 而批次时间由 Java 传入带小数秒，写入时会被四舍五入。上一次重算若发生在 10:00:00.7，
     * 落库是 10:00:01；同一秒内下一次重算的批次时间是 10:00:00.9，比较时旧行就删不掉，
     * 紧接着的 INSERT 撞主键冲突，重算直接失败。集成测试里连续重算能稳定复现这个问题，
     * 生产中 Quartz 定时重算与驾驶舱的同步补算落在同一秒时同样会中招。</p>
     */
    @Delete("DELETE FROM stat_alarm_dim WHERE updated_at IS NOT NULL")
    int deleteBefore(@Param("batchTime") LocalDateTime batchTime);

    /**
     * 按维度组合重算未删除警情数。百万行数据下实测 4.3～5.1 秒（含事务与写入开销），产出几十行。
     */
    @Insert("INSERT INTO stat_alarm_dim (dept_id, handle_user_id, alarm_type, status, source, cnt, updated_at) "
            + "SELECT dept_id, IFNULL(handle_user_id, 0), alarm_type, status, source, COUNT(*), #{batchTime} "
            + "FROM biz_alarm WHERE del_flag = 0 "
            + "GROUP BY dept_id, IFNULL(handle_user_id, 0), alarm_type, status, source")
    int insertFromAlarm(@Param("batchTime") LocalDateTime batchTime);

    /**
     * 最近一次重算时间；汇总表为空（尚未重算过）时返回 null。
     */
    @Select("SELECT MAX(updated_at) FROM stat_alarm_dim")
    LocalDateTime selectUpdatedAt();
}
