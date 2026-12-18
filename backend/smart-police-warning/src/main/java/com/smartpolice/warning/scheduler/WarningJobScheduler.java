package com.smartpolice.warning.scheduler;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.warning.engine.WarnRuleCache;
import com.smartpolice.warning.entity.WarnRule;
import com.smartpolice.warning.mapper.WarnRuleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.CronExpression;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.text.ParseException;
import java.util.List;
import java.util.TimeZone;

/**
 * 预警 Quartz 调度器管理。
 *
 * <p>调度器使用 RAMJobStore（Quartz 默认内存存储），规则本身持久化在 MySQL 的 warn_rule 表：
 * 应用启动时从数据库加载全部启用规则注册 Job/Trigger；规则新增、修改、启停、删除时通过
 * {@link #syncRule} / {@link #unscheduleRule} 动态重调度，不需要重启应用。</p>
 *
 * <p>除规则任务外，这里还注册两个内部任务：SSE 连接心跳（每 30 秒）与场所近 30 天警情数重算（每日 00:30）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WarningJobScheduler {

    /** Quartz 分组名 */
    private static final String GROUP = "WARNING";
    /** JobDataMap 中规则 ID 的键 */
    public static final String JOB_DATA_RULE_ID = "ruleId";

    private static final String HEARTBEAT_JOB = "SSE_HEARTBEAT";
    private static final String HEARTBEAT_TRIGGER = "SSE_HEARTBEAT_TRIGGER";
    private static final int HEARTBEAT_INTERVAL_SECONDS = 30;

    private static final String PLACE_STAT_JOB = "PLACE_ALARM_COUNT";
    private static final String PLACE_STAT_TRIGGER = "PLACE_ALARM_COUNT_TRIGGER";
    /** 每日 00:30 执行一次 */
    private static final String PLACE_STAT_CRON = "0 30 0 * * ?";

    /** Cron 按北京时间解释，避免部署机器时区不同导致触发时间漂移 */
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Shanghai");

    private final Scheduler scheduler;
    private final WarnRuleMapper ruleMapper;
    private final WarnRuleCache ruleCache;

    /**
     * 应用就绪后初始化调度：注册内部任务 + 加载全部启用规则注册 Job/Trigger。
     * 单条规则 Cron 非法只跳过该规则并打印错误，不影响应用启动。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        try {
            scheduleInternalJobs();
            // 启动后清理一次规则缓存，避免沿用上次进程遗留的旧规则配置
            ruleCache.evict();
            List<WarnRule> rules = ruleMapper.selectList(Wrappers.<WarnRule>lambdaQuery()
                    .eq(WarnRule::getIsEnabled, 1)
                    .orderByAsc(WarnRule::getSortOrder)
                    .orderByAsc(WarnRule::getId));
            int scheduled = 0;
            for (WarnRule rule : rules) {
                try {
                    syncRule(rule);
                    scheduled++;
                } catch (Exception e) {
                    log.error("预警规则[{}]注册调度失败，已跳过该规则: {}", rule.getCode(), e.getMessage());
                }
            }
            log.info("预警调度初始化完成：已注册规则 {} 条，SSE 心跳与每日场所警情重算任务已启动", scheduled);
        } catch (Exception e) {
            log.error("预警调度初始化失败", e);
        }
    }

    /**
     * 同步单条规则的调度：
     * 启用 -> 不存在则新建 Job + CronTrigger，已存在则 reschedule Trigger；
     * 停用 -> 删除 Job 及其 Trigger。
     *
     * @throws ServiceException Cron 非法或调度器异常时抛出，调用方（规则保存接口）据此回滚事务
     */
    public void syncRule(WarnRule rule) {
        if (rule == null || rule.getId() == null) {
            return;
        }
        if (rule.getIsEnabled() == null || rule.getIsEnabled() != 1) {
            unscheduleRule(rule.getId());
            return;
        }
        validateCron(rule.getCron());
        JobKey jobKey = ruleJobKey(rule.getId());
        TriggerKey triggerKey = ruleTriggerKey(rule.getId());
        CronTrigger trigger = buildRuleTrigger(triggerKey, jobKey, rule.getCron());
        try {
            if (!scheduler.checkExists(jobKey)) {
                JobDetail jobDetail = JobBuilder.newJob(WarningScanJob.class)
                        .withIdentity(jobKey)
                        .withDescription("预警规则扫描:" + rule.getCode())
                        .usingJobData(JOB_DATA_RULE_ID, rule.getId())
                        .build();
                scheduler.scheduleJob(jobDetail, trigger);
                log.info("预警规则[{}]已注册调度 cron={}", rule.getCode(), rule.getCron());
            } else if (scheduler.checkExists(triggerKey)) {
                // 规则修改（Cron / 阈值 / 启停）只替换 Trigger，JobDetail 无需重建
                scheduler.rescheduleJob(triggerKey, trigger);
                log.info("预警规则[{}]已重调度 cron={}", rule.getCode(), rule.getCron());
            } else {
                scheduler.scheduleJob(trigger);
                log.info("预警规则[{}]已补充注册 Trigger cron={}", rule.getCode(), rule.getCron());
            }
        } catch (SchedulerException e) {
            log.error("预警规则[{}]调度同步失败", rule.getCode(), e);
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "预警规则调度失败: " + e.getMessage());
        }
    }

    /**
     * 移除单条规则的调度（规则停用或删除时调用）。deleteJob 会同时删除其下的 Trigger。
     */
    public void unscheduleRule(Long ruleId) {
        if (ruleId == null) {
            return;
        }
        try {
            JobKey jobKey = ruleJobKey(ruleId);
            if (scheduler.checkExists(jobKey)) {
                scheduler.deleteJob(jobKey);
                log.info("预警规则[{}]调度已移除", ruleId);
            }
        } catch (SchedulerException e) {
            log.error("移除预警规则[{}]调度失败", ruleId, e);
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "移除预警调度失败: " + e.getMessage());
        }
    }

    /**
     * 校验 Quartz Cron 表达式。非法时抛出带原因的 400 业务异常，而不是等 Quartz 内部抛运行时异常。
     */
    public void validateCron(String cron) {
        if (!StringUtils.hasText(cron)) {
            throw ServiceException.badRequest("Cron 表达式不能为空");
        }
        String expression = cron.trim();
        try {
            new CronExpression(expression);
        } catch (ParseException e) {
            throw ServiceException.badRequest("Cron 表达式不合法：" + expression + "（" + e.getMessage()
                    + "），请使用 Quartz 6 位（秒 分 时 日 月 周）或 7 位格式，例如 0 0/10 * * * ?");
        }
    }

    private void scheduleInternalJobs() throws SchedulerException {
        JobKey heartbeatJobKey = JobKey.jobKey(HEARTBEAT_JOB, GROUP);
        if (!scheduler.checkExists(heartbeatJobKey)) {
            JobDetail jobDetail = JobBuilder.newJob(SseHeartbeatJob.class)
                    .withIdentity(heartbeatJobKey)
                    .withDescription("SSE 连接心跳（每 30 秒）")
                    .build();
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(HEARTBEAT_TRIGGER, GROUP)
                    .forJob(heartbeatJobKey)
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withIntervalInSeconds(HEARTBEAT_INTERVAL_SECONDS)
                            .repeatForever()
                            // 暂停/拥塞恢复后不补发历史心跳，直接按当前时间继续
                            .withMisfireHandlingInstructionIgnoreMisfires())
                    .build();
            scheduler.scheduleJob(jobDetail, trigger);
        }

        JobKey statJobKey = JobKey.jobKey(PLACE_STAT_JOB, GROUP);
        if (!scheduler.checkExists(statJobKey)) {
            JobDetail jobDetail = JobBuilder.newJob(PlaceAlarmCountJob.class)
                    .withIdentity(statJobKey)
                    .withDescription("每日 00:30 重算场所近 30 天警情数")
                    .build();
            CronTrigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(PLACE_STAT_TRIGGER, GROUP)
                    .forJob(statJobKey)
                    .withSchedule(CronScheduleBuilder.cronSchedule(PLACE_STAT_CRON)
                            .inTimeZone(ZONE)
                            // 停机错过执行时间后不补跑，等下一个 00:30 即可（重算本身是幂等的）
                            .withMisfireHandlingInstructionDoNothing())
                    .build();
            scheduler.scheduleJob(jobDetail, trigger);
        }
    }

    private CronTrigger buildRuleTrigger(TriggerKey triggerKey, JobKey jobKey, String cron) {
        return TriggerBuilder.newTrigger()
                .withIdentity(triggerKey)
                .forJob(jobKey)
                .withSchedule(CronScheduleBuilder.cronSchedule(cron.trim())
                        .inTimeZone(ZONE)
                        .withMisfireHandlingInstructionDoNothing())
                .build();
    }

    private JobKey ruleJobKey(Long ruleId) {
        return JobKey.jobKey("WARN_RULE_" + ruleId, GROUP);
    }

    private TriggerKey ruleTriggerKey(Long ruleId) {
        return TriggerKey.triggerKey("WARN_RULE_TRIGGER_" + ruleId, GROUP);
    }
}
