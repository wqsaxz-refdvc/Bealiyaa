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
 * 警情频率执行器（rule_type = ALARM_FREQ）。
 *
 * <p>指标语义：{@code TOTAL_ALARM_COUNT} 统计各部门全部警情数；
 * {@code URGENT_ALARM_COUNT} 只统计紧急程度为 URGENT 的紧急警情数。
 * 统计对象为接警部门（biz_alarm.dept_id）。
 * 作用范围：ALL 全部部门；DEPT 指定接警部门（PLACE_TYPE 与警情频率无关，视为不限制）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlarmFreqExecutor extends AbstractRuleExecutor {

    private final WarnMetricMapper metricMapper;

    @Override
    public String ruleType() {
        return WarnConstants.RULE_TYPE_ALARM_FREQ;
    }

    @Override
    public List<WarningCandidate> execute(WarnRule rule, LocalDateTime now) {
        String metricKey = rule.getMetricKey();
        boolean urgentOnly = WarnConstants.METRIC_URGENT_ALARM_COUNT.equals(metricKey);
        if (!urgentOnly && !WarnConstants.METRIC_TOTAL_ALARM_COUNT.equals(metricKey)) {
            log.warn("规则[{}]类型为 {}，不支持指标 {}，仅支持 {} / {}",
                    rule.getCode(), ruleType(), metricKey,
                    WarnConstants.METRIC_TOTAL_ALARM_COUNT, WarnConstants.METRIC_URGENT_ALARM_COUNT);
            return new ArrayList<>();
        }
        LocalDateTime begin = windowBegin(rule, now);
        Long deptId = resolveDeptScope(rule);
        List<MetricItem> rows = metricMapper.countDeptAlarms(begin, now, deptId, urgentOnly, SAMPLE_SIZE);

        List<WarningCandidate> candidates = new ArrayList<>();
        String window = windowText(rule);
        String label = urgentOnly ? "紧急警情" : "警情总量";
        for (MetricItem row : rows) {
            long value = row.getMetricValue() == null ? 0L : row.getMetricValue();
            if (!matched(rule, value)) {
                continue;
            }
            List<Long> sampleAlarmIds = parseSampleIds(row.getSampleIds());
            WarningCandidate candidate = new WarningCandidate();
            candidate.setDedupKey(dedupKey(rule, String.valueOf(row.getObjectId()), now));
            candidate.setTitle("「" + row.getName() + "」" + window + "内" + label + " " + value + " 起");
            candidate.setContent("部门「" + row.getName() + "」近" + window + "内" + label + "为 " + value
                    + " 起，满足规则「" + rule.getName() + "」的触发条件（" + thresholdText(rule)
                    + "），请研判警情态势并合理调配警力。");
            candidate.setPayload(buildPayload(rule, value, begin, now, "sampleAlarmIds", sampleAlarmIds));
            candidate.setRelatedAlarmId(sampleAlarmIds.isEmpty() ? null : sampleAlarmIds.get(0));
            candidate.setDeptId(row.getObjectId());
            candidates.add(candidate);
        }
        return candidates;
    }
}
