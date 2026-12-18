package com.smartpolice.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.TreeUtils;
import com.smartpolice.system.domain.dto.MenuSaveRequest;
import com.smartpolice.system.domain.entity.SysMenu;
import com.smartpolice.system.domain.vo.MenuVO;
import com.smartpolice.system.domain.vo.RouterVO;
import com.smartpolice.system.mapper.SysMenuMapper;
import com.smartpolice.system.service.SysMenuService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SysMenuServiceImpl implements SysMenuService {

    private static final String LAYOUT = "Layout";

    private final SysMenuMapper menuMapper;

    @Override
    public List<MenuVO> tree(String name, String status) {
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<SysMenu>()
                .like(StringUtils.hasText(name), SysMenu::getName, name)
                .eq(StringUtils.hasText(status), SysMenu::getStatus, status)
                .orderByAsc(SysMenu::getParentId, SysMenu::getSortOrder);
        List<MenuVO> nodes = menuMapper.selectList(wrapper).stream().map(MenuVO::from).toList();
        return TreeUtils.build(nodes, MenuVO::getId, MenuVO::getParentId, MenuVO::getChildren, MenuVO::setChildren);
    }

    @Override
    public List<SysMenu> listByUserId(Long userId) {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        if ((loginUser != null && loginUser.isAdmin()) || userId == null) {
            return menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getStatus, CommonConstants.STATUS_NORMAL)
                    .orderByAsc(SysMenu::getParentId, SysMenu::getSortOrder));
        }
        return menuMapper.selectByUserId(userId);
    }

    @Override
    public Set<String> permsByUserId(Long userId) {
        Set<String> perms = new LinkedHashSet<>();
        for (SysMenu menu : listByUserId(userId)) {
            if (StringUtils.hasText(menu.getPerms())) {
                perms.add(menu.getPerms());
            }
        }
        return perms;
    }

    @Override
    public List<RouterVO> routersByUserId(Long userId) {
        List<SysMenu> menus = listByUserId(userId).stream()
                .filter(menu -> !"F".equals(menu.getMenuType()))
                .toList();
        List<SysMenu> roots = TreeUtils.build(new ArrayList<>(menus),
                SysMenu::getId, SysMenu::getParentId, SysMenu::getChildren, SysMenu::setChildren);
        return roots.stream().map(this::toRouter).toList();
    }

    private RouterVO toRouter(SysMenu menu) {
        RouterVO router = new RouterVO();
        router.setName(routeName(menu.getPath()));
        router.setPath(menu.getPath());
        router.setComponent("M".equals(menu.getMenuType()) ? LAYOUT : menu.getComponent());
        router.setHidden("1".equals(menu.getVisible()));
        router.setMeta(new RouterVO.Meta(menu.getName(), menu.getIcon()));
        if (menu.getChildren() != null && !menu.getChildren().isEmpty()) {
            router.setChildren(menu.getChildren().stream().map(this::toRouter).toList());
        }
        return router;
    }

    /** /alarm/list -> AlarmList */
    private String routeName(String path) {
        if (!StringUtils.hasText(path)) {
            return null;
        }
        StringBuilder name = new StringBuilder();
        for (String segment : path.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            name.append(Character.toUpperCase(segment.charAt(0))).append(segment.substring(1));
        }
        return name.toString();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(MenuSaveRequest request) {
        validate(request, null);
        SysMenu menu = new SysMenu();
        BeanUtils.copyProperties(request, menu);
        applyDefaults(menu);
        menuMapper.insert(menu);
        return menu.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, MenuSaveRequest request) {
        SysMenu existing = menuMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("菜单不存在");
        }
        validate(request, id);
        SysMenu menu = new SysMenu();
        BeanUtils.copyProperties(request, menu);
        menu.setId(id);
        applyDefaults(menu);
        menuMapper.updateById(menu);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (menuMapper.countChildren(id) > 0) {
            throw ServiceException.badRequest("存在子菜单，无法删除");
        }
        menuMapper.deleteById(id);
    }

    private void validate(MenuSaveRequest request, Long id) {
        if (request.getParentId() != null && request.getParentId() > 0) {
            if (request.getParentId().equals(id)) {
                throw ServiceException.badRequest("上级菜单不能是自己");
            }
            if (menuMapper.selectById(request.getParentId()) == null) {
                throw ServiceException.badRequest("上级菜单不存在");
            }
            checkParentNotDescendant(id, request.getParentId());
        }
        if ("C".equals(request.getMenuType())
                && (!StringUtils.hasText(request.getPath()) || !StringUtils.hasText(request.getComponent()))) {
            throw ServiceException.badRequest("菜单类型必须填写路由地址和组件路径");
        }
        if ("M".equals(request.getMenuType()) && !StringUtils.hasText(request.getPath())) {
            throw ServiceException.badRequest("目录类型必须填写路由地址");
        }
        if ("F".equals(request.getMenuType()) && !StringUtils.hasText(request.getPerms())) {
            throw ServiceException.badRequest("按钮类型必须填写权限标识");
        }
    }

    /**
     * 校验「父节点不能是当前菜单的后代」：沿父链向上查找，遇到当前菜单 ID 说明会形成环。
     * 用 visited 兜底防止历史脏数据里已存在环时死循环。
     */
    private void checkParentNotDescendant(Long menuId, Long parentId) {
        if (menuId == null || parentId == null || parentId <= 0) {
            return;
        }
        Set<Long> visited = new HashSet<>();
        Long current = parentId;
        while (current != null && current > 0 && visited.add(current)) {
            if (current.equals(menuId)) {
                throw ServiceException.badRequest("上级菜单不能是自己的下级菜单");
            }
            SysMenu ancestor = menuMapper.selectById(current);
            if (ancestor == null) {
                return;
            }
            current = ancestor.getParentId();
        }
    }

    private void applyDefaults(SysMenu menu) {
        if (menu.getStatus() == null) {
            menu.setStatus(CommonConstants.STATUS_NORMAL);
        }
        if (menu.getVisible() == null) {
            menu.setVisible("0");
        }
        if (menu.getParentId() == null) {
            menu.setParentId(CommonConstants.ROOT_ID);
        }
    }
}
