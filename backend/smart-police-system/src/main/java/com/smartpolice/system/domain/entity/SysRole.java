package com.smartpolice.system.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class SysRole extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;

    /** 数据范围：1全部 2本部门 3本部门及以下 4仅本人 5自定义部门 */
    private String dataScope;

    private Integer sortOrder;
    private String status;

    /** 内置角色不可删除 */
    private Integer builtin;
}
