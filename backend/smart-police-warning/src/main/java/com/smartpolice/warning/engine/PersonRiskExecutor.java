package com.smartpolice.warning.engine;

import com.smartpolice.warning.constant.WarnConstants;
import com.smartpolice.warning.entity.WarnRule;
import com.smartpolice.warning.mapper.WarnMetricMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 重点人员涉案执行器（rule_type = PERSON_RISK）。
 *
 * <p>指标语义：{@code SUSPECT_CASE_COUNT} —— 重点人员（person_type = KEY_PERSON）在统计时间窗内
 * 作为嫌疑人（role_type = SUSPECT）关联的案件数。
 * 作用范围：ALL 全部重点人员；DEPT 指定管辖部门的人员（PLACE_TYPE 与人员无关，视为不限制）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PersonRiskExecutor extends AbstractRuleExecutor {

    private final WarnMetricMapper metricMapper;

    @Override
    public String ruleType() {
        return WarnConstants.RULE_TYPE_PERSON_RISK;
    }

    @Override
    public List<WarningCandidate> execute(WarnRule rule, LocalDateTime now) {
        if (!WarnConstants.METRIC_SUSPECT_CASE_COUNT.equals(rule.getMetricKey())) {
            log.warn("规则[{}]类型为 {}，不支持指标 {}，仅支持 {}",
                    rule.getCode(), ruleType(), rule.getMetricKey(), WarnConstants.METRIC_SUSPECT_CASE_COUNT);
            return new ArrayList<>();
        }
        LocalDateTime begin = windowBegin(rule, now);
        Long deptId = resolveDeptScope(rule);
        List<MetricItem> rows = metricMapper.countPersonSuspectCases(begin, now, deptId, SAMPLE_SIZE);

        List<WarningCandidate> candidates = new ArrayList<>();
        String window = windowText(rule);
        for (MetricItem row : rows) {
            long value = row.getMetricValue() == null ? 0L : row.getMetricValue();
            if (!matched(rule, value)) {
                continue;
            }
            List<Long> sampleCaseIds = parseSampleIds(row.getSampleIds());
            WarningCandidate candidate = new WarningCandidate();
            candidate.setDedupKey(dedupKey(rule, String.valueOf(row.getObjectId()), now));
            candidate.setTitle("重点人员「" + row.getName() + "」" + window + "内涉嫌疑案件 " + value + " 起");
            candidate.setContent("重点人员「" + row.getName() + "」（编号 " + safe(row.getCode()) + "，类别 "
                    + safe(row.getCategory()) + "）近" + window + "内作为嫌疑人关联案件 " + value + " 起，满足规则「"
                    + rule.getName() + "」的触发条件（" + thresholdText(rule) + "），请及时核查并落实管控措施。");
            candidate.setPayload(buildPayload(rule, value, begin, now, "sampleCaseIds", sampleCaseIds));
            candidate.setRelatedPersonId(row.getObjectId());
            candidate.setDeptId(row.getDeptId());
            candidates.add(candidate);
        }
        return candidates;
    }
}
