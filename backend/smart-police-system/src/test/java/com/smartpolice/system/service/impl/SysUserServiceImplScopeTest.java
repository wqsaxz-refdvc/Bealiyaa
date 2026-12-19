package com.smartpolice.system.service.impl;

import com.smartpolice.common.constant.SecurityConstants;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.system.domain.entity.SysMenu;
import com.smartpolice.system.domain.entity.SysRole;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.mapper.SysRoleMapper;
import com.smartpolice.system.mapper.SysUserMapper;
import com.smartpolice.system.security.TokenService;
import com.smartpolice.system.service.SysDeptService;
import com.smartpolice.system.service.SysMenuService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * 登录会话的数据范围装载测试。
 *
 * <p>列表查询的过滤条件完全由 {@code LoginUser.dataScope} 与 {@code dataScopeDeptIds} 决定，
 * 装载错一个值，SQL 层追加的条件就跟着错，而且不会有任何报错——所以这里把「多角色取最宽松」
 * 的每种组合都钉住。范围 1（全部）对普通角色同样生效是重点：情报分析员这类全局只读角色
 * 一旦被降级成「仅本人」，统计报表就成了摆设。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysUserServiceImplScopeTest {

    @Mock
    private SysUserMapper userMapper;
    @Mock
    private SysRoleMapper roleMapper;
    @Mock
    private SysDeptMapper deptMapper;
    @Mock
    private SysDeptService deptService;
    @Mock
    private SysMenuService menuService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TokenService tokenService;

    @InjectMocks
    private SysUserServiceImpl service;

    private static final Long USER_ID = 9L;
    private static final Long DEPT_ID = 9L;

    private SysRole role(String code, String dataScope) {
        SysRole role = new SysRole();
        role.setCode(code);
        role.setDataScope(dataScope);
        return role;
    }

    private SysUser user() {
        SysUser user = new SysUser();
        user.setId(USER_ID);
        user.setUsername("analyst01");
        user.setNickName("徐静");
        user.setDeptId(DEPT_ID);
        user.setStatus("0");
        return user;
    }

    private LoginUser build(SysRole... roles) {
        when(roleMapper.selectByUserId(USER_ID)).thenReturn(List.of(roles));
        when(deptMapper.selectById(anyLong())).thenReturn(null);
        when(menuService.listByUserId(USER_ID)).thenReturn(List.<SysMenu>of());
        when(deptService.descendantIds(DEPT_ID)).thenReturn(List.of(DEPT_ID, 10L, 11L));
        when(roleMapper.selectCustomDeptIdsByUserId(USER_ID)).thenReturn(List.of(21L, 22L));
        return service.buildLoginUser(user());
    }

    @Test
    @DisplayName("普通角色配「全部」范围同样生效，不会被降级成仅本人")
    void shouldGrantFullScopeToNonAdminRole() {
        LoginUser loginUser = build(role("analyst", "1"));

        assertThat(loginUser.isAdmin()).isFalse();
        assertThat(loginUser.getDataScope()).isEqualTo("1");
        // 全局范围不需要部门集合，留空即可，避免误当成「本部门」
        assertThat(loginUser.getDataScopeDeptIds()).isEmpty();
        assertThat(loginUser.getRoles()).containsExactly("analyst");
    }

    @Test
    @DisplayName("超级管理员：范围 1 + 全权限标识")
    void shouldGrantAllPermissionToSuperAdmin() {
        LoginUser loginUser = build(role(SecurityConstants.SUPER_ADMIN_ROLE, "1"));

        assertThat(loginUser.isAdmin()).isTrue();
        assertThat(loginUser.getDataScope()).isEqualTo("1");
        assertThat(loginUser.getPermissions()).contains(SecurityConstants.ALL_PERMISSION);
    }

    @Test
    @DisplayName("「仅本人」：可见部门只有本部门")
    void shouldFallbackToSelfScope() {
        LoginUser loginUser = build(role("officer", "4"));

        assertThat(loginUser.getDataScope()).isEqualTo("4");
        assertThat(loginUser.getDataScopeDeptIds()).containsExactly(DEPT_ID);
    }

    @Test
    @DisplayName("无角色按最小权限处理，落到「仅本人」")
    void shouldFallbackToSelfScopeWithoutRole() {
        LoginUser loginUser = build();

        assertThat(loginUser.getDataScope()).isEqualTo("4");
        assertThat(loginUser.getDataScopeDeptIds()).containsExactly(DEPT_ID);
    }

    @Test
    @DisplayName("「本部门及下级」：部门集合含本部门与全部后代")
    void shouldIncludeDescendantsForSubDeptScope() {
        LoginUser loginUser = build(role("pcs_director", "3"));

        assertThat(loginUser.getDataScope()).isEqualTo("3");
        assertThat(loginUser.getDataScopeDeptIds()).containsExactlyInAnyOrder(DEPT_ID, 10L, 11L);
    }

    @Test
    @DisplayName("「自定义部门」：部门集合 = 本部门 + 角色配置的部门")
    void shouldIncludeCustomDepts() {
        LoginUser loginUser = build(role("custom_role", "5"));

        assertThat(loginUser.getDataScope()).isEqualTo("5");
        assertThat(loginUser.getDataScopeDeptIds()).containsExactlyInAnyOrder(DEPT_ID, 21L, 22L);
    }

    @Test
    @DisplayName("多角色取最宽松：本部门及下级 > 自定义 > 本部门 > 仅本人")
    void shouldPickLoosestScopeAcrossRoles() {
        assertThat(build(role("officer", "4"), role("pcs_director", "3")).getDataScope()).isEqualTo("3");
        assertThat(build(role("dispatcher", "2"), role("custom_role", "5")).getDataScope()).isEqualTo("5");
        assertThat(build(role("officer", "4"), role("dispatcher", "2")).getDataScope()).isEqualTo("2");
        assertThat(build(role("officer", "4"), role("analyst", "1")).getDataScope()).isEqualTo("1");
    }

    @Test
    @DisplayName("同时拥有「全部」与其它范围时按「全部」处理")
    void shouldPreferFullScopeOverOthers() {
        LoginUser loginUser = build(role("officer", "4"), role("analyst", "1"));

        assertThat(loginUser.getDataScope()).isEqualTo("1");
        assertThat(loginUser.getDataScopeDeptIds()).isEmpty();
    }
}
