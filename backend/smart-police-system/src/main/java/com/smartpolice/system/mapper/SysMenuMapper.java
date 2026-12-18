package com.smartpolice.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.system.domain.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /** 查询用户拥有的全部菜单（含按钮，用于权限标识） */
    @Select("""
            SELECT DISTINCT m.* FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id
            JOIN sys_user_role ur ON ur.role_id = rm.role_id
            WHERE ur.user_id = #{userId} AND m.del_flag = 0 AND m.status = '0'
            ORDER BY m.parent_id, m.sort_order
            """)
    List<SysMenu> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId}")
    List<Long> selectMenuIdsByRoleId(@Param("roleId") Long roleId);

    @Select("SELECT COUNT(1) FROM sys_menu WHERE parent_id = #{menuId} AND del_flag = 0")
    long countChildren(@Param("menuId") Long menuId);
}
