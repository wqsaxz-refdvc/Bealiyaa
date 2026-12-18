package com.smartpolice.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.system.domain.entity.SysDept;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysDeptMapper extends BaseMapper<SysDept> {

    /**
     * 查询某部门及其全部下级部门。
     *
     * @param deptId 部门 ID
     * @return 部门列表（含自身）
     */
    @Select("SELECT * FROM sys_dept WHERE del_flag = 0 AND (id = #{deptId} OR FIND_IN_SET(#{deptId}, ancestors))")
    List<SysDept> selectSelfAndDescendants(@Param("deptId") Long deptId);
}
