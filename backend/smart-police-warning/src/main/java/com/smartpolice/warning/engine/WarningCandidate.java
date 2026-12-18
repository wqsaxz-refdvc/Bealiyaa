package com.smartpolice.warning.engine;

import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 候选预警：执行器的输出、引擎的输入。
 *
 * <p>执行器只描述「命中了什么」，不关心去重与落库；引擎在写入前用它拼接去重键、生成编号、构造 warn_record。</p>
 */
@Data
public class WarningCandidate implements Serializable {

    /** 去重键：同一对象 + 同一规则 + 同一周期 */
    private String dedupKey;

    /** 预警标题 */
    private String title;

    /** 预警详情 */
    private String content;

    /** 指标明细快照：触发值、阈值、比较运算符、时间窗、样本 ID 列表等 */
    private Map<String, Object> payload;

    private Long relatedAlarmId;

    private Long relatedPlaceId;

    private Long relatedPersonId;

    /** 责任部门 ID，决定预警的数据归属与推送目标 */
    private Long deptId;
}
