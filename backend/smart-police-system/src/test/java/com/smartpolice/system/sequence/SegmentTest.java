package com.smartpolice.system.sequence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 单个号段的取号与耗尽判断。
 */
class SegmentTest {

    @Test
    @DisplayName("按顺序取号，耗尽后返回 -1")
    void shouldReturnMinusOneWhenExhausted() {
        Segment segment = new Segment("JQ", 1, 3);

        assertThat(segment.next()).isEqualTo(1);
        assertThat(segment.next()).isEqualTo(2);
        assertThat(segment.next()).isEqualTo(3);
        assertThat(segment.next()).isEqualTo(-1);
        assertThat(segment.next()).isEqualTo(-1);
    }

    @Test
    @DisplayName("使用率达到阈值时返回 true，用于触发预加载")
    void shouldReportUsedPercent() {
        Segment segment = new Segment("JQ", 1, 10);

        assertThat(segment.usedPercent(20)).isFalse();
        segment.next();
        segment.next();
        assertThat(segment.usedPercent(20)).isTrue();
        assertThat(segment.usedPercent(21)).isFalse();
    }

    @Test
    @DisplayName("并发取号不重复、不越界")
    void shouldNotDuplicateUnderConcurrency() throws InterruptedException {
        Segment segment = new Segment("JQ", 1, 1000);
        int threads = 8;
        int perThread = 100;
        java.util.concurrent.ConcurrentLinkedQueue<Long> values = new java.util.concurrent.ConcurrentLinkedQueue<>();
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    for (int j = 0; j < perThread; j++) {
                        values.add(segment.next());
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
        assertThat(new java.util.HashSet<>(values)).hasSize(threads * perThread);
        assertThat(values).allMatch(v -> v >= 1 && v <= 1000);
    }
}
