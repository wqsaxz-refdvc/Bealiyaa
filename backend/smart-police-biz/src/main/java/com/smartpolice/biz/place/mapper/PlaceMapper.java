package com.smartpolice.biz.place.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.place.dto.PlaceQuery;
import com.smartpolice.biz.place.entity.Place;
import com.smartpolice.common.annotation.DataScope;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Collection;
import java.util.List;

@Mapper
public interface PlaceMapper extends BaseMapper<Place> {

    /**
     * 分页查询场所。场所的「仅本人」按创建人（create_by）判定。
     */
    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    Page<Place> selectPlacePage(Page<Place> page, @Param("q") PlaceQuery query);

    /**
     * 场所下拉列表（受数据权限约束）。
     */
    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    List<Place> selectPlaceAll();

    /**
     * 场所详情（JOIN 补齐部门名称）。按 ID 访问，可见性由服务层后置校验。
     */
    Place selectPlaceDetail(@Param("id") Long id);

    /**
     * 查询给定名称中已存在的场所名称，用于导入时一次性判重，避免逐行查库。
     * <p>必须带数据权限：只比对学生当前可见范围内的场所，否则可以通过
     * 「场所名称已存在」的报错探测其他部门是否存在同名场所。</p>
     */
    @DataScope(deptAlias = "p", userAlias = "p", userColumn = "create_by")
    List<String> selectExistingNames(@Param("names") Collection<String> names);

    /**
     * 事务内锁定场所行（SELECT ... FOR UPDATE），用于删除前与警情新增/改挂时的
     * alarm_count 更新串行化，避免「检查无引用后被并发插入警情」的竞态。
     * 返回 null 表示记录不存在或已被删除。
     */
    @Select("SELECT id FROM biz_place WHERE id = #{id} AND del_flag = 0 FOR UPDATE")
    Long lockById(@Param("id") Long id);

    /**
     * 场所被未删除警情引用的数量。
     */
    @Select("SELECT COUNT(1) FROM biz_alarm WHERE place_id = #{placeId} AND del_flag = 0")
    long countAlarmRefs(@Param("placeId") Long placeId);

    /**
     * 场所被未删除案件引用的数量。
     */
    @Select("SELECT COUNT(1) FROM biz_case WHERE place_id = #{placeId} AND del_flag = 0")
    long countCaseRefs(@Param("placeId") Long placeId);

    /**
     * 警情新增时关联场所的警情计数 +1（在警情事务内调用）。
     */
    @Update("UPDATE biz_place SET alarm_count = alarm_count + 1, update_time = NOW() WHERE id = #{placeId} AND del_flag = 0")
    int incrementAlarmCount(@Param("placeId") Long placeId);

    /**
     * 警情删除或改挂其他场所时关联场所的警情计数 -1，最低为 0。
     */
    @Update("UPDATE biz_place SET alarm_count = GREATEST(alarm_count - 1, 0), update_time = NOW() WHERE id = #{placeId} AND del_flag = 0")
    int decrementAlarmCount(@Param("placeId") Long placeId);
}
