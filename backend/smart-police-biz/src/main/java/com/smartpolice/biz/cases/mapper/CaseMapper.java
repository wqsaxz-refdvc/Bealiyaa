package com.smartpolice.biz.cases.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.cases.dto.CaseQuery;
import com.smartpolice.biz.cases.entity.Case;
import com.smartpolice.biz.cases.vo.CasePersonVO;
import com.smartpolice.common.annotation.DataScope;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CaseMapper extends BaseMapper<Case> {

    /**
     * 分页查询案件。
     * <p>数据权限由拦截器按登录人数据范围追加 {@code c.dept_id} / {@code c.officer_id} 过滤条件，
     * 因此 SQL 主表必须使用别名 c。</p>
     */
    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    Page<Case> selectCasePage(Page<Case> page, @Param("q") CaseQuery query);

    /**
     * 导出游标分批查询：按 id 升序取 lastId 之后的一批。
     * <p>用 id 游标而不是 OFFSET，避免深分页扫描；单批由服务层限制在 5000 条以内。</p>
     */
    @DataScope(deptAlias = "c", userAlias = "c", userColumn = "officer_id", userIdColumn = true)
    List<Case> selectExportBatch(@Param("q") CaseQuery query, @Param("lastId") Long lastId, @Param("limit") int limit);

    /** 案件详情（关联警情编号、场所名称、部门名称、承办民警姓名） */
    Case selectCaseDetail(@Param("id") Long id);

    /** 案件关联人员（左连接 biz_person 补人员编号与姓名） */
    List<CasePersonVO> selectPersonsByCaseId(@Param("caseId") Long caseId);

    /** 按 ID 查来源警情的部门与承办人，供引用前按承办人口径做数据范围校验 */
    @Select("SELECT id, dept_id, handle_user_id FROM biz_alarm WHERE id = #{id} AND del_flag = 0")
    OwnershipRef selectAlarmOwnership(@Param("id") Long id);

    /** 按 ID 查案发场所的部门与创建人，供引用前按创建人口径做数据范围校验 */
    @Select("SELECT id, dept_id, create_by FROM biz_place WHERE id = #{id} AND del_flag = 0")
    OwnershipRef selectPlaceOwnership(@Param("id") Long id);

    /** 批量查询关联人员的部门与创建人，供关联人员保存前按创建人口径做数据范围校验 */
    @Select("<script>SELECT p.id, p.dept_id, p.create_by FROM biz_person p"
            + " WHERE p.del_flag = 0 AND p.id IN"
            + " <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<OwnershipRef> selectPersonOwnerships(@Param("ids") List<Long> ids);

    /**
     * 解除涉案物品与案件的关联：案件删除时只把 case_id 置空，物品本身保留。
     */
    @Update("UPDATE biz_item SET case_id = NULL WHERE case_id = #{caseId}")
    int clearItemCaseId(@Param("caseId") Long caseId);

    /** 被引用业务记录的归属信息（仅用于数据范围校验，不对外返回） */
    @Data
    class OwnershipRef {
        private Long id;
        private Long deptId;
        private String createBy;
        private Long handleUserId;
        private Long officerId;
    }
}
