package com.smartpolice.system.sequence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 双 Buffer 号段缓冲区测试。
 * <p>用假的 SegmentLoader 隔离数据库，验证三件事：
 * 号段切换不丢号不重号、预加载确实被触发、预加载失败时退化为同步取号。</p>
 */
class SegmentBufferTest {

    /** 同步执行器：让预加载在当前线程内完成，测试结果可预期 */
    private static final Executor SYNC_EXECUTOR = Runnable::run;

    private SegmentLoader fakeLoader(int step, AtomicInteger loadCount) {
        SegmentLoader loader = mock(SegmentLoader.class);
        AtomicLong cursor = new AtomicLong(1);
        when(loader.load(anyString())).thenAnswer(invocation -> {
            loadCount.incrementAndGet();
            long start = cursor.get();
            long end = start + step - 1;
            cursor.set(end + 1);
            return new Segment("JQ", start, end);
        });
        return loader;
    }

    @Test
    @DisplayName("跨号段连续取号，编号连续且唯一")
    void shouldContinueAcrossSegments() {
        AtomicInteger loadCount = new AtomicInteger();
        SegmentBuffer buffer = new SegmentBuffer("ALARM", fakeLoader(10, loadCount), SYNC_EXECUTOR);

        List<Long> values = new ArrayList<>();
        for (int i = 0; i < 35; i++) {
            values.add(buffer.next());
        }

        assertThat(values).containsExactlyElementsOf(
                java.util.stream.LongStream.rangeClosed(1, 35).boxed().toList());
        assertThat(buffer.getPrefix()).isEqualTo("JQ");
        assertThat(loadCount.get()).isGreaterThanOrEqualTo(4);
    }

    @Test
    @DisplayName("当前号段消耗到 20% 时触发预加载，切换时不再同步查库")
    void shouldPreloadNextSegment() {
        AtomicInteger loadCount = new AtomicInteger();
        SegmentBuffer buffer = new SegmentBuffer("ALARM", fakeLoader(100, loadCount), SYNC_EXECUTOR);

        // 第一次取号同步建当前号段，消耗到 20% 时预取下一段
        for (int i = 0; i < 25; i++) {
            buffer.next();
        }
        assertThat(loadCount.get()).isEqualTo(2);

        // 把当前号段（1..100）用完：耗尽时切换到已预取的号段，不应再查库
        for (int i = 25; i < 100; i++) {
            buffer.next();
        }
        assertThat(loadCount.get()).isEqualTo(2);

        // 切换后继续取号，第二个号段消耗到 20% 时再次预取第三段
        for (int i = 0; i < 25; i++) {
            buffer.next();
        }
        assertThat(loadCount.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("预加载失败时退化为同步取号，不阻塞业务")
    void shouldFallbackToSyncLoadWhenPreloadFails() {
        SegmentLoader loader = mock(SegmentLoader.class);
        AtomicInteger calls = new AtomicInteger();
        when(loader.load(anyString())).thenAnswer(invocation -> {
            if (calls.incrementAndGet() == 2) {
                throw new IllegalStateException("模拟数据库抖动");
            }
            long start = (calls.get() - 1) * 10L + 1;
            return new Segment("JQ", start, start + 9);
        });
        SegmentBuffer buffer = new SegmentBuffer("ALARM", loader, SYNC_EXECUTOR);

        List<Long> values = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            values.add(buffer.next());
        }

        assertThat(values).doesNotContain(-1L);
        assertThat(new HashSet<>(values)).hasSize(25);
    }

    @Test
    @DisplayName("数据库持续不可用时抛出异常，由上层决定是否降级")
    void shouldPropagateWhenLoaderAlwaysFails() {
        SegmentLoader loader = mock(SegmentLoader.class);
        when(loader.load(anyString())).thenThrow(new IllegalStateException("数据库不可用"));
        SegmentBuffer buffer = new SegmentBuffer("ALARM", loader, SYNC_EXECUTOR);

        assertThatThrownBy(buffer::next).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("多线程并发取号不重复")
    void shouldNotDuplicateUnderConcurrency() throws InterruptedException {
        AtomicInteger loadCount = new AtomicInteger();
        SegmentBuffer buffer = new SegmentBuffer("ALARM", fakeLoader(50, loadCount), SYNC_EXECUTOR);
        int threads = 16;
        int perThread = 200;
        Set<Long> values = java.util.Collections.synchronizedSet(new HashSet<>());
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    for (int j = 0; j < perThread; j++) {
                        values.add(buffer.next());
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        done.await();

        assertThat(values).hasSize(threads * perThread);
        assertThat(values).doesNotContain(-1L);
    }
}
