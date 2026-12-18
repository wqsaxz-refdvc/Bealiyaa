package com.smartpolice.system.domain.vo;

import lombok.Data;

import java.util.Set;

/**
 * 当前登录用户信息：基本信息 + 角色 + 权限标识。
 */
@Data
public class UserInfoVO {

    private UserVO user;
    private Set<String> roles;
    private Set<String> permissions;
}
