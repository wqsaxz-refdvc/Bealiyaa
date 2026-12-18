package com.smartpolice.warning.service;

import com.smartpolice.common.result.PageResult;
import com.smartpolice.warning.dto.WarnAssignRequest;
import com.smartpolice.warning.dto.WarnHandleRequest;
import com.smartpolice.warning.dto.WarnRecordQuery;
import com.smartpolice.warning.dto.WarnReviewRequest;
import com.smartpolice.warning.vo.WarnRecordDetailVO;
import com.smartpolice.warning.vo.WarnRecordVO;

/**
 * 预警记录与处置闭环服务。
 *
 * <p>状态机：PENDING → ASSIGNED → PROCESSING → REVIEWING → RESOLVED → CLOSED；
 * 复核退回：REVIEWING → PROCESSING。每一次流转都会写一条 warn_handle_log。</p>
 */
public interface WarnRecordService {

    PageResult<WarnRecordVO> page(WarnRecordQuery query);

    /** 详情（含按时间升序的处置流水） */
    WarnRecordDetailVO detail(Long id);

    /** 派发：PENDING → ASSIGNED，仅责任部门人员操作 */
    void assign(Long id, WarnAssignRequest request);

    /** 接单处理：ASSIGNED → PROCESSING，仅承办人操作 */
    void handle(Long id, WarnHandleRequest request);

    /** 提交复核：PROCESSING → REVIEWING，仅承办人操作 */
    void submitReview(Long id, WarnHandleRequest request);

    /** 复核：REVIEWING → RESOLVED（通过）/ REVIEWING → PROCESSING（退回），仅责任部门非承办人操作 */
    void review(Long id, WarnReviewRequest request);

    /** 关闭：RESOLVED → CLOSED，仅责任部门人员操作 */
    void close(Long id, WarnHandleRequest request);
}
