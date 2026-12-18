package com.smartpolice.biz.person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.person.dto.PersonQuery;
import com.smartpolice.biz.person.entity.Person;
import com.smartpolice.common.annotation.DataScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PersonMapper extends BaseMapper<Person> {

    /**
     * 分页查询人员。数据权限由拦截器按登录人的数据范围追加部门/创建人过滤条件。
     */
    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    Page<Person> selectPersonPage(Page<Person> page, @Param("q") PersonQuery query);

    /**
     * 导出用游标查询：按主键升序每次取一批，避免一次性加载全表。
     * 同样标注数据权限，导出不能绕过列表的可见范围。
     */
    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    List<Person> selectExportBatch(@Param("q") PersonQuery query,
                                   @Param("lastId") Long lastId,
                                   @Param("limit") int limit);

    /**
     * 按身份证号摘要查重。身份证号唯一索引覆盖逻辑删除的行，因此不过滤 del_flag。
     */
    long countByIdNumberHash(@Param("hash") String hash, @Param("excludeId") Long excludeId);

    /**
     * 按手机号摘要查重（仅未删除数据）。
     */
    long countByPhoneHash(@Param("hash") String hash, @Param("excludeId") Long excludeId);

    /**
     * 统计人员被案件关联的数量，删除前校验。
     */
    long countCaseRelation(@Param("personId") Long personId);
}
