package com.smartpolice.biz.place.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.metadata.data.ReadCellData;
import com.smartpolice.biz.place.dto.PlaceImportRow;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 场所导入读取监听器。
 *
 * <p>EasyExcel 按表头名称绑定字段时，缺失的列只会让字段为 null，无法区分「模板传错」与
 * 「数据漏填」。因此这里在读取表头阶段显式校验必填列，缺失时立即中断读取并交由服务层报模板错误。</p>
 *
 * <p>数据行不在监听器内累积：逐行回调给服务层按批校验、落库，超过单次导入上限时立即中断，
 * 避免大文件把全量行驻留内存。</p>
 */
class PlaceImportListener extends AnalysisEventListener<PlaceImportRow> {

    /** 模板必须包含的列 */
    static final List<String> REQUIRED_HEADERS = List.of("场所名称", "场所类别", "详细地址");

    /** 行回调：由服务层按批校验并落库 */
    @FunctionalInterface
    interface RowHandler {
        void handle(int rowNum, PlaceImportRow row);
    }

    private final int maxRows;
    private final RowHandler rowHandler;
    private final List<String> missingHeaders = new ArrayList<>();
    private boolean templateValid = true;
    private boolean rowLimitExceeded = false;
    private int rowCount = 0;

    PlaceImportListener(int maxRows, RowHandler rowHandler) {
        this.maxRows = maxRows;
        this.rowHandler = rowHandler;
    }

    @Override
    public void invokeHead(Map<Integer, ReadCellData<?>> headMap, AnalysisContext context) {
        Set<String> headers = new LinkedHashSet<>();
        for (ReadCellData<?> cell : headMap.values()) {
            if (cell != null && cell.getStringValue() != null) {
                headers.add(cell.getStringValue().trim());
            }
        }
        for (String required : REQUIRED_HEADERS) {
            if (!headers.contains(required)) {
                missingHeaders.add(required);
            }
        }
        if (!missingHeaders.isEmpty()) {
            templateValid = false;
            context.interrupt();
        }
    }

    @Override
    public void invoke(PlaceImportRow data, AnalysisContext context) {
        // 表头校验失败或行数已超限时不再回调服务层，避免继续落库
        if (!templateValid || rowLimitExceeded) {
            return;
        }
        rowCount++;
        if (rowCount > maxRows) {
            rowLimitExceeded = true;
            context.interrupt();
            return;
        }
        // getRowIndex() 从 0 开始，+1 后与 Excel 行号一致（表头为第 1 行，首条数据为第 2 行）
        rowHandler.handle(context.readRowHolder().getRowIndex() + 1, data);
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        // 读取结束，无需额外处理
    }

    boolean isTemplateValid() {
        return templateValid;
    }

    boolean isRowLimitExceeded() {
        return rowLimitExceeded;
    }

    int getRowCount() {
        return rowCount;
    }

    List<String> getMissingHeaders() {
        return missingHeaders;
    }
}
