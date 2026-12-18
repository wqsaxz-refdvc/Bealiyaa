package com.smartpolice.analysis.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 趋势图数据点。
 * <p>date 的格式随统计粒度变化：按日为 yyyy-MM-dd、按周为 yyyy-Www（ISO 周）、按月为 yyyy-MM。
 * 没有数据的桶在服务层补 0，保证前端折线图横轴连续，不出现断点。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrendPointVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String date;
    private Long count;
}
