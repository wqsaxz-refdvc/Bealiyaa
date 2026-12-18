package com.smartpolice.warning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.common.annotation.DataScope;
import com.smartpolice.warning.dto.WarnRecordQuery;
import com.smartpolice.warning.entity.WarnRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 预警记录 Mapper。
 */
@Mapper
public interface WarnRecordMapper extends BaseMapper<WarnRecord> {

    /**
     * 分页查询预警记录。
     *
     * <p>数据权限由拦截器追加：按责任部门过滤（「本部门 / 本部门及以下 / 自定义」），
     * 数据范围为「仅本人」时按 {@code w.assignee_id = 当前用户ID} 过滤（只能看到本人承办的预警），
     * 因此 XML 中主表别名必须是 {@code w}。</p>
     */
    @DataScope(deptAlias = "w", userAlias = "w", userColumn = "assignee_id", userIdColumn = true)
    Page<WarnRecord> selectRecordPage(Page<WarnRecord> page, @Param("q") WarnRecordQuery query);

    /**
     * 查询预警详情（关联部门名称、承办人姓名、处理人姓名）。按 ID 访问，数据权限在 Service 后置校验。
     */
    WarnRecord selectRecordDetail(@Param("id") Long id);
}
