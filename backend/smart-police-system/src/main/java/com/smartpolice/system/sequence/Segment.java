package com.smartpolice.system.sequence;

import lombok.Getter;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 一个号段：[start, end] 闭区间内的编号只能被当前实例使用。
 */
@Getter
public class Segment {

    private final String prefix;
    private final long start;
    private final long end;
    private final AtomicLong cursor;

    public Segment(String prefix, long start, long end) {
        this.prefix = prefix;
        this.start = start;
        this.end = end;
        this.cursor = new AtomicLong(start);
    }

    /**
     * 取下一个编号。
     *
     * @return 编号；号段耗尽时返回 -1
     */
    public long next() {
        long value = cursor.getAndIncrement();
        return value <= end ? value : -1;
    }

    /**
     * 已使用比例是否达到指定百分比。
     */
    public boolean usedPercent(int percent) {
        long total = end - start + 1;
        long used = cursor.get() - start;
        return used * 100 >= total * percent;
    }
}
