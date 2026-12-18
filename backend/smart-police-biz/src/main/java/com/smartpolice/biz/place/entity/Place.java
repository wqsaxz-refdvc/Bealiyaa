package com.smartpolice.biz.place.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 场所（重点单位/区域）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_place")
public class Place extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;
    private String placeType;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String manager;
    private String phone;
    private String riskLevel;
    private Integer isKey;
    private Integer alarmCount;
    private Long deptId;
    private String status;

    /** 管辖部门名称（列表查询 JOIN 补齐，不落库） */
    @TableField(exist = false)
    private String deptName;
}
