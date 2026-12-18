package com.smartpolice.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.common.annotation.DataScope;
import com.smartpolice.common.constant.SecurityConstants;
import com.smartpolice.system.domain.dto.UserQuery;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.domain.vo.PushTargetVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 分页查询用户。数据权限由拦截器按登录人的数据范围追加部门过滤条件。
     */
    @DataScope(deptAlias = "u", userAlias = "u", userColumn = "id", userIdColumn = true)
    Page<SysUser> selectUserPage(Page<SysUser> page, @Param("q") UserQuery query);

    @DataScope(deptAlias = "u", userAlias = "u", userColumn = "id", userIdColumn = true)
    @Select("SELECT u.id, u.username, u.nick_name, u.dept_id FROM sys_user u WHERE u.del_flag = 0 AND u.status = '0' ORDER BY u.dept_id, u.id")
    List<SysUser> selectOptions();

    @Select("SELECT * FROM sys_user WHERE username = #{username} AND del_flag = 0 LIMIT 1")
    SysUser selectByUsername(@Param("username") String username);

    /**
     * 批量查询某部门下正常状态用户及其数据范围类别（是否仅本人），用于 SSE 推送过滤。
     * <p>口径与 SysUserServiceImpl.buildLoginUser 保持一致：拥有超级管理员角色，或任一启用角色的
     * data_scope 属于 1全部/2本部门/3本部门及以下/5自定义 时不是「仅本人」；其余（含无角色、仅 4仅本人）才是仅本人。</p>
     */
    @Select("SELECT u.id AS userId, "
            + "CASE WHEN COUNT(CASE WHEN r.code = '" + SecurityConstants.SUPER_ADMIN_ROLE
            + "' OR r.data_scope IN ('1', '2', '3', '5') THEN 1 END) > 0 THEN 0 ELSE 1 END AS selfOnly "
            + "FROM sys_user u "
            + "LEFT JOIN sys_user_role ur ON ur.user_id = u.id "
            + "LEFT JOIN sys_role r ON r.id = ur.role_id AND r.del_flag = 0 AND r.status = '0' "
            + "WHERE u.del_flag = 0 AND u.status = '0' AND u.dept_id = #{deptId} "
            + "GROUP BY u.id")
    List<PushTargetVO> selectDeptPushTargets(@Param("deptId") Long deptId);

    @Select("SELECT COUNT(1) FROM sys_user WHERE dept_id = #{deptId} AND del_flag = 0")
    long countByDeptId(@Param("deptId") Long deptId);

    @Insert("<script>INSERT INTO sys_user_role (user_id, role_id) VALUES "
            + "<foreach collection='roleIds' item='roleId' separator=','>(#{userId}, #{roleId})</foreach></script>")
    int insertUserRoles(@Param("userId") Long userId, @Param("roleIds") List<Long> roleIds);

    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteUserRoles(@Param("userId") Long userId);
}
