package com.smartpolice.warning.vo;

import com.smartpolice.warning.entity.WarnHandleLog;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预警处置流水展示对象。
 */
@Data
public class WarnHandleLogVO {

    private Long id;
    private Long recordId;
    private String action;
    private String fromStatus;
    private String toStatus;
    private Long userId;
    private String userName;
    private String note;
    private LocalDateTime createTime;

    public static WarnHandleLogVO from(WarnHandleLog log) {
        WarnHandleLogVO vo = new WarnHandleLogVO();
        vo.setId(log.getId());
        vo.setRecordId(log.getRecordId());
        vo.setAction(log.getAction());
        vo.setFromStatus(log.getFromStatus());
        vo.setToStatus(log.getToStatus());
        vo.setUserId(log.getUserId());
        vo.setUserName(log.getUserName());
        vo.setNote(log.getNote());
        vo.setCreateTime(log.getCreateTime());
        return vo;
    }
}
