package com.smartpolice.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 操作日志的业务类型。
 */
@Getter
@AllArgsConstructor
public enum BusinessType {

    INSERT("新增"),
    UPDATE("修改"),
    DELETE("删除"),
    QUERY("查询"),
    EXPORT("导出"),
    IMPORT("导入"),
    GRANT("授权"),
    HANDLE("处置"),
    OTHER("其他");

    private final String label;
}
