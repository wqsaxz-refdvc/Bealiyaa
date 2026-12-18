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
import java.util.Map;

/**
 * 警情聚集执行器（rule_type = ALARM_CLUSTER）。
 *
 * <p>指标语义：{@code SAME_ADDRESS_ALARM_COUNT} —— 同一报警地址（按「地址 + 接警部门」聚合）
 * 在统计时间窗内的警情数。
 * 作用范围：ALL 全部地址；DEPT 指定接警部门（PLACE_TYPE 与地址聚集无关，视为不限制）。</p>
 *
 * <p>去重对象使用 {@code {deptId}:ADDR_MD5前16位}：SQL 按「地址 + 接警部门」聚合，不同部门下相同地址
 * 属于各自独立的预警对象，去重键必须带上部门 ID，否则跨部门相同地址会命中同一个去重键，
 * 只有先扫到的那个部门能生成预警，其余部门的预警会被静默丢弃。地址摘要避免地址文本过长或
 * 包含分隔符破坏去重键结构。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlarmClusterExecutor extends AbstractRuleExecutor {

    private final WarnMetricMapper metricMapper;

    @Override
    public String ruleType() {
        return WarnConstants.RULE_TYPE_ALARM_CLUSTER;
    }

    @Override
    public List<WarningCandidate> execute(WarnRule rule, LocalDateTime now) {
        if (!WarnConstants.METRIC_SAME_ADDRESS_ALARM_COUNT.equals(rule.getMetricKey())) {
            log.warn("规则[{}]类型为 {}，不支持指标 {}，仅支持 {}",
                    rule.getCode(), ruleType(), rule.getMetricKey(), WarnConstants.METRIC_SAME_ADDRESS_ALARM_COUNT);
            return new ArrayList<>();
        }
        LocalDateTime begin = windowBegin(rule, now);
        Long deptId = resolveDeptScope(rule);
        List<MetricItem> rows = metricMapper.countAddressAlarms(begin, now, deptId, SAMPLE_SIZE);

        List<WarningCandidate> candidates = new ArrayList<>();
        String window = windowText(rule);
        for (MetricItem row : rows) {
            long value = row.getMetricValue() == null ? 0L : row.getMetricValue();
            if (!matched(rule, value)) {
                continue;
            }
            List<Long> sampleAlarmIds = parseSampleIds(row.getSampleIds());
            String address = safe(row.getName());
            WarningCandidate candidate = new WarningCandidate();
            // 去重键必须带上部门 ID，与 SQL 的「地址 + 接警部门」聚合口径保持一致
            candidate.setDedupKey(dedupKey(rule, row.getDeptId() + ":ADDR_" + digest(address), now));
            candidate.setTitle("地址「" + address + "」" + window + "内警情聚集 " + value + " 起");
            candidate.setContent("地址「" + address + "」近" + window + "内（责任部门：" + safe(row.getDeptName())
                    + "）共发生警情 " + value + " 起，满足规则「" + rule.getName() + "」的触发条件（"
                    + thresholdText(rule) + "），存在聚集风险，请及时研判处置。");
            Map<String, Object> payload = buildPayload(rule, value, begin, now, "sampleAlarmIds", sampleAlarmIds);
            payload.put("address", address);
            candidate.setPayload(payload);
            candidate.setRelatedAlarmId(sampleAlarmIds.isEmpty() ? null : sampleAlarmIds.get(0));
            candidate.setRelatedPlaceId(row.getObjectId());
            candidate.setDeptId(row.getDeptId());
            candidates.add(candidate);
        }
        return candidates;
    }
}
