package com.smartpolice.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.domain.PageQuery;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.RoleSaveRequest;
import com.smartpolice.system.domain.entity.SysRole;
import com.smartpolice.system.mapper.SysMenuMapper;
import com.smartpolice.system.mapper.SysRoleMapper;
import com.smartpolice.system.security.TokenService;
import com.smartpolice.system.service.SysRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final TokenService tokenService;

    @Override
    public PageResult<SysRole> page(PageQuery pageQuery, String keyword, String status) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysRole::getName, keyword).or().like(SysRole::getCode, keyword))
                .eq(StringUtils.hasText(status), SysRole::getStatus, status)
                .orderByAsc(SysRole::getSortOrder);
        return PageResult.of(roleMapper.selectPage(pageQuery.toPage(), wrapper));
    }

    @Override
    public List<SysRole> listAll() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getStatus, CommonConstants.STATUS_NORMAL)
                .orderByAsc(SysRole::getSortOrder));
    }

    @Override
    public SysRole getById(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw ServiceException.notFound("角色不存在");
        }
        return role;
    }

    @Override
    public List<SysRole> listByUserId(Long userId) {
        return roleMapper.selectByUserId(userId);
    }

    @Override
    public List<Long> listMenuIds(Long roleId) {
        return menuMapper.selectMenuIdsByRoleId(roleId);
    }

    @Override
    public List<Long> listDeptIds(Long roleId) {
        return roleMapper.selectDeptIdsByRoleId(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(RoleSaveRequest request) {
        checkCodeUnique(request.getCode(), null);
        SysRole role = new SysRole();
        BeanUtils.copyProperties(request, role);
        role.setBuiltin(0);
        if (role.getStatus() == null) {
            role.setStatus(CommonConstants.STATUS_NORMAL);
        }
        roleMapper.insert(role);
        saveRelations(role.getId(), request);
        return role.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, RoleSaveRequest request) {
        SysRole existing = getById(id);
        if (Integer.valueOf(1).equals(existing.getBuiltin())) {
            throw ServiceException.badRequest("内置角色不允许修改编码与数据范围");
        }
        checkCodeUnique(request.getCode(), id);
        SysRole role = new SysRole();
        BeanUtils.copyProperties(request, role);
        role.setId(id);
        roleMapper.updateById(role);
        roleMapper.deleteRoleMenus(id);
        roleMapper.deleteRoleDepts(id);
        saveRelations(id, request);
        // 角色菜单权限或数据范围变更后，该角色下用户会话里的权限快照已过期，立即撤销其全部会话
        for (Long userId : roleMapper.selectUserIdsByRoleId(id)) {
            tokenService.revokeAllSessions(userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysRole existing = getById(id);
        if (Integer.valueOf(1).equals(existing.getBuiltin())) {
            throw ServiceException.badRequest("内置角色不允许删除");
        }
        if (roleMapper.countUsersByRoleId(id) > 0) {
            throw ServiceException.badRequest("角色已分配给用户，无法删除");
        }
        roleMapper.deleteRoleMenus(id);
        roleMapper.deleteRoleDepts(id);
        roleMapper.deleteById(id);
    }

    private void saveRelations(Long roleId, RoleSaveRequest request) {
        if (request.getMenuIds() != null && !request.getMenuIds().isEmpty()) {
            roleMapper.insertRoleMenus(roleId, request.getMenuIds().stream().distinct().toList());
        }
        if ("5".equals(request.getDataScope()) && request.getDeptIds() != null && !request.getDeptIds().isEmpty()) {
            roleMapper.insertRoleDepts(roleId, request.getDeptIds().stream().distinct().toList());
        }
    }

    private void checkCodeUnique(String code, Long excludeId) {
        long count = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getCode, code)
                .ne(excludeId != null, SysRole::getId, excludeId));
        if (count > 0) {
            throw ServiceException.conflict("角色编码已存在: " + code);
        }
    }
}
