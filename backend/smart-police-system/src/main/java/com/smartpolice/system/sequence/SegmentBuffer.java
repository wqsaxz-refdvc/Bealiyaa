package com.smartpolice.system.sequence;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 号段缓冲区（双 Buffer）。
 *
 * <p>当前号段消耗到 {@link #PRELOAD_PERCENT}% 时，后台线程提前把下一个号段取到内存，
 * 这样号段切换时不需要同步访问数据库，取号延迟稳定在微秒级。
 * 只有当预加载失败、两个号段都耗尽时，才会退化为同步取号。</p>
 */
@Slf4j
public class SegmentBuffer {

    /** 当前号段使用率达到该百分比时触发预加载 */
    private static final int PRELOAD_PERCENT = 20;

    private final String bizType;
    private final SegmentLoader loader;
    private final Executor preloadExecutor;
    private final Object lock = new Object();
    private final AtomicBoolean preloading = new AtomicBoolean(false);

    private volatile Segment current;
    private volatile Segment next;
    private volatile String prefix;

    public SegmentBuffer(String bizType, SegmentLoader loader, Executor preloadExecutor) {
        this.bizType = bizType;
        this.loader = loader;
        this.preloadExecutor = preloadExecutor;
        this.prefix = bizType;
    }

    public String getPrefix() {
        return prefix;
    }

    public long next() {
        while (true) {
            Segment segment = current;
            if (segment != null) {
                long value = segment.next();
                if (value != -1) {
                    tryPreload(segment);
                    return value;
                }
            }
            synchronized (lock) {
                if (current != segment) {
                    // 其他线程已经完成切换，重新读取
                    continue;
                }
                Segment ready = next;
                next = null;
                if (ready == null) {
                    ready = loader.load(bizType);
                }
                current = ready;
                prefix = ready.getPrefix();
                preloading.set(false);
            }
        }
    }

    private void tryPreload(Segment segment) {
        if (next != null || !segment.usedPercent(PRELOAD_PERCENT)) {
            return;
        }
        if (!preloading.compareAndSet(false, true)) {
            return;
        }
        preloadExecutor.execute(() -> {
            try {
                Segment loaded = loader.load(bizType);
                next = loaded;
                prefix = loaded.getPrefix();
            } catch (Exception e) {
                preloading.set(false);
                log.error("号段预加载失败，将在耗尽后同步取号: bizType={}", bizType, e);
            }
        });
    }
}
