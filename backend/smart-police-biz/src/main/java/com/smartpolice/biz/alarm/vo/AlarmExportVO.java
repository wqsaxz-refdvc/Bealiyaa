package com.smartpolice.biz.alarm.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 警情导出 Excel 行。
 * <p>字典字段与时间字段在服务端翻译为中文/格式化文本，电话按 PHONE 规则脱敏。</p>
 */
@Data
public class AlarmExportVO {

    @ExcelProperty("警情编号")
    private String code;

    @ExcelProperty("标题")
    private String title;

    @ExcelProperty("警情类型")
    private String alarmTypeName;

    @ExcelProperty("报警时间")
    private String alarmTimeText;

    @ExcelProperty("关联场所")
    private String placeName;

    @ExcelProperty("发生地点")
    private String address;

    @ExcelProperty("报警人")
    private String reporter;

    @ExcelProperty("报警人电话")
    private String reporterPhone;

    @ExcelProperty("警情来源")
    private String sourceName;

    @ExcelProperty("紧急程度")
    private String levelName;

    @ExcelProperty("处置状态")
    private String statusName;

    @ExcelProperty("接警单位")
    private String deptName;

    @ExcelProperty("处警人")
    private String handleUserName;

    @ExcelProperty("处警时间")
    private String handleTimeText;

    @ExcelProperty("处置结果")
    private String handleResult;

    @ExcelProperty("结案时间")
    private String closeTimeText;

    @ExcelProperty("创建人")
    private String createBy;

    @ExcelProperty("创建时间")
    private String createTimeText;

    @ExcelProperty("备注")
    private String remark;
}
