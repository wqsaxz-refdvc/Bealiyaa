package com.smartpolice.warning.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 预警规则分页查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WarnRuleQuery extends PageQuery {

    private String code;

    private String name;

    private String ruleType;

    private String level;

    private String scopeType;

    /** 是否启用：1 启用 0 停用 */
    private Integer isEnabled;
}
