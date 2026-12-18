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
 * 场所风险执行器（rule_type = PLACE_RISK）。
 *
 * <p>指标语义：{@code ALARM_COUNT} —— 场所在统计时间窗内的警情数。
 * 作用范围：ALL 全部场所；DEPT 指定管辖部门的场所；PLACE_TYPE 指定场所类别。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlaceRiskExecutor extends AbstractRuleExecutor {

    private final WarnMetricMapper metricMapper;

    @Override
    public String ruleType() {
        return WarnConstants.RULE_TYPE_PLACE_RISK;
    }

    @Override
    public List<WarningCandidate> execute(WarnRule rule, LocalDateTime now) {
        if (!WarnConstants.METRIC_ALARM_COUNT.equals(rule.getMetricKey())) {
            log.warn("规则[{}]类型为 {}，不支持指标 {}，仅支持 {}",
                    rule.getCode(), ruleType(), rule.getMetricKey(), WarnConstants.METRIC_ALARM_COUNT);
            return new ArrayList<>();
        }
        LocalDateTime begin = windowBegin(rule, now);
        Long deptId = resolveDeptScope(rule);
        String placeType = resolvePlaceTypeScope(rule);
        List<MetricItem> rows = metricMapper.countPlaceAlarms(begin, now, deptId, placeType, SAMPLE_SIZE);

        List<WarningCandidate> candidates = new ArrayList<>();
        String window = windowText(rule);
        for (MetricItem row : rows) {
            long value = row.getMetricValue() == null ? 0L : row.getMetricValue();
            if (!matched(rule, value)) {
                continue;
            }
            List<Long> sampleAlarmIds = parseSampleIds(row.getSampleIds());
            WarningCandidate candidate = new WarningCandidate();
            candidate.setDedupKey(dedupKey(rule, String.valueOf(row.getObjectId()), now));
            candidate.setTitle("场所「" + row.getName() + "」" + window + "内发生警情 " + value + " 起");
            candidate.setContent("场所「" + row.getName() + "」（编号 " + safe(row.getCode()) + "，类别 "
                    + safe(row.getCategory()) + "）近" + window + "内警情数为 " + value + " 起，满足规则「"
                    + rule.getName() + "」的触发条件（" + thresholdText(rule) + "），请及时开展隐患排查与巡逻防控。");
            candidate.setPayload(buildPayload(rule, value, begin, now, "sampleAlarmIds", sampleAlarmIds));
            candidate.setRelatedAlarmId(sampleAlarmIds.isEmpty() ? null : sampleAlarmIds.get(0));
            candidate.setRelatedPlaceId(row.getObjectId());
            candidate.setDeptId(row.getDeptId());
            candidates.add(candidate);
        }
        return candidates;
    }
}
