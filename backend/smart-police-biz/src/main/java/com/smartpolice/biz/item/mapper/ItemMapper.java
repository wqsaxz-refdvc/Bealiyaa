package com.smartpolice.biz.item.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.item.dto.ItemQuery;
import com.smartpolice.biz.item.entity.Item;
import com.smartpolice.common.annotation.DataScope;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ItemMapper extends BaseMapper<Item> {

    /**
     * 分页查询物品。数据权限由拦截器按登录人的数据范围追加部门/创建人过滤条件。
     */
    @DataScope(deptAlias = "i", userAlias = "i", userColumn = "create_by")
    Page<Item> selectItemPage(Page<Item> page, @Param("q") ItemQuery query);

    /**
     * 物品详情（关联案件名称、部门名称）。
     */
    Item selectItemDetail(@Param("id") Long id);

    /**
     * 按 ID 查案件的部门与承办人，用于物品关联案件前的数据范围校验，
     * 放在本模块 Mapper 中避免依赖案件模块的内部查询。
     */
    @Select("SELECT id, dept_id, officer_id FROM biz_case WHERE id = #{id} AND del_flag = 0")
    OwnershipRef selectCaseOwnership(@Param("id") Long id);

    /** 被引用案件的归属信息（仅用于数据范围校验，不对外返回） */
    @Data
    class OwnershipRef {
        private Long id;
        private Long deptId;
        private Long officerId;
    }
}
