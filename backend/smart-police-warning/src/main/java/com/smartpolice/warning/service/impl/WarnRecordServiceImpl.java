package com.smartpolice.warning.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.mapper.SysUserMapper;
import com.smartpolice.warning.constant.WarnConstants;
import com.smartpolice.warning.dto.WarnAssignRequest;
import com.smartpolice.warning.dto.WarnHandleRequest;
import com.smartpolice.warning.dto.WarnRecordQuery;
import com.smartpolice.warning.dto.WarnReviewRequest;
import com.smartpolice.warning.entity.WarnHandleLog;
import com.smartpolice.warning.entity.WarnRecord;
import com.smartpolice.warning.mapper.WarnHandleLogMapper;
import com.smartpolice.warning.mapper.WarnRecordMapper;
import com.smartpolice.warning.service.WarnRecordService;
import com.smartpolice.warning.vo.WarnRecordDetailVO;
import com.smartpolice.warning.vo.WarnRecordVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 预警记录与处置闭环服务实现。
 *
 * <p>权限模型：</p>
 * <ul>
 *   <li>列表查询由 {@code @DataScope} 在 SQL 层过滤（责任部门 / 仅本人承办）；</li>
 *   <li>详情按 ID 访问，Service 后置做数据范围校验（{@code assertDeptVisible} + 仅本人口径）；</li>
 *   <li>派发 / 复核 / 关闭：先按详情口径做数据可见性校验，再由责任部门的人（或超级管理员）操作；</li>
 *   <li>接单处理 / 提交复核：只能由承办人（assignee_id）操作；</li>
 *   <li>复核：责任部门的人操作，且不能是承办人本人（处理与复核分离）。</li>
 * </ul>
 *
 * <p>并发控制：状态更新语句带 {@code status = 期望状态} 条件，并发下只有一个请求能流转成功，
 * 受影响行数为 0 时按非法流转抛出 {@code STATUS_NOT_ALLOWED}。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WarnRecordServiceImpl implements WarnRecordService {

    private final WarnRecordMapper recordMapper;
    private final WarnHandleLogMapper handleLogMapper;
    private final SysUserMapper userMapper;

    @Override
    public PageResult<WarnRecordVO> page(WarnRecordQuery query) {
        Page<WarnRecord> page = recordMapper.selectRecordPage(query.toPage(), query);
        List<WarnRecordVO> records = page.getRecords().stream().map(WarnRecordVO::from).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public WarnRecordDetailVO detail(Long id) {
        WarnRecord record = recordMapper.selectRecordDetail(id);
        if (record == null) {
            throw ServiceException.notFound("预警记录不存在");
        }
        assertRecordVisible(record);
        return WarnRecordDetailVO.from(record, handleLogMapper.selectByRecordId(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long id, WarnAssignRequest request) {
        WarnRecord record = requireRecord(id);
        // 与详情保持同一可见性口径：按 ID 操作同样不能越过数据范围（仅本人范围不能派发非本人承办的预警）
        assertRecordVisible(record);
        assertStatus(record, WarnConstants.STATUS_PENDING, "派发");
        requireResponsibleDept(record);
        SysUser assignee = userMapper.selectById(request.getAssigneeId());
        if (assignee == null
                || !CommonConstants.STATUS_NORMAL.equals(assignee.getStatus())
                || !Objects.equals(assignee.getDeptId(), record.getDeptId())) {
            throw ServiceException.badRequest("承办人不存在、已停用或不属于责任部门");
        }
        WarnRecord update = new WarnRecord();
        update.setAssigneeId(assignee.getId());
        transit(record, WarnConstants.STATUS_PENDING, WarnConstants.STATUS_ASSIGNED,
                update, WarnConstants.ACTION_ASSIGN, request.getNote());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long id, WarnHandleRequest request) {
        WarnRecord record = requireRecord(id);
        assertStatus(record, WarnConstants.STATUS_ASSIGNED, "接单处理");
        requireAssignee(record);
        String note = request == null ? null : request.getNote();
        WarnRecord update = new WarnRecord();
        update.setHandleUserId(SecurityUtils.getUserId());
        update.setHandleNote(note);
        update.setHandleTime(LocalDateTime.now());
        transit(record, WarnConstants.STATUS_ASSIGNED, WarnConstants.STATUS_PROCESSING,
                update, WarnConstants.ACTION_HANDLE, note);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitReview(Long id, WarnHandleRequest request) {
        WarnRecord record = requireRecord(id);
        assertStatus(record, WarnConstants.STATUS_PROCESSING, "提交复核");
        requireAssignee(record);
        String note = request == null ? null : request.getNote();
        transit(record, WarnConstants.STATUS_PROCESSING, WarnConstants.STATUS_REVIEWING,
                new WarnRecord(), WarnConstants.ACTION_SUBMIT_REVIEW, note);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id, WarnReviewRequest request) {
        WarnRecord record = requireRecord(id);
        assertRecordVisible(record);
        assertStatus(record, WarnConstants.STATUS_REVIEWING, "复核");
        requireResponsibleDept(record);
        if (Objects.equals(SecurityUtils.getUserId(), record.getAssigneeId())) {
            throw ServiceException.forbidden("复核人不能是承办人本人");
        }
        if (Boolean.TRUE.equals(request.getApproved())) {
            WarnRecord update = new WarnRecord();
            update.setResolveTime(LocalDateTime.now());
            transit(record, WarnConstants.STATUS_REVIEWING, WarnConstants.STATUS_RESOLVED,
                    update, WarnConstants.ACTION_REVIEW_PASS, request.getNote());
        } else {
            // 复核退回：回到处理中，由承办人补充处置后重新提交复核
            transit(record, WarnConstants.STATUS_REVIEWING, WarnConstants.STATUS_PROCESSING,
                    new WarnRecord(), WarnConstants.ACTION_REVIEW_REJECT, request.getNote());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id, WarnHandleRequest request) {
        WarnRecord record = requireRecord(id);
        assertRecordVisible(record);
        assertStatus(record, WarnConstants.STATUS_RESOLVED, "关闭");
        requireResponsibleDept(record);
        String note = request == null ? null : request.getNote();
        transit(record, WarnConstants.STATUS_RESOLVED, WarnConstants.STATUS_CLOSED,
                new WarnRecord(), WarnConstants.ACTION_CLOSE, note);
    }

    /**
     * 执行状态流转并写处置流水。
     *
     * @param record     流转前的记录（提供 id 与当前状态）
     * @param fromStatus 期望的当前状态
     * @param toStatus   目标状态
     * @param update     本次流转要一并更新的字段（可为空对象，仅更新状态）
     * @param action     处置动作
     * @param note       处理说明
     */
    private void transit(WarnRecord record, String fromStatus, String toStatus,
                         WarnRecord update, String action, String note) {
        update.setId(record.getId());
        update.setStatus(toStatus);
        int rows = recordMapper.update(update, Wrappers.<WarnRecord>lambdaUpdate()
                .eq(WarnRecord::getId, record.getId())
                .eq(WarnRecord::getStatus, fromStatus));
        if (rows == 0) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "预警状态已发生变化，请刷新后重试");
        }

        LoginUser user = SecurityUtils.getLoginUser();
        WarnHandleLog handleLog = new WarnHandleLog();
        handleLog.setRecordId(record.getId());
        handleLog.setAction(action);
        handleLog.setFromStatus(fromStatus);
        handleLog.setToStatus(toStatus);
        handleLog.setUserId(user == null ? null : user.getUserId());
        handleLog.setUserName(operatorName(user));
        handleLog.setNote(note);
        handleLog.setCreateTime(LocalDateTime.now());
        handleLogMapper.insert(handleLog);
    }

    private WarnRecord requireRecord(Long id) {
        WarnRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw ServiceException.notFound("预警记录不存在");
        }
        return record;
    }

    private void assertStatus(WarnRecord record, String expected, String actionLabel) {
        if (!expected.equals(record.getStatus())) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED,
                    "当前状态[" + record.getStatus() + "]不允许" + actionLabel + "（要求状态：" + expected + "）");
        }
    }

    /**
     * 责任部门校验：登录人所属部门必须等于预警的责任部门；超级管理员拥有全部数据范围，不受此限。
     */
    private void requireResponsibleDept(WarnRecord record) {
        LoginUser user = requireLoginUser();
        if (user.isAdmin() || Objects.equals(user.getDeptId(), record.getDeptId())) {
            return;
        }
        throw ServiceException.forbidden("仅预警责任部门人员可操作该预警");
    }

    /**
     * 承办人校验：只有 assignee_id 对应的本人可以接单处理与提交复核。
     */
    private void requireAssignee(WarnRecord record) {
        LoginUser user = requireLoginUser();
        if (!Objects.equals(user.getUserId(), record.getAssigneeId())) {
            throw ServiceException.forbidden("仅承办人可操作该预警");
        }
    }

    /**
     * 详情的数据可见性后置校验：部门必须在登录人的数据范围内；
     * 数据范围为「仅本人」时与列表查询口径保持一致，只能查看本人承办的预警。
     */
    private void assertRecordVisible(WarnRecord record) {
        SecurityUtils.assertDeptVisible(record.getDeptId());
        LoginUser user = SecurityUtils.getLoginUser();
        if (user != null && "4".equals(user.getDataScope())
                && !Objects.equals(user.getUserId(), record.getAssigneeId())) {
            throw new ServiceException(ResultCode.FORBIDDEN, "无权访问该预警记录");
        }
    }

    private LoginUser requireLoginUser() {
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            throw new ServiceException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    private String operatorName(LoginUser user) {
        if (user == null) {
            return "system";
        }
        return StringUtils.hasText(user.getNickName()) ? user.getNickName() : user.getUsername();
    }
}
