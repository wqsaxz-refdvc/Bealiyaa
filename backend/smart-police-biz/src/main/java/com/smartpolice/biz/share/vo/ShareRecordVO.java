package com.smartpolice.biz.share.vo;

import com.smartpolice.biz.share.entity.ShareRecord;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 共享记录展示对象。
 */
@Data
public class ShareRecordVO {

    private Long id;
    private String code;
    private Long fromDeptId;
    private String fromDeptName;
    private Long toDeptId;
    private String toDeptName;
    private String dataType;
    private Integer dataCount;
    private String reason;
    /** 展示状态：库中 APPROVED/RECEIVED 但 expire_time < now 时显示为 EXPIRED（不改库） */
    private String status;
    private Long applyUserId;
    private String applyUserName;
    private LocalDateTime applyTime;
    private Long approveUserId;
    private String approveUserName;
    private LocalDateTime approveTime;
    private String approveNote;
    private LocalDateTime expireTime;
    private String remark;

    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_RECEIVED = "RECEIVED";
    private static final String STATUS_EXPIRED = "EXPIRED";

    public static ShareRecordVO from(ShareRecord record) {
        ShareRecordVO vo = new ShareRecordVO();
        vo.setId(record.getId());
        vo.setCode(record.getCode());
        vo.setFromDeptId(record.getFromDeptId());
        vo.setFromDeptName(record.getFromDeptName());
        vo.setToDeptId(record.getToDeptId());
        vo.setToDeptName(record.getToDeptName());
        vo.setDataType(record.getDataType());
        vo.setDataCount(record.getDataCount());
        vo.setReason(record.getReason());
        vo.setStatus(displayStatus(record));
        vo.setApplyUserId(record.getApplyUserId());
        vo.setApplyUserName(record.getApplyUserName());
        vo.setApplyTime(record.getApplyTime());
        vo.setApproveUserId(record.getApproveUserId());
        vo.setApproveUserName(record.getApproveUserName());
        vo.setApproveTime(record.getApproveTime());
        vo.setApproveNote(record.getApproveNote());
        vo.setExpireTime(record.getExpireTime());
        vo.setRemark(record.getRemark());
        return vo;
    }

    /**
     * 过期只在展示层体现，不修改数据库状态，保留审批与接收的真实轨迹。
     */
    private static String displayStatus(ShareRecord record) {
        String status = record.getStatus();
        boolean active = STATUS_APPROVED.equals(status) || STATUS_RECEIVED.equals(status);
        if (active && record.getExpireTime() != null
                && record.getExpireTime().isBefore(LocalDateTime.now())) {
            return STATUS_EXPIRED;
        }
        return status;
    }
}
