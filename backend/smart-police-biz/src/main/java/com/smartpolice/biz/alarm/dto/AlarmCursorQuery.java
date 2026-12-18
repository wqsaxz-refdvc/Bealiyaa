package com.smartpolice.biz.alarm.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 警情游标分页查询条件。
 * <p>按 alarm_time DESC, id DESC 排序，下一页以本页最后一条的 (alarmTime, id) 作为游标。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AlarmCursorQuery extends AlarmQuery {

    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 100, message = "游标分页每页条数最大为 100")
    private int size = 20;

    /** 上一页最后一条的报警时间 */
    private String lastTime;

    /** 上一页最后一条的 ID */
    private Long lastId;
}
