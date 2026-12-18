package com.smartpolice.system.sequence;

import com.smartpolice.common.util.DateUtils;
import com.smartpolice.system.service.CodeGenerator;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 基于号段模式的业务编号生成器。
 *
 * <p>与「每次取号查一次数据库」相比，号段模式把数据库访问次数降低为原来的 1/step；
 * 与雪花算法相比，编号可读、可追溯（带业务前缀和日期），适合需要人工核对编号的业务场景。</p>
 */
@Component
@RequiredArgsConstructor
public class SegmentCodeGenerator implements CodeGenerator {

    /** 编号中数字部分的宽度 */
    private static final int NUMBER_WIDTH = 6;

    private final SegmentLoader segmentLoader;
    private final Map<String, SegmentBuffer> buffers = new ConcurrentHashMap<>();
    private final ExecutorService preloadExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "segment-preload");
        thread.setDaemon(true);
        return thread;
    });

    @Override
    public String nextCode(String bizType) {
        SegmentBuffer buffer = buffers.computeIfAbsent(bizType,
                type -> new SegmentBuffer(type, segmentLoader, preloadExecutor));
        long value = buffer.next();
        return buffer.getPrefix()
                + DateUtils.compact(LocalDate.now())
                + String.format("%0" + NUMBER_WIDTH + "d", value);
    }

    @PreDestroy
    public void shutdown() {
        preloadExecutor.shutdown();
    }
}
