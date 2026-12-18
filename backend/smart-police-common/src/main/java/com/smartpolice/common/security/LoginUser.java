package com.smartpolice.common.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.smartpolice.common.constant.SecurityConstants;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serializable;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 登录用户上下文。登录成功后缓存在 Redis 中，鉴权时由 JWT 过滤器还原到 SecurityContext。
 */
@Data
public class LoginUser implements UserDetails, Serializable {

    private Long userId;
    private String username;
    private String password;
    private String nickName;
    private Long deptId;
    private String deptName;
    /** 账号状态：0正常 1停用 */
    private String status;
    /** 角色编码集合 */
    private Set<String> roles = new LinkedHashSet<>();
    /** 权限标识集合 */
    private Set<String> permissions = new LinkedHashSet<>();
    /** 数据范围：1全部 2本部门 3本部门及以下 4仅本人 5自定义部门（多角色时取最宽松的） */
    private String dataScope;
    /** 数据范围 3/5 对应的部门 ID 集合（含本部门） */
    private Set<Long> dataScopeDeptIds = new LinkedHashSet<>();
    /** 是否超级管理员 */
    private boolean admin;

    /** 以下五个方法来自 UserDetails 接口，属于派生属性，不参与会话序列化 */
    @Override
    @JsonIgnore
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return permissions.stream().map(SimpleGrantedAuthority::new).map(GrantedAuthority.class::cast).toList();
    }

    @Override
    @JsonIgnore
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isEnabled() {
        return "0".equals(status);
    }

    public boolean hasPermission(String perm) {
        return admin || SecurityConstants.ALL_PERMISSION.equals(permissions)
                || permissions.contains(perm);
    }
}
