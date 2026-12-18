package com.smartpolice.warning.scheduler;

import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.warning.mapper.WarnPlaceStatMapper;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/**
 * 每日 00:30 重算场所近 30 天警情数的任务。
 *
 * <p>biz_place.alarm_count 是冗余计数：新增警情时 +1 会随窗口滑动逐渐偏大，因此每天凌晨全量重算一次。
 * 多实例部署时每个实例都会到点触发，通过 Redisson 锁保证同一时刻只有一个实例真正执行 UPDATE。</p>
 */
@Slf4j
@DisallowConcurrentExecution
public class PlaceAlarmCountJob extends QuartzJobBean {

    /** 独立于规则扫描的锁键，避免和规则扫描锁互相阻塞 */
    private static final String LOCK_KEY = RedisKeyConstants.LOCK_WARN_SCAN + "PLACE_ALARM_COUNT_SYNC";

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private WarnPlaceStatMapper placeStatMapper;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        RLock lock = redissonClient.getLock(LOCK_KEY);
        boolean locked;
        try {
            locked = lock.tryLock();
        } catch (Exception e) {
            log.warn("场所警情数重算获取分布式锁失败，跳过本次执行: {}", e.getMessage());
            return;
        }
        if (!locked) {
            log.info("场所警情数重算已由其他实例执行，本实例跳过");
            return;
        }
        try {
            long start = System.currentTimeMillis();
            int rows = placeStatMapper.refreshPlaceAlarmCount();
            log.info("场所近30天警情数重算完成 更新场所数={} 耗时={}ms", rows, System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.error("场所近30天警情数重算失败", e);
        } finally {
            try {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            } catch (Exception e) {
                log.warn("场所警情数重算释放分布式锁失败: {}", e.getMessage());
            }
        }
    }
}
