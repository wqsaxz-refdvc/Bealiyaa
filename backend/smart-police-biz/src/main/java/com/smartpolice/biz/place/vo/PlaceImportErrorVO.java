package com.smartpolice.biz.place.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 场所导入错误行明细。row 为 Excel 中的行号（表头为第 1 行）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlaceImportErrorVO {

    private int row;
    private String message;
}
