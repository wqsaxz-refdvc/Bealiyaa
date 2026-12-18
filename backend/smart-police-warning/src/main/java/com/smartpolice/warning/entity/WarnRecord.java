package com.smartpolice.warning.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 预警记录。
 *
 * <p>规则名称、规则编码在生成时做快照，规则后续被修改或删除不影响历史预警的展示。
 * {@code active_key} 是数据库生成列（仅未结案的状态非空），配合唯一索引保证
 * 「同一去重键同一时刻最多只有一条未结案预警」，这是引擎幂等性的最后一道防线。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("warn_record")
public class WarnRecord extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 预警编号，由号段发号器生成（业务类型 WARN） */
    private String code;

    private Long ruleId;

    /** 规则编码快照 */
    private String ruleCode;

    /** 规则名称快照 */
    private String ruleName;

    private String title;

    private String level;

    /** 状态：PENDING / ASSIGNED / PROCESSING / REVIEWING / RESOLVED / CLOSED */
    private String status;

    /** 去重键：规则类型 + 规则编码 + 对象 + 周期 */
    private String dedupKey;

    /**
     * 活跃预警唯一键：数据库生成列（GENERATED ALWAYS AS ... STORED），
     * 只能由数据库计算，因此禁止 MyBatis-Plus 参与插入、更新与查询。
     */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER, select = false)
    private String activeKey;

    /** 预警详情 */
    private String content;

    /** 指标明细快照（JSON 字符串，落库为 MySQL JSON 列） */
    private String payload;

    private Long relatedAlarmId;

    private Long relatedPlaceId;

    private Long relatedPersonId;

    /** 责任部门 ID */
    private Long deptId;

    /** 承办人 ID */
    private Long assigneeId;

    /** 处理人 ID */
    private Long handleUserId;

    /** 处理意见 */
    private String handleNote;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 解决时间 */
    private LocalDateTime resolveTime;

    /** 责任部门名称（关联查询填充，不落库） */
    @TableField(exist = false)
    private String deptName;

    /** 承办人姓名（关联查询填充，不落库） */
    @TableField(exist = false)
    private String assigneeName;

    /** 处理人姓名（关联查询填充，不落库） */
    @TableField(exist = false)
    private String handleUserName;
}
