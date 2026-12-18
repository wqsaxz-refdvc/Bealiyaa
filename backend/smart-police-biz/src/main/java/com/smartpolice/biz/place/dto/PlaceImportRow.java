package com.smartpolice.biz.place.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 场所导入 Excel 行（按表头名称匹配列）。
 * <p>经纬度、是否重点关注等用字符串接收后在服务层逐行解析，便于把格式错误定位到具体行。</p>
 */
@Data
public class PlaceImportRow {

    @ExcelProperty("场所名称")
    private String name;

    @ExcelProperty("场所类别")
    private String placeType;

    @ExcelProperty("详细地址")
    private String address;

    @ExcelProperty("经度")
    private String longitude;

    @ExcelProperty("纬度")
    private String latitude;

    @ExcelProperty("负责人")
    private String manager;

    @ExcelProperty("联系电话")
    private String phone;

    @ExcelProperty("风险等级")
    private String riskLevel;

    @ExcelProperty("是否重点关注")
    private String isKey;

    @ExcelProperty("备注")
    private String remark;
}
