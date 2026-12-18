package com.smartpolice.warning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.warning.dto.WarnRuleQuery;
import com.smartpolice.warning.entity.WarnRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 预警规则 Mapper。
 */
@Mapper
public interface WarnRuleMapper extends BaseMapper<WarnRule> {

    /**
     * 分页查询预警规则。规则是全局配置，不按部门数据权限过滤。
     */
    Page<WarnRule> selectRulePage(Page<WarnRule> page, @Param("q") WarnRuleQuery query);
}
