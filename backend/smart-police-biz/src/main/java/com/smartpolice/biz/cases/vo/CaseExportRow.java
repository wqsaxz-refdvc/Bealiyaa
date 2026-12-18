package com.smartpolice.biz.cases.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.smartpolice.biz.cases.entity.Case;
import com.smartpolice.common.util.DateUtils;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 案件导出行。字典编码在服务端翻译为中文名后写出。
 */
@Data
public class CaseExportRow {

    @ExcelProperty("案件编号")
    @ColumnWidth(18)
    private String code;

    @ExcelProperty("案件名称")
    @ColumnWidth(28)
    private String name;

    @ExcelProperty("案件类型")
    @ColumnWidth(12)
    private String caseType;

    @ExcelProperty("立案时间")
    @ColumnWidth(20)
    private String filingTime;

    @ExcelProperty("案件状态")
    @ColumnWidth(12)
    private String status;

    @ExcelProperty("来源警情编号")
    @ColumnWidth(18)
    private String alarmCode;

    @ExcelProperty("案发场所")
    @ColumnWidth(20)
    private String placeName;

    @ExcelProperty("办案部门")
    @ColumnWidth(18)
    private String deptName;

    @ExcelProperty("承办民警")
    @ColumnWidth(12)
    private String officerName;

    @ExcelProperty("涉案金额(元)")
    @ColumnWidth(14)
    private BigDecimal amount;

    @ExcelProperty("结案时间")
    @ColumnWidth(20)
    private String closeTime;

    @ExcelProperty("案情描述")
    @ColumnWidth(40)
    private String description;

    @ExcelProperty("创建时间")
    @ColumnWidth(20)
    private String createTime;

    public static CaseExportRow from(Case entity, Map<String, String> caseTypeNames, Map<String, String> statusNames) {
        CaseExportRow row = new CaseExportRow();
        row.setCode(entity.getCode());
        row.setName(entity.getName());
        row.setCaseType(translate(caseTypeNames, entity.getCaseType()));
        row.setFilingTime(entity.getFilingTime() == null ? null : DateUtils.DATE_TIME.format(entity.getFilingTime()));
        row.setStatus(translate(statusNames, entity.getStatus()));
        row.setAlarmCode(entity.getAlarmCode());
        row.setPlaceName(entity.getPlaceName());
        row.setDeptName(entity.getDeptName());
        row.setOfficerName(entity.getOfficerName());
        row.setAmount(entity.getAmount());
        row.setCloseTime(entity.getCloseTime() == null ? null : DateUtils.DATE_TIME.format(entity.getCloseTime()));
        row.setDescription(entity.getDescription());
        row.setCreateTime(entity.getCreateTime() == null ? null : DateUtils.DATE_TIME.format(entity.getCreateTime()));
        return row;
    }

    private static String translate(Map<String, String> names, String code) {
        if (code == null) {
            return null;
        }
        return names.getOrDefault(code, code);
    }
}
