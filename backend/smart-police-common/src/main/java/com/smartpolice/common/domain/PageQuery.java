package com.smartpolice.common.domain;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 分页查询基类。
 * <p>单页条数设硬上限，避免一次请求拉取过多数据把内存打满。</p>
 */
@Data
public class PageQuery implements Serializable {

    /** 单页最大条数 */
    public static final int MAX_PAGE_SIZE = 200;

    @Min(value = 1, message = "页码最小为 1")
    private int pageNum = 1;

    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = MAX_PAGE_SIZE, message = "每页条数最大为 " + MAX_PAGE_SIZE)
    private int pageSize = 10;

    public <T> Page<T> toPage() {
        return new Page<>(pageNum, pageSize);
    }
}
