package com.smartpolice.biz.item.entity;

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
 * 涉案物品。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_item")
public class Item extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;
    private String itemType;
    private Integer quantity;

    /** 价值（元），对应 DECIMAL(12,2) */
    private BigDecimal value;

    private String status;

    /** 所属案件ID，可为空（未关联案件） */
    private Long caseId;

    /** 保管部门ID */
    private Long deptId;

    private String keeper;
    private LocalDateTime registerTime;

    /** 所属案件名称（列表/详情查询时关联，不落库） */
    @TableField(exist = false)
    private String caseName;

    /** 保管部门名称（列表/详情查询时关联，不落库） */
    @TableField(exist = false)
    private String deptName;
}
