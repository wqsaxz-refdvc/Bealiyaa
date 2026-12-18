package com.smartpolice.warning.vo;

import com.smartpolice.warning.entity.WarnHandleLog;
import com.smartpolice.warning.entity.WarnRecord;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 预警记录详情：在列表字段基础上附带按时间升序排列的处置流水。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WarnRecordDetailVO extends WarnRecordVO {

    /** 处置流水（按操作时间升序） */
    private List<WarnHandleLogVO> handleLogs;

    public static WarnRecordDetailVO from(WarnRecord record, List<WarnHandleLog> logs) {
        WarnRecordDetailVO vo = new WarnRecordDetailVO();
        vo.fill(record);
        vo.setHandleLogs(logs.stream().map(WarnHandleLogVO::from).toList());
        return vo;
    }
}
