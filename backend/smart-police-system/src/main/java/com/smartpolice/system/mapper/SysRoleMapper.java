package com.smartpolice.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.system.domain.entity.SysRole;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    @Select("""
            SELECT r.* FROM sys_role r
            JOIN sys_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId} AND r.del_flag = 0 AND r.status = '0'
            ORDER BY r.sort_order
            """)
    List<SysRole> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);

    @Select("""
            SELECT rd.dept_id FROM sys_role_dept rd
            JOIN sys_role r ON r.id = rd.role_id AND r.del_flag = 0 AND r.status = '0'
            JOIN sys_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId}
            """)
    List<Long> selectCustomDeptIdsByUserId(@Param("userId") Long userId);

    @Select("SELECT COUNT(1) FROM sys_user_role ur JOIN sys_user u ON u.id = ur.user_id AND u.del_flag = 0 "
            + "WHERE ur.role_id = #{roleId}")
    long countUsersByRoleId(@Param("roleId") Long roleId);

    /**
     * 查询拥有指定角色的未删除用户 ID：角色菜单/数据范围变更后需要据此撤销这些用户的会话。
     */
    @Select("SELECT ur.user_id FROM sys_user_role ur JOIN sys_user u ON u.id = ur.user_id AND u.del_flag = 0 "
            + "WHERE ur.role_id = #{roleId}")
    List<Long> selectUserIdsByRoleId(@Param("roleId") Long roleId);

    @Insert("<script>INSERT INTO sys_role_menu (role_id, menu_id) VALUES "
            + "<foreach collection='menuIds' item='menuId' separator=','>(#{roleId}, #{menuId})</foreach></script>")
    int insertRoleMenus(@Param("roleId") Long roleId, @Param("menuIds") List<Long> menuIds);

    @Delete("DELETE FROM sys_role_menu WHERE role_id = #{roleId}")
    int deleteRoleMenus(@Param("roleId") Long roleId);

    @Insert("<script>INSERT INTO sys_role_dept (role_id, dept_id) VALUES "
            + "<foreach collection='deptIds' item='deptId' separator=','>(#{roleId}, #{deptId})</foreach></script>")
    int insertRoleDepts(@Param("roleId") Long roleId, @Param("deptIds") List<Long> deptIds);

    @Delete("DELETE FROM sys_role_dept WHERE role_id = #{roleId}")
    int deleteRoleDepts(@Param("roleId") Long roleId);

    @Select("SELECT dept_id FROM sys_role_dept WHERE role_id = #{roleId}")
    List<Long> selectDeptIdsByRoleId(@Param("roleId") Long roleId);
}
