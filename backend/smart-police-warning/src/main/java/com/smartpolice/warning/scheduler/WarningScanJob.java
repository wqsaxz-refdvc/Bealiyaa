package com.smartpolice.warning.scheduler;

import com.smartpolice.warning.engine.WarningEngine;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/**
 * 单条预警规则的扫描任务。
 *
 * <p>每条启用的规则在 Quartz 中对应一个 JobDetail + CronTrigger，jobDataMap 中携带 {@code ruleId}。
 * 多实例之间的互斥由引擎内部的 Redisson 分布式锁保证；这里的 {@link DisallowConcurrentExecution}
 * 只是单实例内的额外保护，避免同一条规则上一次扫描未结束时下一次触发又进入（RAMJobStore 下并发度很低，
 * 但规则配置了极密集的 Cron 或单次扫描很慢时仍可能发生）。</p>
 */
@Slf4j
@DisallowConcurrentExecution
public class WarningScanJob extends QuartzJobBean {

    /** Quartz 负责实例化 Job，依赖由 SpringBeanJobFactory 注入 */
    @Autowired
    private WarningEngine warningEngine;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        long ruleId = context.getMergedJobDataMap().getLongValue("ruleId");
        try {
            warningEngine.scanRule(ruleId);
        } catch (Exception e) {
            // 打印完整的调度上下文信息，便于定位是哪条规则、哪个 Trigger 失败
            log.error("预警规则[{}]定时扫描任务异常 trigger={}", ruleId, context.getTrigger().getKey(), e);
        }
    }
}
