package com.smartpolice.system.service;

import com.smartpolice.system.domain.dto.MenuSaveRequest;
import com.smartpolice.system.domain.entity.SysMenu;
import com.smartpolice.system.domain.vo.MenuVO;
import com.smartpolice.system.domain.vo.RouterVO;

import java.util.List;
import java.util.Set;

public interface SysMenuService {

    List<MenuVO> tree(String name, String status);

    /** 用户拥有的全部菜单（含按钮），超级管理员返回全部 */
    List<SysMenu> listByUserId(Long userId);

    Set<String> permsByUserId(Long userId);

    /** 前端动态路由 */
    List<RouterVO> routersByUserId(Long userId);

    Long create(MenuSaveRequest request);

    void update(Long id, MenuSaveRequest request);

    void delete(Long id);
}
