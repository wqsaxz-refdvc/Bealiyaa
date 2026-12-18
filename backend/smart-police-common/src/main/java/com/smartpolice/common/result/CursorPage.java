package com.smartpolice.common.result;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 游标分页响应体。
 *
 * <p>传统的 offset 分页在深页码时需要扫描并丢弃大量行（LIMIT 1000000, 20）；
 * 游标分页以「上一页最后一条的排序键」为起点继续向后查，代价与页码无关，
 * 适合百万级数据的列表、导出和「加载更多」场景。</p>
 */
@Data
public class CursorPage<T> implements Serializable {

    private List<T> records;

    /** 下一页的游标：上一页最后一条的排序时间 */
    private LocalDateTime nextLastTime;

    /** 下一页的游标：上一页最后一条的 ID（同时间戳下用于稳定排序） */
    private Long nextLastId;

    private boolean hasNext;

    public static <T> CursorPage<T> of(List<T> records, LocalDateTime nextLastTime, Long nextLastId, boolean hasNext) {
        CursorPage<T> page = new CursorPage<>();
        page.setRecords(records);
        page.setNextLastTime(nextLastTime);
        page.setNextLastId(nextLastId);
        page.setHasNext(hasNext);
        return page;
    }
}
