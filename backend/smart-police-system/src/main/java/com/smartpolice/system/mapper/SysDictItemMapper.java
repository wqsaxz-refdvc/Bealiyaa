package com.smartpolice.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.system.domain.entity.SysDictItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysDictItemMapper extends BaseMapper<SysDictItem> {

    @Select("""
            SELECT i.* FROM sys_dict_item i
            JOIN sys_dict_type t ON t.id = i.dict_type_id AND t.del_flag = 0 AND t.status = '0'
            WHERE t.code = #{typeCode} AND i.del_flag = 0 AND i.status = '0'
            ORDER BY i.sort_order, i.id
            """)
    List<SysDictItem> selectByTypeCode(@Param("typeCode") String typeCode);
}
