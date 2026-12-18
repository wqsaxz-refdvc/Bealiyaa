package com.smartpolice.biz.cases.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 案件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_case")
public class Case extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;

    /** 案件类型（字典 CASE_TYPE） */
    private String caseType;

    private LocalDateTime filingTime;

    /** 案件状态（字典 CASE_STATUS） */
    private String status;

    /** 来源警情 ID */
    private Long alarmId;

    /** 案发场所 ID */
    private Long placeId;

    /** 办案部门 ID */
    private Long deptId;

    /** 承办民警 ID */
    private Long officerId;

    private BigDecimal amount;
    private String description;

    /** 结案时间，结案时写入 */
    private LocalDateTime closeTime;

    /** 来源警情编号（列表/详情关联查询，不落库） */
    @TableField(exist = false)
    private String alarmCode;

    /** 案发场所名称（关联查询，不落库） */
    @TableField(exist = false)
    private String placeName;

    /** 办案部门名称（关联查询，不落库） */
    @TableField(exist = false)
    private String deptName;

    /** 承办民警姓名（关联查询，不落库） */
    @TableField(exist = false)
    private String officerName;
}
