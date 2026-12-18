package com.smartpolice.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.constant.SecurityConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.system.domain.dto.PasswordUpdateRequest;
import com.smartpolice.system.domain.dto.UserCreateRequest;
import com.smartpolice.system.domain.dto.UserQuery;
import com.smartpolice.system.domain.dto.UserUpdateRequest;
import com.smartpolice.system.domain.entity.SysDept;
import com.smartpolice.system.domain.entity.SysMenu;
import com.smartpolice.system.domain.entity.SysRole;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.domain.vo.OptionVO;
import com.smartpolice.system.domain.vo.UserVO;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.mapper.SysRoleMapper;
import com.smartpolice.system.mapper.SysUserMapper;
import com.smartpolice.system.security.TokenService;
import com.smartpolice.system.service.SysDeptService;
import com.smartpolice.system.service.SysMenuService;
import com.smartpolice.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    /** 数据范围优先级：1 全部 > 3 本部门及以下 > 5 自定义 > 2 本部门 > 4 仅本人 */
    private static final List<String> SCOPE_PRIORITY = List.of("1", "3", "5", "2", "4");

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysDeptMapper deptMapper;
    private final SysDeptService deptService;
    private final SysMenuService menuService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    @Override
    public PageResult<UserVO> page(UserQuery query) {
        Page<SysUser> page = userMapper.selectUserPage(query.toPage(), query);
        List<UserVO> records = page.getRecords().stream().map(UserVO::from).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public UserVO get(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw ServiceException.notFound("用户不存在");
        }
        // 按 ID 访问详情没有 SQL 可改写数据权限，业务层必须复核部门是否在登录人的数据范围内
        SecurityUtils.assertDeptVisible(user.getDeptId());
        SysDept dept = deptMapper.selectById(user.getDeptId());
        user.setDeptName(dept == null ? null : dept.getName());
        user.setRoleIds(roleMapper.selectRoleIdsByUserId(id));
        return UserVO.from(user);
    }

    @Override
    public SysUser getRawByUsername(String username) {
        return userMapper.selectByUsername(username);
    }

    @Override
    public SysUser getRawById(Long id) {
        return userMapper.selectById(id);
    }

    @Override
    public List<OptionVO> options() {
        return userMapper.selectOptions().stream()
                .map(user -> new OptionVO(user.getNickName(), user.getId()))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(UserCreateRequest request) {
        if (userMapper.selectByUsername(request.getUsername()) != null) {
            throw ServiceException.conflict("登录账号已存在: " + request.getUsername());
        }
        requireDept(request.getDeptId());
        requireRoles(request.getRoleIds());

        SysUser user = new SysUser();
        BeanUtils.copyProperties(request, user);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPwdUpdateTime(LocalDateTime.now());
        if (user.getSex() == null) {
            user.setSex("0");
        }
        if (user.getStatus() == null) {
            user.setStatus(CommonConstants.STATUS_NORMAL);
        }
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 预检查与插入之间存在并发窗口，唯一索引兜底时转换为明确的业务冲突提示
            throw ServiceException.conflict("登录账号已存在: " + request.getUsername());
        }
        userMapper.insertUserRoles(user.getId(), request.getRoleIds().stream().distinct().toList());
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, UserUpdateRequest request) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("用户不存在");
        }
        requireDept(request.getDeptId());
        requireRoles(request.getRoleIds());

        List<Long> newRoleIds = request.getRoleIds().stream().distinct().toList();
        List<Long> oldRoleIds = roleMapper.selectRoleIdsByUserId(id);
        // 只有部门、状态或角色真正变化时才踢下线，避免改昵称/手机号也强制用户重新登录
        boolean deptChanged = !Objects.equals(existing.getDeptId(), request.getDeptId());
        boolean statusChanged = request.getStatus() != null
                && !Objects.equals(existing.getStatus(), request.getStatus());
        boolean rolesChanged = !new LinkedHashSet<>(oldRoleIds).equals(new LinkedHashSet<>(newRoleIds));

        SysUser user = new SysUser();
        BeanUtils.copyProperties(request, user);
        user.setId(id);
        user.setUsername(null);
        user.setPassword(null);
        userMapper.updateById(user);
        userMapper.deleteUserRoles(id);
        userMapper.insertUserRoles(id, newRoleIds);

        if (deptChanged || statusChanged || rolesChanged) {
            // 旧会话里缓存的是旧角色、旧权限与旧部门范围，必须立即失效
            tokenService.revokeAllSessions(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            return;
        }
        // 按角色判定而不是按账号名：超级管理员账号可能被改名，id=1 只是历史兜底
        boolean superAdmin = roleMapper.selectByUserId(id).stream()
                .anyMatch(role -> SecurityConstants.SUPER_ADMIN_ROLE.equals(role.getCode()));
        if (superAdmin || Long.valueOf(1L).equals(id)) {
            throw ServiceException.badRequest("超级管理员不允许删除");
        }
        userMapper.deleteUserRoles(id);
        userMapper.deleteById(id);
        // 删除用户后旧令牌也必须失效，否则在令牌过期前仍可凭旧会话访问接口
        tokenService.revokeAllSessions(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String password) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("用户不存在");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setPassword(passwordEncoder.encode(password));
        user.setPwdUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
        // 重置密码（含用户自助改密）后撤销该用户的全部会话，要求使用新密码重新登录
        tokenService.revokeAllSessions(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, PasswordUpdateRequest request) {
        SysUser existing = userMapper.selectById(userId);
        if (existing == null) {
            throw ServiceException.notFound("用户不存在");
        }
        if (!passwordEncoder.matches(request.getOldPassword(), existing.getPassword())) {
            throw new ServiceException(ResultCode.OLD_PASSWORD_ERROR);
        }
        resetPassword(userId, request.getNewPassword());
    }

    @Override
    public void updateLoginInfo(Long userId, String ip) {
        SysUser user = new SysUser();
        user.setId(userId);
        user.setLoginIp(ip);
        user.setLoginTime(LocalDateTime.now());
        userMapper.updateById(user);
    }

    @Override
    public LoginUser buildLoginUser(SysUser user) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setNickName(user.getNickName());
        loginUser.setDeptId(user.getDeptId());
        loginUser.setStatus(user.getStatus());
        SysDept dept = deptMapper.selectById(user.getDeptId());
        loginUser.setDeptName(dept == null ? null : dept.getName());

        List<SysRole> roles = roleMapper.selectByUserId(user.getId());
        Set<String> roleCodes = new LinkedHashSet<>();
        boolean admin = false;
        boolean fullScope = false;
        boolean deptAndChild = false;
        boolean custom = false;
        boolean deptOnly = false;
        for (SysRole role : roles) {
            roleCodes.add(role.getCode());
            admin |= SecurityConstants.SUPER_ADMIN_ROLE.equals(role.getCode());
            switch (role.getDataScope()) {
                case "1" -> fullScope = true;
                case "3" -> deptAndChild = true;
                case "5" -> custom = true;
                case "2" -> deptOnly = true;
                default -> {
                }
            }
        }
        loginUser.setRoles(roleCodes);
        loginUser.setAdmin(admin);

        Set<String> permissions = new LinkedHashSet<>();
        for (SysMenu menu : menuService.listByUserId(user.getId())) {
            if (menu.getPerms() != null && !menu.getPerms().isBlank()) {
                permissions.add(menu.getPerms());
            }
        }
        if (admin) {
            permissions.add(SecurityConstants.ALL_PERMISSION);
        }
        loginUser.setPermissions(permissions);

        if (admin || fullScope) {
            // 「全部数据范围」不限于超级管理员：情报分析员这类全局只读角色同样适用，
            // 漏判会让他们被降级成「仅本人」，统计报表就成了摆设
            loginUser.setDataScope("1");
            return loginUser;
        }
        Set<Long> deptIds = new LinkedHashSet<>();
        deptIds.add(user.getDeptId());
        if (deptAndChild) {
            deptIds.addAll(deptService.descendantIds(user.getDeptId()));
        }
        if (custom) {
            deptIds.addAll(roleMapper.selectCustomDeptIdsByUserId(user.getId()));
        }
        loginUser.setDataScopeDeptIds(deptIds);
        loginUser.setDataScope(resolveScope(deptAndChild, custom, deptOnly));
        return loginUser;
    }

    /** 多角色时取最宽松的数据范围（优先级：3 本部门及以下 > 5 自定义 > 2 本部门 > 4 仅本人） */
    private String resolveScope(boolean deptAndChild, boolean custom, boolean deptOnly) {
        if (deptAndChild) {
            return "3";
        }
        if (custom) {
            return "5";
        }
        if (deptOnly) {
            return "2";
        }
        return "4";
    }

    private void requireDept(Long deptId) {
        if (deptMapper.selectById(deptId) == null) {
            throw ServiceException.badRequest("所属部门不存在");
        }
    }

    private void requireRoles(List<Long> roleIds) {
        long count = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().in(SysRole::getId, roleIds));
        if (count != roleIds.stream().distinct().count()) {
            throw ServiceException.badRequest("包含不存在的角色");
        }
    }
}
