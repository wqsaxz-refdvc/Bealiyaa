package com.smartpolice.warning.engine;

import com.smartpolice.warning.entity.WarnRule;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 预警规则执行器（策略接口）。
 *
 * <p>每种 {@code rule_type} 对应一个 Spring Bean 实现，由 {@link RuleExecutorRegistry} 自动收集成
 * 「规则类型 -> 执行器」的映射。执行器只负责「按规则参数统计并判断阈值，产出候选预警」，
 * 分布式锁、去重、落库、流水、推送等横切逻辑统一由 {@link WarningEngine} 处理。</p>
 *
 * <p>新增一种规则类型只需：实现本接口并标注 {@code @Component}，无需改动引擎与调度代码。</p>
 */
public interface RuleExecutor {

    /**
     * 规则类型，与 {@code warn_rule.rule_type} 的取值一一对应。
     */
    String ruleType();

    /**
     * 执行规则扫描。
     *
     * @param rule 规则配置（含指标键、比较运算符、阈值、时间窗、作用范围）
     * @param now  本次扫描的基准时间，统计区间为 {@code [now - timeWindowHours, now)}
     * @return 命中阈值的候选预警列表（未去重、未落库），没有命中时返回空列表
     */
    List<WarningCandidate> execute(WarnRule rule, LocalDateTime now);
}
