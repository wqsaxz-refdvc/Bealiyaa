package com.smartpolice.system.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 菜单与权限。目录（M）、菜单（C）、按钮（F）共用一张表，按类型区分。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_menu")
public class SysMenu extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;
    private String name;
    private Integer sortOrder;
    private String path;
    private String component;

    /** M目录 C菜单 F按钮 */
    private String menuType;

    private String visible;
    private String icon;

    /** 权限标识，如 alarm:add */
    private String perms;

    private String status;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private List<SysMenu> children;
}
