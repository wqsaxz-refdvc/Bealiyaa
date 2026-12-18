package com.smartpolice.biz.person.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

/**
 * 人员导出 Excel 行。
 * <p>Excel 不走 Jackson 序列化器，因此敏感字段在组装行数据时已用 MaskUtils 脱敏，
 * 字典编码也已按 SysDictService 翻译成中文名，这里直接按字符串写出。</p>
 */
@Data
@ColumnWidth(18)
public class PersonExportRow {

    @ExcelProperty("人员编号")
    private String code;

    @ExcelProperty("姓名")
    private String name;

    @ExcelProperty("性别")
    private String gender;

    @ExcelProperty("身份证号")
    private String idNumber;

    @ExcelProperty("联系电话")
    private String phone;

    @ExcelProperty("人员类别")
    private String personType;

    @ExcelProperty("住址")
    private String address;

    @ExcelProperty("风险等级")
    private String riskLevel;

    @ExcelProperty("管辖部门")
    private String deptName;

    @ExcelProperty("创建时间")
    private String createTime;

    @ExcelProperty("备注")
    private String remark;
}
