package com.smartpolice.warning.service;

import com.smartpolice.common.result.PageResult;
import com.smartpolice.warning.dto.WarnRuleQuery;
import com.smartpolice.warning.dto.WarnRuleSaveRequest;
import com.smartpolice.warning.vo.WarnRuleVO;

/**
 * 预警规则服务。
 */
public interface WarnRuleService {

    PageResult<WarnRuleVO> page(WarnRuleQuery query);

    WarnRuleVO get(Long id);

    Long create(WarnRuleSaveRequest request);

    void update(Long id, WarnRuleSaveRequest request);

    void delete(Long id);

    /** 启停规则：enabled = true 启用，false 停用 */
    void toggle(Long id, Boolean enabled);
}
