package com.smartpolice.analysis.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 统计缓存模板：Cache-Aside + Redisson 互斥锁 + TTL 随机抖动。
 *
 * <p><b>为什么需要它：</b>驾驶舱和报表都是多表聚合查询，计算成本远高于普通列表查询，
 * 但它们又是打开系统首页时最先被访问的接口，属于典型的「热点读」。</p>
 * <ul>
 *   <li><b>防雪崩：</b>写入缓存时在基础 TTL 上叠加 0~jitter 秒的随机值，
 *       避免同一批 key 在同一时刻集中失效把请求全部打到数据库。</li>
 *   <li><b>防击穿：</b>缓存失效时用 Redisson 分布式锁（key 由缓存 key 推导：
 *       cache:xxx → lock:xxx）只放行一个实例回源重建，其余请求在锁外等待后重读缓存（双重检查）。</li>
 *   <li><b>降级：</b>Redis/Redisson 不可用或等锁超时时直接查库返回结果，
 *       缓存是加速手段而不是可用性前提；写缓存失败也不影响本次响应。</li>
 * </ul>
 *
 * <p>约定：加载器返回的集合必须是 ArrayList 等可反序列化实现，不能是不可变集合，
 * 否则下次命中缓存反序列化会失败。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StatsCacheTemplate {

    /** 抢锁最长等待时间（秒）：统计查询是毫秒级，等待 3 秒足够覆盖同 key 的并发重建 */
    private static final long LOCK_WAIT_SECONDS = 3L;
    /** 锁租期（秒）：持锁实例宕机后锁自动释放，防止死锁 */
    private static final long LOCK_LEASE_SECONDS = 15L;
    private static final String CACHE_PREFIX = "cache:";
    private static final String LOCK_PREFIX = "lock:";
    private static final int SCAN_BATCH_SIZE = 200;

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonClient redissonClient;

    /**
     * 先读缓存，未命中则在分布式锁保护下回源加载并写回缓存。
     *
     * @param cacheKey       缓存键（必须已包含数据范围签名）
     * @param baseTtlSeconds 基础过期时间（秒）
     * @param jitterSeconds  TTL 随机抖动上限（秒）
     * @param type           缓存值类型，用于类型校验与安全强转
     * @param loader         回源加载器（通常是 Mapper 聚合查询 + 组装）
     */
    @SuppressWarnings("unchecked")
    public <T> T getOrLoad(String cacheKey, long baseTtlSeconds, long jitterSeconds,
                           Class<T> type, Supplier<T> loader) {
        Object cached = readCache(cacheKey);
        if (type.isInstance(cached)) {
            return (T) cached;
        }

        String lockKey = toLockKey(cacheKey);
        RLock lock;
        boolean locked;
        try {
            lock = redissonClient.getLock(lockKey);
            locked = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("等待统计缓存重建锁被中断，降级为直接查询: {}", cacheKey);
            return loader.get();
        } catch (RuntimeException e) {
            // 只有抢锁阶段的异常才降级；回源查询本身的异常继续向上抛出，由全局异常处理返回 500
            log.warn("统计缓存锁不可用，降级为直接查询: key={}, reason={}", cacheKey, e.getMessage());
            return loader.get();
        }

        try {
            if (locked) {
                // 双重检查：等锁期间可能已有并发请求完成重建，避免重复查库
                cached = readCache(cacheKey);
                if (type.isInstance(cached)) {
                    return (T) cached;
                }
                T value = loader.get();
                writeCache(cacheKey, value, baseTtlSeconds, jitterSeconds);
                return value;
            }
            // 未抢到锁：先再读一次缓存；仍未命中说明持锁实例可能已异常，直接查库降级保证请求成功
            cached = readCache(cacheKey);
            if (type.isInstance(cached)) {
                return (T) cached;
            }
            log.warn("统计缓存重建等待超时，降级为直接查询: {}", cacheKey);
            return loader.get();
        } finally {
            if (locked) {
                releaseLock(lock, lockKey);
            }
        }
    }

    /**
     * 按 Redis SCAN 模式批量清理缓存。
     * <p>用 SCAN 游标分批遍历而不是 KEYS 命令：KEYS 会阻塞单线程的 Redis，
     * 生产数据量大时可能拖垮整个实例；SCAN 每次只返回少量游标数据，对线上影响可控。</p>
     *
     * @param patterns 键匹配模式
     * @return 实际删除的键数量
     */
    public long clearByPatterns(String... patterns) {
        long removed = 0L;
        for (String pattern : patterns) {
            List<String> keys = new ArrayList<>();
            ScanOptions options = ScanOptions.scanOptions().match(pattern).count(SCAN_BATCH_SIZE).build();
            try (Cursor<String> cursor = redisTemplate.scan(options)) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }
            if (!keys.isEmpty()) {
                Long count = redisTemplate.delete(keys);
                removed += count == null ? 0L : count;
            }
        }
        return removed;
    }

    private Object readCache(String cacheKey) {
        try {
            return redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            // 这里必须捕获所有异常而不只是 DataAccessException：
            // 缓存结构与当前代码不兼容时抛的是序列化异常（RuntimeException），
            // 只捕获 DataAccessException 会让一条脏缓存把整个统计接口打成 500。
            // 降级的同时删除该键，避免后续请求反复踩同一个坑。
            log.warn("读取统计缓存失败，降级为直接查询并清除该键: key={}, reason={}", cacheKey, e.getMessage());
            try {
                redisTemplate.delete(cacheKey);
            } catch (Exception ignored) {
                // 删除失败不影响本次降级，键会随 TTL 自然过期
            }
            return null;
        }
    }

    private void writeCache(String cacheKey, Object value, long baseTtlSeconds, long jitterSeconds) {
        try {
            long jitter = jitterSeconds > 0 ? ThreadLocalRandom.current().nextLong(jitterSeconds + 1) : 0L;
            redisTemplate.opsForValue().set(cacheKey, value, Duration.ofSeconds(baseTtlSeconds + jitter));
        } catch (Exception e) {
            // 写缓存失败（Redis 不可用或序列化失败）不影响本次返回结果
            log.warn("写入统计缓存失败，本次结果仍正常返回: key={}, reason={}", cacheKey, e.getMessage());
        }
    }

    private void releaseLock(RLock lock, String lockKey) {
        try {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        } catch (RuntimeException e) {
            // 解锁失败不影响业务结果，锁会在租期到期后自动释放
            log.warn("释放统计缓存锁失败: key={}, reason={}", lockKey, e.getMessage());
        }
    }

    /** cache:{域}:... → lock:{域}:...，与 RedisKeyConstants.LOCK_DASHBOARD 的命名约定保持一致 */
    private String toLockKey(String cacheKey) {
        return cacheKey.startsWith(CACHE_PREFIX)
                ? LOCK_PREFIX + cacheKey.substring(CACHE_PREFIX.length())
                : LOCK_PREFIX + cacheKey;
    }
}
