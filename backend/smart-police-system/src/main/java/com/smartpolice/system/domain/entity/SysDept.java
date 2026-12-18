package com.smartpolice.system.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 部门（警务单位）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dept")
public class SysDept extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;

    /** 祖级 ID 链，如 0,1,2 */
    private String ancestors;

    private String code;
    private String name;
    private String leader;
    private String phone;
    private Integer sortOrder;
    private String status;

    /** 是否参与跨部门数据共享 */
    private Integer shareable;

    /** 子部门（构建树时填充，不落库） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private List<SysDept> children;
}
