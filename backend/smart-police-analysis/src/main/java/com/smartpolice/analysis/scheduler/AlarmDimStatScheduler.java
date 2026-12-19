package com.smartpolice.analysis.scheduler;

import com.smartpolice.analysis.service.AlarmDimStatRefresher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DateBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 警情维度汇总任务的注册与启动补算。
 *
 * <p>应用就绪后先同步重算一次，再注册每 2 分钟一次的定时任务。
 * 启动补算不能省：汇总表为空时驾驶舱会读到 0，而这个结果会被写进 3 分钟的 Redis 缓存。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlarmDimStatScheduler {

    /** Quartz 分组名，与预警模块的 WARNING 分组隔离 */
    private static final String GROUP = "ANALYSIS";
    private static final String JOB_NAME = "ALARM_DIM_STAT";
    private static final String TRIGGER_NAME = "ALARM_DIM_STAT_TRIGGER";
    /** 重算间隔（分钟）：与驾驶舱 3 分钟缓存同量级，不引入新的数据滞后量级 */
    private static final int INTERVAL_MINUTES = 2;

    private final Scheduler scheduler;
    private final AlarmDimStatRefresher refresher;

    @EventListener(ApplicationReadyEvent.class)
    public void init() {
        if (!refresher.refresh()) {
            log.warn("启动时警情维度汇总未由本实例重算（可能由其他实例完成），首次驾驶舱请求会按需补算");
        }
        try {
            JobKey jobKey = JobKey.jobKey(JOB_NAME, GROUP);
            if (scheduler.checkExists(jobKey)) {
                return;
            }
            JobDetail jobDetail = JobBuilder.newJob(AlarmDimStatJob.class)
                    .withIdentity(jobKey)
                    .withDescription("每 " + INTERVAL_MINUTES + " 分钟重算警情维度汇总表")
                    .build();
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(TRIGGER_NAME, GROUP)
                    .forJob(jobKey)
                    // 启动时已经同步重算过，触发器从下一个周期开始，避免紧接着重复算一遍
                    .startAt(DateBuilder.futureDate(INTERVAL_MINUTES, DateBuilder.IntervalUnit.MINUTE))
                    .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                            .withIntervalInMinutes(INTERVAL_MINUTES)
                            .repeatForever()
                            // 停机期间错过的周期不补跑，恢复后按当前时间继续（重算本身幂等）
                            .withMisfireHandlingInstructionNextWithRemainingCount())
                    .build();
            scheduler.scheduleJob(jobDetail, trigger);
            log.info("警情维度汇总任务已注册：每 {} 分钟重算一次", INTERVAL_MINUTES);
        } catch (SchedulerException e) {
            log.error("警情维度汇总任务注册失败", e);
        }
    }
}
