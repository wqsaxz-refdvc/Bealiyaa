package com.smartpolice.system.domain.vo;

import com.smartpolice.system.domain.entity.SysMenu;
import lombok.Data;

import java.util.List;

@Data
public class MenuVO {

    private Long id;
    private Long parentId;
    private String name;
    private Integer sortOrder;
    private String path;
    private String component;
    private String menuType;
    private String visible;
    private String icon;
    private String perms;
    private String status;
    private String remark;
    private List<MenuVO> children;

    public static MenuVO from(SysMenu menu) {
        MenuVO vo = new MenuVO();
        vo.setId(menu.getId());
        vo.setParentId(menu.getParentId());
        vo.setName(menu.getName());
        vo.setSortOrder(menu.getSortOrder());
        vo.setPath(menu.getPath());
        vo.setComponent(menu.getComponent());
        vo.setMenuType(menu.getMenuType());
        vo.setVisible(menu.getVisible());
        vo.setIcon(menu.getIcon());
        vo.setPerms(menu.getPerms());
        vo.setStatus(menu.getStatus());
        vo.setRemark(menu.getRemark());
        return vo;
    }
}
