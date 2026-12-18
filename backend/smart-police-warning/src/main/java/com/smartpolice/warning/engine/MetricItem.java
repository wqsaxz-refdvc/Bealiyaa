package com.smartpolice.warning.engine;

import lombok.Data;

import java.io.Serializable;

/**
 * 指标统计结果行（WarnMetricMapper 的返回对象）。
 *
 * <p>四类指标的统一载体：objectId/name 表示被统计的对象（场所、人员、部门或地址），
 * metricValue 是该对象在时间窗内的统计值，sampleIds 是逗号分隔的样本主键（按时间倒序，最多 20 个），
 * 用于写入 payload 供人工溯源。</p>
 */
@Data
public class MetricItem implements Serializable {

    /** 对象主键：场所 ID / 人员 ID / 部门 ID / 地址聚集时为参考场所 ID（可能为空） */
    private Long objectId;

    /** 对象名称：场所名称 / 人员姓名 / 部门名称 / 报警地址 */
    private String name;

    /** 对象编号：场所编号 / 人员编号 */
    private String code;

    /** 对象类别：场所类别 / 人员类别 */
    private String category;

    /** 责任部门 ID */
    private Long deptId;

    /** 责任部门名称 */
    private String deptName;

    /** 统计值 */
    private Long metricValue;

    /** 样本主键列表（逗号分隔，可能为空） */
    private String sampleIds;
}
