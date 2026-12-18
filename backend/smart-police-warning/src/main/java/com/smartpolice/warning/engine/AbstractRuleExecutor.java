package com.smartpolice.warning.engine;

import com.smartpolice.common.util.DateUtils;
import com.smartpolice.warning.constant.WarnConstants;
import com.smartpolice.warning.entity.WarnRule;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 规则执行器公共基类。
 *
 * <p>把四个执行器都要用到的「时间窗计算、周期分桶、去重键拼接、作用范围解析、payload 构造、
 * 阈值判断」抽到这里，执行器实现类只保留各自的指标语义（SQL 口径、标题与详情文案）。</p>
 */
public abstract class AbstractRuleExecutor implements RuleExecutor {

    /** 每个候选对象在 payload 中保留的样本 ID 上限，兼顾可溯源性与 JSON 体积 */
    protected static final int SAMPLE_SIZE = 20;

    private static final DateTimeFormatter HOUR_BUCKET = DateTimeFormatter.ofPattern("yyyyMMddHH");

    /** 时间窗小时数，配置缺失或非法时兜底 24 小时 */
    protected int windowHours(WarnRule rule) {
        Integer hours = rule.getTimeWindowHours();
        return hours == null || hours <= 0 ? 24 : hours;
    }

    /** 统计区间起点：now - timeWindowHours */
    protected LocalDateTime windowBegin(WarnRule rule, LocalDateTime now) {
        return now.minusHours(windowHours(rule));
    }

    /**
     * 周期分桶：时间窗 >= 24 小时按天分桶（yyyyMMdd），< 24 小时按小时分桶（yyyyMMddHH）。
     * 例：场所风险 7 天规则 => 20261219；警情聚集 6 小时规则 => 2026121901。
     * 这样同一对象在跨天（或跨小时）后属于新的周期，可以再次触发预警。
     */
    protected String periodBucket(WarnRule rule, LocalDateTime now) {
        return windowHours(rule) < 24 ? now.format(HOUR_BUCKET) : DateUtils.compact(now.toLocalDate());
    }

    /**
     * 去重键格式：{ruleType}:{ruleCode}:{对象标识}:{周期}，
     * 例如 PLACE_RISK:PLACE_RISK_7D:12:20261219，长度远小于 warn_record.dedup_key(191) 上限。
     */
    protected String dedupKey(WarnRule rule, String target, LocalDateTime now) {
        return rule.getRuleType() + ":" + rule.getCode() + ":" + target + ":" + periodBucket(rule, now);
    }

    /** scope_type = DEPT 时解析部门 ID；其余范围返回 null 表示不限制部门 */
    protected Long resolveDeptScope(WarnRule rule) {
        if (!WarnConstants.SCOPE_DEPT.equals(rule.getScopeType())) {
            return null;
        }
        if (rule.getScopeValue() == null || rule.getScopeValue().isBlank()) {
            throw new IllegalArgumentException("规则[" + rule.getCode() + "]作用范围为 DEPT 但未配置 scope_value");
        }
        try {
            return Long.parseLong(rule.getScopeValue().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("规则[" + rule.getCode()
                    + "]作用范围为 DEPT 但 scope_value 不是合法部门ID: " + rule.getScopeValue());
        }
    }

    /** scope_type = PLACE_TYPE 时解析场所类别编码；其余范围返回 null */
    protected String resolvePlaceTypeScope(WarnRule rule) {
        if (!WarnConstants.SCOPE_PLACE_TYPE.equals(rule.getScopeType())) {
            return null;
        }
        if (rule.getScopeValue() == null || rule.getScopeValue().isBlank()) {
            throw new IllegalArgumentException("规则[" + rule.getCode() + "]作用范围为 PLACE_TYPE 但未配置 scope_value");
        }
        return rule.getScopeValue().trim();
    }

    /** 阈值判断统一委托给 MetricComparator，避免各执行器各写一套比较逻辑 */
    protected boolean matched(WarnRule rule, long metricValue) {
        return MetricComparator.matches(metricValue, rule.getCompareOp(), rule.getThreshold());
    }

    /**
     * 构造写入 payload 的指标快照：触发值、阈值、运算符、时间窗、样本 ID。
     */
    protected Map<String, Object> buildPayload(WarnRule rule, long metricValue, LocalDateTime windowBegin,
                                              LocalDateTime windowEnd, String sampleKey, List<Long> sampleIds) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ruleCode", rule.getCode());
        payload.put("ruleType", rule.getRuleType());
        payload.put("metricKey", rule.getMetricKey());
        payload.put("metricValue", metricValue);
        payload.put("compareOp", MetricComparator.normalize(rule.getCompareOp()));
        payload.put("threshold", rule.getThreshold());
        payload.put("timeWindowHours", windowHours(rule));
        payload.put("windowBegin", DateUtils.format(windowBegin));
        payload.put("windowEnd", DateUtils.format(windowEnd));
        if (sampleKey != null && sampleIds != null && !sampleIds.isEmpty()) {
            payload.put(sampleKey, sampleIds);
        }
        return payload;
    }

    /** 把 SQL 聚合出的逗号分隔样本 ID 转成可序列化的 ArrayList */
    protected List<Long> parseSampleIds(String sampleIds) {
        List<Long> ids = new ArrayList<>();
        if (sampleIds == null || sampleIds.isBlank()) {
            return ids;
        }
        for (String part : sampleIds.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.valueOf(trimmed));
            } catch (NumberFormatException ignored) {
                // 聚合结果被 group_concat_max_len 截断时末尾可能出现半截数字，直接忽略这一项
            }
        }
        return ids;
    }

    /** 时间窗中文描述：24 的整数倍显示为「N天」，其余显示为「N小时」 */
    protected String windowText(WarnRule rule) {
        int hours = windowHours(rule);
        return hours >= 24 && hours % 24 == 0 ? (hours / 24) + "天" : hours + "小时";
    }

    /** 触发条件描述，例如 「ALARM_COUNT ≥ 5」 */
    protected String thresholdText(WarnRule rule) {
        return rule.getMetricKey() + " " + MetricComparator.describe(rule.getCompareOp(), rule.getThreshold());
    }

    /** 对地址等长文本做定长摘要，保证去重键长度可控且不引入分隔符 */
    protected String digest(String text) {
        return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8)).substring(0, 16);
    }

    protected String safe(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
