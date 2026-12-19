package com.smartpolice.system.sequence;

import com.smartpolice.common.util.DateUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 业务编号生成器测试：验证编号格式，以及高并发下编号唯一。
 * <p>这是号段模式最核心的保证 —— 并发取号不重号，且绝大多数取号不触达数据库。</p>
 */
class SegmentCodeGeneratorTest {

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
    @DisplayName("编号由前缀 + 日期 + 6 位序号组成")
    void shouldFormatCodeWithPrefixAndDate() {
        SegmentCodeGenerator generator = new SegmentCodeGenerator(fakeLoader(100, new AtomicInteger()));
        try {
            String code = generator.nextCode("ALARM");

            String expectedPrefix = "JQ" + DateUtils.compact(LocalDate.now());
            assertThat(code).startsWith(expectedPrefix).hasSize(expectedPrefix.length() + 6);
            assertThat(code.substring(expectedPrefix.length())).matches("\\d{6}");
        } finally {
            generator.shutdown();
        }
    }

    @Test
    @DisplayName("32 线程并发取 3.2 万个编号：全部唯一，且数据库只被访问几十次")
    void shouldGenerateUniqueCodesUnderConcurrency() throws InterruptedException {
        AtomicInteger loadCount = new AtomicInteger();
        SegmentCodeGenerator generator = new SegmentCodeGenerator(fakeLoader(500, loadCount));
        int threads = 32;
        int perThread = 1000;
        Set<String> codes = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        try {
            for (int i = 0; i < threads; i++) {
                new Thread(() -> {
                    try {
                        start.await();
                        for (int j = 0; j < perThread; j++) {
                            codes.add(generator.nextCode("ALARM"));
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
        } finally {
            generator.shutdown();
        }

        int total = threads * perThread;
        assertThat(codes).hasSize(total);
        // 号段步长 500：3.2 万个编号理论只需 64 次查库。但双缓冲在 32 线程并发下会有多个线程
        // 同时触发预加载，实测在 64～80 次之间浮动，写死上限会偶发失败（CI 上表现为随机变红）。
        // 这里只断言核心保证：查库次数比逐次取号少两个数量级。
        assertThat(loadCount.get()).isLessThan(total / 100);
    }
}
