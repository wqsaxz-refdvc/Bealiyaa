package com.smartpolice.warning.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 预警规则。
 *
 * <p>规则是「数据驱动」的：阈值、比较运算符、时间窗、作用范围、Cron、去重窗口都存放在表里，
 * 引擎按 rule_type 找到对应执行器后，由执行器解释 metric_key 并结合这些参数完成统计判断，
 * 新增一条阈值不同的规则不需要改代码，只有新增一种规则类型才需要新增执行器。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("warn_rule")
public class WarnRule extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则编码，业务唯一，同时参与去重键拼接 */
    private String code;

    /** 规则名称，生成预警时作为快照写入 warn_record.rule_name */
    private String name;

    /** 规则类型：PLACE_RISK / PERSON_RISK / ALARM_FREQ / ALARM_CLUSTER，决定由哪个执行器处理 */
    private String ruleType;

    /** 监控指标键，由执行器解释（如 ALARM_COUNT、SUSPECT_CASE_COUNT） */
    private String metricKey;

    /** 比较运算符：GT / GTE / LT / LTE / EQ */
    private String compareOp;

    /** 触发阈值 */
    private BigDecimal threshold;

    /** 统计时间窗（小时）：统计 [now - timeWindowHours, now) 区间内的数据 */
    private Integer timeWindowHours;

    /** 作用范围：ALL 全部 / DEPT 指定部门 / PLACE_TYPE 指定场所类别 */
    private String scopeType;

    /** 作用范围取值：DEPT 时为部门 ID，PLACE_TYPE 时为场所类别编码 */
    private String scopeValue;

    /** 预警级别：LOW / MEDIUM / HIGH / CRITICAL */
    private String level;

    /** Quartz Cron 表达式 */
    private String cron;

    /** 去重窗口（小时）：同一去重键在窗口内不重复生成预警 */
    private Integer dedupHours;

    /** 是否启用：1 启用 0 停用 */
    private Integer isEnabled;

    /** 显示顺序 */
    private Integer sortOrder;

    /** 规则说明 */
    private String description;
}
