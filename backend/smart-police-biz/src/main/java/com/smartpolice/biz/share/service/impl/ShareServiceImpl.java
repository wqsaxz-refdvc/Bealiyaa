package com.smartpolice.biz.share.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.smartpolice.biz.share.dto.ShareApplyRequest;
import com.smartpolice.biz.share.dto.ShareApproveRequest;
import com.smartpolice.biz.share.dto.ShareQuery;
import com.smartpolice.biz.share.entity.ShareRecord;
import com.smartpolice.biz.share.mapper.ShareRecordMapper;
import com.smartpolice.biz.share.service.ShareService;
import com.smartpolice.biz.share.vo.ShareDataVO;
import com.smartpolice.biz.share.vo.ShareRecordVO;
import com.smartpolice.common.enums.SensitiveType;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.JsonUtils;
import com.smartpolice.common.util.MaskUtils;
import com.smartpolice.system.domain.entity.SysDept;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.service.CodeGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ShareServiceImpl implements ShareService {

    private static final String DIRECTION_APPLY = "APPLY";
    private static final String DIRECTION_APPROVE = "APPROVE";

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_RECEIVED = "RECEIVED";

    private static final String TYPE_ALARM = "ALARM";
    private static final String TYPE_CASE = "CASE";
    private static final String TYPE_PERSON = "PERSON";
    private static final String TYPE_PLACE = "PLACE";
    private static final String TYPE_ITEM = "ITEM";

    private static final Set<String> SUPPORTED_DATA_TYPES = Set.of(
            TYPE_ALARM, TYPE_CASE, TYPE_PERSON, TYPE_PLACE, TYPE_ITEM);

    /** 未显式指定 expireHours 时的默认授权时长（小时） */
    private static final int DEFAULT_EXPIRE_HOURS = 24;

    private final ShareRecordMapper shareRecordMapper;
    private final SysDeptMapper deptMapper;
    private final CodeGenerator codeGenerator;

    @Override
    public PageResult<ShareRecordVO> page(ShareQuery query) {
        Long currentDeptId = SecurityUtils.getDeptId();
        if (currentDeptId == null) {
            throw ServiceException.forbidden("无法获取当前登录人部门");
        }
        String direction = query.getDirection();
        if (direction != null && !direction.isBlank()
                && !DIRECTION_APPLY.equals(direction) && !DIRECTION_APPROVE.equals(direction)) {
            throw ServiceException.badRequest("direction 仅支持 APPLY 或 APPROVE");
        }
        Page<ShareRecord> page = shareRecordMapper.selectSharePage(query.toPage(), query, currentDeptId);
        List<ShareRecordVO> records = page.getRecords().stream().map(ShareRecordVO::from).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public ShareRecordVO get(Long id) {
        ShareRecord record = requireRecord(id);
        assertPartyVisible(record);
        return ShareRecordVO.from(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long apply(ShareApplyRequest request) {
        Long currentDeptId = SecurityUtils.getDeptId();
        Long currentUserId = SecurityUtils.getUserId();
        if (currentDeptId == null || currentUserId == null) {
            throw ServiceException.forbidden("无法获取当前登录人信息");
        }

        String dataType = request.getDataType();
        if (dataType == null || !SUPPORTED_DATA_TYPES.contains(dataType)) {
            throw ServiceException.badRequest("不支持的数据类型: " + dataType);
        }

        SysDept toDept = deptMapper.selectById(request.getToDeptId());
        if (toDept == null) {
            throw ServiceException.badRequest("接收部门不存在");
        }
        if (!Integer.valueOf(1).equals(toDept.getShareable())) {
            throw ServiceException.badRequest("接收部门未开启跨部门数据共享");
        }
        if (currentDeptId.equals(request.getToDeptId())) {
            throw ServiceException.badRequest("不能向本部门共享数据");
        }

        List<Long> ids = request.getDataIds() == null ? new ArrayList<>() : new ArrayList<>(request.getDataIds());
        if (ids.isEmpty()) {
            throw ServiceException.badRequest("请选择需要共享的数据");
        }
        if (ids.contains(null)) {
            throw ServiceException.badRequest("共享数据ID不能为空");
        }

        // 逐条校验存在性与数据范围：不允许把别人部门的数据打包共享出去
        Map<Long, ShareDataVO> targetMap = new HashMap<>();
        for (ShareDataVO target : loadData(dataType, ids)) {
            targetMap.put(target.getId(), target);
        }
        for (Long dataId : ids) {
            ShareDataVO target = targetMap.get(dataId);
            if (target == null) {
                throw ServiceException.badRequest("共享数据不存在: " + dataId);
            }
            assertShareDataVisible(dataType, target);
        }

        int expireHours = request.getExpireHours() == null ? DEFAULT_EXPIRE_HOURS : request.getExpireHours();
        LocalDateTime now = LocalDateTime.now();
        ShareRecord record = new ShareRecord();
        record.setCode(codeGenerator.nextCode("SHARE"));
        record.setFromDeptId(currentDeptId);
        record.setToDeptId(request.getToDeptId());
        record.setDataType(dataType);
        record.setDataIds(JsonUtils.toJson(new ArrayList<>(ids)));
        record.setDataCount(ids.size());
        record.setReason(request.getReason());
        record.setStatus(STATUS_PENDING);
        record.setApplyUserId(currentUserId);
        record.setApplyTime(now);
        record.setExpireTime(now.plusHours(expireHours));
        shareRecordMapper.insert(record);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, ShareApproveRequest request) {
        ShareRecord record = requireRecord(id);
        if (!STATUS_PENDING.equals(record.getStatus())) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "当前共享状态不允许审批");
        }
        Long currentDeptId = SecurityUtils.getDeptId();
        if (currentDeptId == null || !currentDeptId.equals(record.getToDeptId())) {
            throw ServiceException.forbidden("只有接收部门可以审批该共享申请");
        }
        Long currentUserId = SecurityUtils.getUserId();
        if (currentUserId != null && currentUserId.equals(record.getApplyUserId())) {
            throw ServiceException.forbidden("申请人不能审批自己的共享申请");
        }

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        ShareRecord update = new ShareRecord();
        update.setId(id);
        update.setStatus(approved ? STATUS_APPROVED : STATUS_REJECTED);
        update.setApproveUserId(currentUserId);
        update.setApproveTime(LocalDateTime.now());
        update.setApproveNote(request.getNote());
        // 条件更新：WHERE id = ? AND status = PENDING，并发下只有一个审批请求能成功，防止重复审批覆盖结果
        int rows = shareRecordMapper.update(update, Wrappers.<ShareRecord>lambdaUpdate()
                .eq(ShareRecord::getId, id)
                .eq(ShareRecord::getStatus, STATUS_PENDING));
        if (rows == 0) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "共享状态已发生变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long id) {
        ShareRecord record = requireRecord(id);
        Long currentDeptId = SecurityUtils.getDeptId();
        if (currentDeptId == null || !currentDeptId.equals(record.getToDeptId())) {
            throw ServiceException.forbidden("只有接收部门可以接收该共享数据");
        }
        if (!STATUS_APPROVED.equals(record.getStatus())) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "当前共享状态不允许接收");
        }
        ShareRecord update = new ShareRecord();
        update.setId(id);
        update.setStatus(STATUS_RECEIVED);
        // 条件更新：WHERE id = ? AND status = APPROVED，并发下避免重复接收或覆盖已变更状态
        int rows = shareRecordMapper.update(update, Wrappers.<ShareRecord>lambdaUpdate()
                .eq(ShareRecord::getId, id)
                .eq(ShareRecord::getStatus, STATUS_APPROVED));
        if (rows == 0) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "共享状态已发生变化，请刷新后重试");
        }
    }

    @Override
    public List<ShareDataVO> data(Long id) {
        ShareRecord record = requireRecord(id);
        assertPartyVisible(record);

        String status = record.getStatus();
        if (!STATUS_APPROVED.equals(status) && !STATUS_RECEIVED.equals(status)) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "当前共享状态不允许查看数据");
        }
        if (record.getExpireTime() != null && record.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "共享授权已过期，无法查看数据");
        }

        List<Long> ids = parseDataIds(record.getDataIds());
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, ShareDataVO> dataMap = new HashMap<>();
        for (ShareDataVO row : loadData(record.getDataType(), ids)) {
            if (TYPE_PERSON.equals(record.getDataType())) {
                // 人员只返回姓名掩码与编号，身份证号/手机号在 SQL 层就不查询
                row.setName(MaskUtils.mask(SensitiveType.NAME, row.getName()));
            }
            dataMap.put(row.getId(), row);
        }
        List<ShareDataVO> result = new ArrayList<>(ids.size());
        for (Long dataId : ids) {
            ShareDataVO row = dataMap.get(dataId);
            if (row != null) {
                result.add(row);
            }
        }
        return result;
    }

    /**
     * 按数据类型对应的归属口径校验被共享数据的可见性。
     * 警情/案件按承办人（handle_user_id / officer_id），人员/场所/物品按创建人（create_by）；
     * 只按部门校验会让「仅本人」范围的用户把同部门他人数据共享出去。
     */
    private void assertShareDataVisible(String dataType, ShareDataVO target) {
        switch (dataType) {
            case TYPE_ALARM -> SecurityUtils.assertHandlerVisible(target.getDeptId(), target.getHandleUserId());
            case TYPE_CASE -> SecurityUtils.assertHandlerVisible(target.getDeptId(), target.getOfficerId());
            case TYPE_PERSON, TYPE_PLACE, TYPE_ITEM ->
                    SecurityUtils.assertCreatorVisible(target.getDeptId(), target.getCreateBy());
            default -> throw ServiceException.badRequest("不支持的数据类型: " + dataType);
        }
    }

    private List<ShareDataVO> loadData(String dataType, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        return switch (dataType) {
            case TYPE_ALARM -> shareRecordMapper.selectAlarmData(ids);
            case TYPE_CASE -> shareRecordMapper.selectCaseData(ids);
            case TYPE_PERSON -> shareRecordMapper.selectPersonData(ids);
            case TYPE_PLACE -> shareRecordMapper.selectPlaceData(ids);
            case TYPE_ITEM -> shareRecordMapper.selectItemData(ids);
            default -> throw ServiceException.badRequest("不支持的数据类型: " + dataType);
        };
    }

    private List<Long> parseDataIds(String dataIds) {
        if (dataIds == null || dataIds.isBlank()) {
            return new ArrayList<>();
        }
        try {
            List<Long> ids = JsonUtils.mapper().readValue(dataIds, new TypeReference<List<Long>>() {
            });
            return ids == null ? new ArrayList<>() : new ArrayList<>(ids);
        } catch (Exception e) {
            throw new ServiceException(ResultCode.INTERNAL_ERROR, "共享数据ID解析失败");
        }
    }

    private ShareRecord requireRecord(Long id) {
        ShareRecord record = shareRecordMapper.selectShareDetail(id);
        if (record == null) {
            throw ServiceException.notFound("共享记录不存在");
        }
        return record;
    }

    /**
     * 共享记录只对共享双方部门可见；管理员与全局数据范围角色不受限制。
     */
    private void assertPartyVisible(ShareRecord record) {
        LoginUser user = SecurityUtils.getLoginUser();
        if (user != null && (user.isAdmin() || "1".equals(user.getDataScope()))) {
            return;
        }
        Long currentDeptId = SecurityUtils.getDeptId();
        if (currentDeptId != null
                && (currentDeptId.equals(record.getFromDeptId()) || currentDeptId.equals(record.getToDeptId()))) {
            return;
        }
        throw ServiceException.forbidden("无权访问该共享记录");
    }
}
