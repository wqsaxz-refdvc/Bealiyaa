package com.smartpolice.biz.share.service;

import com.smartpolice.biz.share.dto.ShareApplyRequest;
import com.smartpolice.biz.share.dto.ShareApproveRequest;
import com.smartpolice.biz.share.dto.ShareQuery;
import com.smartpolice.biz.share.vo.ShareDataVO;
import com.smartpolice.biz.share.vo.ShareRecordVO;
import com.smartpolice.common.result.PageResult;

import java.util.List;

public interface ShareService {

    PageResult<ShareRecordVO> page(ShareQuery query);

    ShareRecordVO get(Long id);

    /** 发起共享申请：校验接收部门、数据范围并生成 PENDING 记录 */
    Long apply(ShareApplyRequest request);

    /** 审批：仅接收部门人员可操作，PENDING → APPROVED / REJECTED */
    void approve(Long id, ShareApproveRequest request);

    /** 接收确认：仅接收部门人员可操作，APPROVED → RECEIVED */
    void receive(Long id);

    /** 查看共享数据快照（脱敏摘要，仅共享双方部门可见且未过期） */
    List<ShareDataVO> data(Long id);
}
