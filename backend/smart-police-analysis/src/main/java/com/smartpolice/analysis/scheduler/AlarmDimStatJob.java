package com.smartpolice.analysis.scheduler;

import com.smartpolice.analysis.service.AlarmDimStatRefresher;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/**
 * 每 2 分钟重算警情维度汇总表的 Quartz 任务。
 *
 * <p>项目没有开启 Spring 的 {@code @EnableScheduling}，定时任务统一走 Quartz；
 * 与 {@code PlaceAlarmCountJob} 一样，重算逻辑与锁都在 Refresher 里，任务本身只负责触发。</p>
 */
@Slf4j
@DisallowConcurrentExecution
public class AlarmDimStatJob extends QuartzJobBean {

    @Autowired
    private AlarmDimStatRefresher refresher;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        refresher.refresh();
    }
}
