package com.smartpolice.analysis.service;

import com.smartpolice.analysis.mapper.AlarmDimStatMapper;
import com.smartpolice.common.constant.RedisKeyConstants;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * 警情维度汇总表的重算器。
 *
 * <p><b>为什么要预计算：</b>驾驶舱的总量、待处理、类型/状态/来源分布、部门排行都是
 * 「对 100 万行做精确聚合」，覆盖索引已经试过（V5/V6），要么覆盖不了，要么会劫持分组查询。
 * 只要还在扫 100 万行，MySQL 就下不去 1 秒；所以把 O(N) 的扫描挪到后台定时任务，
 * 前台只读几十行的汇总表。</p>
 *
 * <p><b>为什么保留数据范围维度：</b>汇总表按 部门 × 承办人 分组，
 * 数据权限拦截器追加的 a.dept_id / a.handle_user_id 条件照常生效，
 * 驾驶舱数字与各业务列表看到的数据范围仍然一致。</p>
 *
 * <p><b>多实例：</b>每个实例都会到点触发，靠 Redisson 锁保证同一时刻只有一个实例真正重算；
 * 拿不到锁直接跳过，等下一轮即可，重算本身是幂等的。</p>
 */
@Slf4j
@Service
public class AlarmDimStatRefresher {

    /** 独立于预警扫描与缓存重建的锁键，避免互相阻塞 */
    private static final String LOCK_KEY = RedisKeyConstants.LOCK_DASHBOARD + "ALARM_DIM_STAT";
    /** 等锁最长 5 秒：重算一次约 2.5 秒，等待足够覆盖其他实例的执行时间 */
    private static final long LOCK_WAIT_SECONDS = 5L;
    /** 锁租期 60 秒：持锁实例宕机后锁自动释放，防止死锁 */
    private static final long LOCK_LEASE_SECONDS = 60L;

    private final AlarmDimStatMapper mapper;
    private final RedissonClient redissonClient;
    private final TransactionTemplate transactionTemplate;

    public AlarmDimStatRefresher(AlarmDimStatMapper mapper,
                                 RedissonClient redissonClient,
                                 PlatformTransactionManager transactionManager) {
        this.mapper = mapper;
        this.redissonClient = redissonClient;
        // 用 TransactionTemplate 而不是 @Transactional：清空与写入必须同事务，
        // 而本类内部自调用不走代理，注解在自调用场景下不生效
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 全量重算一次。
     *
     * @return true 表示本实例完成了重算；false 表示被其他实例抢先或执行失败
     */
    public boolean refresh() {
        RLock lock = null;
        boolean locked;
        try {
            lock = redissonClient.getLock(LOCK_KEY);
            locked = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("警情维度汇总重算等待分布式锁被中断，跳过本次执行");
            return false;
        } catch (RuntimeException e) {
            log.warn("警情维度汇总重算获取分布式锁失败，跳过本次执行: {}", e.getMessage());
            return false;
        }
        if (!locked) {
            log.info("警情维度汇总已由其他实例重算，本实例跳过");
            return false;
        }
        try {
            long start = System.currentTimeMillis();
            // 批次时间取重算起始时刻：旧行全部满足 updated_at <= batchTime，会被整批清掉；
            // 新写入的行统一打上这个时间，selectUpdatedAt 读到的就是本批次的重算时刻
            LocalDateTime batchTime = LocalDateTime.now();
            Integer rows = transactionTemplate.execute(status -> {
                mapper.deleteBefore(batchTime);
                return mapper.insertFromAlarm(batchTime);
            });
            log.info("警情维度汇总重算完成 维度组合={} 耗时={}ms", rows, System.currentTimeMillis() - start);
            return true;
        } catch (Exception e) {
            // 重算失败时汇总表保持上一批数据（事务回滚），驾驶舱仍返回上一批数字而不是 0
            log.error("警情维度汇总重算失败，沿用上一批汇总结果", e);
            return false;
        } finally {
            releaseLock(lock);
        }
    }

    /**
     * 汇总表是否还没有任何重算结果。
     */
    public boolean isEmpty() {
        return mapper.selectUpdatedAt() == null;
    }

    private void releaseLock(RLock lock) {
        if (lock == null) {
            return;
        }
        try {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        } catch (RuntimeException e) {
            log.warn("警情维度汇总重算释放分布式锁失败，锁将在租期到期后自动释放: {}", e.getMessage());
        }
    }
}
