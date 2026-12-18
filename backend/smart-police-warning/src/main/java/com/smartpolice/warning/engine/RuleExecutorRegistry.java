package com.smartpolice.warning.engine;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 规则执行器注册表。
 *
 * <p>Spring 注入所有 {@link RuleExecutor} 实现后，这里按 {@link RuleExecutor#ruleType()} 重新建立
 * 「规则类型 -> 执行器」的 Map（Spring 原生注入 {@code Map<String, RuleExecutor>} 时 key 是 Bean 名称，
 * 不是规则类型）。启动时若发现两个执行器声明了同一规则类型会直接失败，把配置错误暴露在启动阶段。</p>
 */
@Component
public class RuleExecutorRegistry {

    private final Map<String, RuleExecutor> executorMap;

    public RuleExecutorRegistry(List<RuleExecutor> executors) {
        Map<String, RuleExecutor> map = new LinkedHashMap<>();
        for (RuleExecutor executor : executors) {
            RuleExecutor previous = map.putIfAbsent(executor.ruleType(), executor);
            if (previous != null) {
                throw new IllegalStateException("存在重复的规则执行器类型: " + executor.ruleType()
                        + "（" + previous.getClass().getSimpleName() + " / " + executor.getClass().getSimpleName() + "）");
            }
        }
        this.executorMap = Collections.unmodifiableMap(map);
    }

    /** 按规则类型获取执行器，未知类型返回 null */
    public RuleExecutor get(String ruleType) {
        return ruleType == null ? null : executorMap.get(ruleType);
    }

    public boolean supports(String ruleType) {
        return ruleType != null && executorMap.containsKey(ruleType);
    }

    /** 当前已注册的全部规则类型（按注册顺序） */
    public Set<String> supportedTypes() {
        return executorMap.keySet();
    }
}
