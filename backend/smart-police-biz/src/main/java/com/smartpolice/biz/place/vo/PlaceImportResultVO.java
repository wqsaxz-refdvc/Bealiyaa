package com.smartpolice.biz.place.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 场所导入结果汇总。
 */
@Data
public class PlaceImportResultVO {

    private int total;
    private int successCount;
    private int failCount;
    private List<PlaceImportErrorVO> errors = new ArrayList<>();
}
