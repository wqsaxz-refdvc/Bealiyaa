package com.smartpolice.warning.vo;

import com.smartpolice.warning.entity.WarnRule;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 预警规则展示对象。
 */
@Data
public class WarnRuleVO {

    private Long id;
    private String code;
    private String name;
    private String ruleType;
    private String metricKey;
    private String compareOp;
    private BigDecimal threshold;
    private Integer timeWindowHours;
    private String scopeType;
    private String scopeValue;
    private String level;
    private String cron;
    private Integer dedupHours;
    private Integer isEnabled;
    private Integer sortOrder;
    private String description;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public static WarnRuleVO from(WarnRule rule) {
        WarnRuleVO vo = new WarnRuleVO();
        vo.setId(rule.getId());
        vo.setCode(rule.getCode());
        vo.setName(rule.getName());
        vo.setRuleType(rule.getRuleType());
        vo.setMetricKey(rule.getMetricKey());
        vo.setCompareOp(rule.getCompareOp());
        vo.setThreshold(rule.getThreshold());
        vo.setTimeWindowHours(rule.getTimeWindowHours());
        vo.setScopeType(rule.getScopeType());
        vo.setScopeValue(rule.getScopeValue());
        vo.setLevel(rule.getLevel());
        vo.setCron(rule.getCron());
        vo.setDedupHours(rule.getDedupHours());
        vo.setIsEnabled(rule.getIsEnabled());
        vo.setSortOrder(rule.getSortOrder());
        vo.setDescription(rule.getDescription());
        vo.setRemark(rule.getRemark());
        vo.setCreateTime(rule.getCreateTime());
        vo.setUpdateTime(rule.getUpdateTime());
        return vo;
    }
}
