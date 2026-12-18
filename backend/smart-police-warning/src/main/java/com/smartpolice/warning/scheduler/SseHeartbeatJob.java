package com.smartpolice.warning.scheduler;

import com.smartpolice.warning.notify.SseNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/**
 * SSE 连接心跳任务：每 30 秒向所有在线连接发送 heartbeat 事件，并清理已断开/异常的连接。
 *
 * <p>项目没有开启 Spring 的 {@code @EnableScheduling}，心跳复用 Quartz 的 RAMJobStore 调度，
 * 不额外引入线程池与开关配置，生命周期与规则任务保持一致。</p>
 */
@Slf4j
@DisallowConcurrentExecution
public class SseHeartbeatJob extends QuartzJobBean {

    @Autowired
    private SseNotificationService sseNotificationService;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        try {
            sseNotificationService.heartbeat();
        } catch (Exception e) {
            log.warn("SSE 心跳任务执行异常: {}", e.getMessage());
        }
    }
}
