package com.smartpolice.system.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统用户（民警/工作人员）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long deptId;
    private String username;

    /** BCrypt 哈希，任何情况下都不允许序列化出去 */
    @JsonIgnore
    private String password;

    private String nickName;
    private String policeNo;
    private String phone;
    private String email;
    private String avatar;
    private String sex;
    private String status;
    private String loginIp;
    private LocalDateTime loginTime;
    private LocalDateTime pwdUpdateTime;

    /** 所属部门名称（列表查询时关联，不落库） */
    @TableField(exist = false)
    private String deptName;

    /** 已分配的角色 ID（详情/编辑时填充，不落库） */
    @TableField(exist = false)
    private List<Long> roleIds;
}
