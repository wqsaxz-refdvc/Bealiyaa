package com.smartpolice.warning.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

/**
 * 场所警情冗余计数重算 Mapper。
 *
 * <p>biz_place.alarm_count 是「近 30 天警情数」的冗余列，用于列表排序与预警展示。
 * 新增警情时由 biz 模块在同一事务内 +1，但存量数据会随窗口滑动过期，因此每日 00:30
 * 由定时任务整体重算一次，保证冗余计数不会永久偏大。</p>
 */
@Mapper
public interface WarnPlaceStatMapper {

    /**
     * 将每个未删除场所的 alarm_count 重算为近 30 天（按警情时间）未删除警情数。
     * 关联子查询走 biz_alarm.idx_alarm_place_time（place_id, alarm_time）。
     */
    @Update("UPDATE biz_place p SET p.alarm_count = ("
            + "SELECT COUNT(1) FROM biz_alarm a "
            + "WHERE a.place_id = p.id AND a.del_flag = 0 AND a.alarm_time >= DATE_SUB(NOW(), INTERVAL 30 DAY)"
            + ") WHERE p.del_flag = 0")
    int refreshPlaceAlarmCount();
}
