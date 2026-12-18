package com.smartpolice.biz.cases.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.cases.dto.CaseCreateRequest;
import com.smartpolice.biz.cases.dto.CasePersonRequest;
import com.smartpolice.biz.cases.dto.CaseQuery;
import com.smartpolice.biz.cases.dto.CaseUpdateRequest;
import com.smartpolice.biz.cases.entity.Case;
import com.smartpolice.biz.cases.entity.CasePerson;
import com.smartpolice.biz.cases.mapper.CaseMapper;
import com.smartpolice.biz.cases.mapper.CasePersonMapper;
import com.smartpolice.biz.cases.service.CaseService;
import com.smartpolice.biz.cases.vo.CaseExportRow;
import com.smartpolice.biz.cases.vo.CasePersonVO;
import com.smartpolice.biz.cases.vo.CaseVO;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.system.domain.entity.SysUser;
import com.smartpolice.system.domain.vo.DictItemVO;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.mapper.SysUserMapper;
import com.smartpolice.system.service.CodeGenerator;
import com.smartpolice.system.service.SysDictService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CaseServiceImpl implements CaseService {

    private static final String STATUS_NOT_FILED = "NOT_FILED";
    private static final String STATUS_FILED = "FILED";
    private static final String STATUS_INVESTIGATING = "INVESTIGATING";
    private static final String STATUS_CLOSED = "CLOSED";

    /** 案件状态机：只允许向前流转；FILED 可直接结案，NOT_FILED 不可越级到 INVESTIGATING/CLOSED */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            STATUS_NOT_FILED, Set.of(STATUS_FILED),
            STATUS_FILED, Set.of(STATUS_INVESTIGATING, STATUS_CLOSED),
            STATUS_INVESTIGATING, Set.of(STATUS_CLOSED),
            STATUS_CLOSED, Set.of()
    );

    private static final String DICT_CASE_TYPE = "CASE_TYPE";
    private static final String DICT_CASE_STATUS = "CASE_STATUS";
    private static final String DICT_CASE_PERSON_ROLE = "CASE_PERSON_ROLE";

    /** 导出单批条数上限，避免一次性把全部结果读入内存 */
    private static final int EXPORT_BATCH_SIZE = 5000;

    private final CaseMapper caseMapper;
    private final CasePersonMapper casePersonMapper;
    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;
    private final SysDictService dictService;
    private final CodeGenerator codeGenerator;

    @Override
    public PageResult<CaseVO> page(CaseQuery query) {
        Page<Case> page = caseMapper.selectCasePage(query.toPage(), query);
        List<CaseVO> records = page.getRecords().stream()
                .map(entity -> CaseVO.from(entity, null))
                .toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public CaseVO get(Long id) {
        Case entity = caseMapper.selectCaseDetail(id);
        if (entity == null) {
            throw ServiceException.notFound("案件不存在");
        }
        SecurityUtils.assertHandlerVisible(entity.getDeptId(), entity.getOfficerId());
        List<CasePersonVO> persons = caseMapper.selectPersonsByCaseId(id);
        return CaseVO.from(entity, persons);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CaseCreateRequest request) {
        validateAlarmAndPlace(request.getAlarmId(), request.getPlaceId());

        Long deptId = request.getDeptId();
        if (deptId == null) {
            deptId = SecurityUtils.getDeptId();
            if (deptId == null) {
                throw ServiceException.forbidden("无法获取当前登录人部门");
            }
        } else {
            requireVisibleDept(deptId);
        }

        Long officerId = request.getOfficerId();
        if (officerId == null) {
            officerId = SecurityUtils.getUserId();
        } else {
            requireUser(officerId);
        }

        String status = request.getStatus() == null || request.getStatus().isBlank()
                ? STATUS_NOT_FILED : request.getStatus();
        if (!STATUS_NOT_FILED.equals(status) && !STATUS_FILED.equals(status)) {
            throw ServiceException.badRequest("新建案件状态只能为 NOT_FILED 或 FILED");
        }

        Case entity = new Case();
        entity.setCode(codeGenerator.nextCode("CASE"));
        entity.setName(request.getName());
        entity.setCaseType(request.getCaseType());
        entity.setFilingTime(request.getFilingTime());
        entity.setStatus(status);
        entity.setAlarmId(request.getAlarmId());
        entity.setPlaceId(request.getPlaceId());
        entity.setDeptId(deptId);
        entity.setOfficerId(officerId);
        entity.setAmount(request.getAmount());
        entity.setDescription(request.getDescription());
        entity.setRemark(request.getRemark());
        caseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CaseUpdateRequest request) {
        Case existing = requireCase(id);
        SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getOfficerId());

        validateAlarmAndPlace(request.getAlarmId(), request.getPlaceId());
        if (request.getDeptId() != null) {
            requireVisibleDept(request.getDeptId());
        }
        if (request.getOfficerId() != null) {
            requireUser(request.getOfficerId());
        }

        Case update = new Case();
        update.setId(id);
        update.setName(request.getName());
        update.setCaseType(request.getCaseType());
        update.setFilingTime(request.getFilingTime());
        update.setAlarmId(request.getAlarmId());
        update.setPlaceId(request.getPlaceId());
        update.setDeptId(request.getDeptId());
        update.setOfficerId(request.getOfficerId());
        update.setAmount(request.getAmount());
        update.setDescription(request.getDescription());
        update.setRemark(request.getRemark());

        String targetStatus = request.getStatus();
        if (targetStatus != null && !targetStatus.isBlank() && !targetStatus.equals(existing.getStatus())) {
            assertTransition(existing.getStatus(), targetStatus);
            update.setStatus(targetStatus);
            if (STATUS_CLOSED.equals(targetStatus)) {
                update.setCloseTime(LocalDateTime.now());
            }
            // 状态流转改为条件更新：WHERE id = ? AND status = 流转前状态，并发下避免状态回退或被覆盖
            int rows = caseMapper.update(update, Wrappers.<Case>lambdaUpdate()
                    .eq(Case::getId, id)
                    .eq(Case::getStatus, existing.getStatus()));
            if (rows == 0) {
                throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "案件状态已发生变化，请刷新后重试");
            }
        } else {
            caseMapper.updateById(update);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Case existing = caseMapper.selectById(id);
        if (existing == null) {
            return;
        }
        SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getOfficerId());
        // 关联人员表无逻辑删除列，直接物理删除；涉案物品保留，仅解除案件引用
        casePersonMapper.delete(new LambdaQueryWrapper<CasePerson>().eq(CasePerson::getCaseId, id));
        caseMapper.clearItemCaseId(id);
        caseMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void savePersons(Long id, List<CasePersonRequest> persons) {
        Case existing = requireCase(id);
        SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getOfficerId());

        List<CasePersonRequest> list = persons == null ? new ArrayList<>() : persons;
        Set<String> validRoles = new LinkedHashSet<>();
        for (DictItemVO item : dictService.itemsByTypeCode(DICT_CASE_PERSON_ROLE)) {
            validRoles.add(item.getCode());
        }

        // 先整体校验再写库：避免删掉旧关联后才发现新数据非法
        Set<String> uniqueKeys = new HashSet<>();
        Set<Long> personIds = new LinkedHashSet<>();
        for (CasePersonRequest request : list) {
            if (request == null || request.getPersonId() == null) {
                throw ServiceException.badRequest("人员ID不能为空");
            }
            if (request.getRoleType() == null || request.getRoleType().isBlank()) {
                throw ServiceException.badRequest("人员角色不能为空");
            }
            if (!validRoles.contains(request.getRoleType())) {
                throw ServiceException.badRequest("非法的人员角色: " + request.getRoleType());
            }
            String key = request.getPersonId() + ":" + request.getRoleType();
            if (!uniqueKeys.add(key)) {
                throw ServiceException.badRequest("同一人员不能重复关联相同角色: " + request.getPersonId());
            }
            personIds.add(request.getPersonId());
        }
        if (!personIds.isEmpty()) {
            List<CaseMapper.OwnershipRef> personOwners = caseMapper.selectPersonOwnerships(new ArrayList<>(personIds));
            Map<Long, CaseMapper.OwnershipRef> personMap = new HashMap<>();
            for (CaseMapper.OwnershipRef person : personOwners) {
                personMap.put(person.getId(), person);
            }
            for (Long personId : personIds) {
                CaseMapper.OwnershipRef owner = personMap.get(personId);
                if (owner == null) {
                    throw ServiceException.badRequest("人员不存在: " + personId);
                }
                // 人员按创建人口径校验，避免通过关联人员接口探测其他部门/他人创建的人员是否存在
                SecurityUtils.assertCreatorVisible(owner.getDeptId(), owner.getCreateBy());
            }
        }

        // 覆盖式保存：同一事务先删后插，唯一约束 (case_id, person_id, role_type) 才不会冲突
        casePersonMapper.delete(new LambdaQueryWrapper<CasePerson>().eq(CasePerson::getCaseId, id));
        for (CasePersonRequest request : list) {
            CasePerson relation = new CasePerson();
            relation.setCaseId(id);
            relation.setPersonId(request.getPersonId());
            relation.setRoleType(request.getRoleType());
            relation.setRemark(request.getRemark());
            casePersonMapper.insert(relation);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id) {
        Case existing = requireCase(id);
        SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getOfficerId());
        assertTransition(existing.getStatus(), STATUS_CLOSED);

        Case update = new Case();
        update.setId(id);
        update.setStatus(STATUS_CLOSED);
        update.setCloseTime(LocalDateTime.now());
        // 条件更新：WHERE id = ? AND status = 流转前状态，并发下只有一个请求能结案成功
        int rows = caseMapper.update(update, Wrappers.<Case>lambdaUpdate()
                .eq(Case::getId, id)
                .eq(Case::getStatus, existing.getStatus()));
        if (rows == 0) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "案件状态已发生变化，请刷新后重试");
        }
    }

    @Override
    public void export(CaseQuery query, OutputStream outputStream) {
        Map<String, String> caseTypeNames = dictNameMap(DICT_CASE_TYPE);
        Map<String, String> statusNames = dictNameMap(DICT_CASE_STATUS);

        ExcelWriter writer = EasyExcel.write(outputStream).build();
        try {
            WriteSheet sheet = EasyExcel.writerSheet("案件列表").head(CaseExportRow.class).build();
            long lastId = 0L;
            boolean headerWritten = false;
            while (true) {
                List<Case> batch = caseMapper.selectExportBatch(query, lastId, EXPORT_BATCH_SIZE);
                if (batch == null || batch.isEmpty()) {
                    if (!headerWritten) {
                        // 没有数据时也写出表头，保证导出文件可被 Excel 正常打开
                        writer.write(new ArrayList<CaseExportRow>(), sheet);
                    }
                    break;
                }
                List<CaseExportRow> rows = new ArrayList<>(batch.size());
                for (Case entity : batch) {
                    rows.add(CaseExportRow.from(entity, caseTypeNames, statusNames));
                }
                writer.write(rows, sheet);
                headerWritten = true;
                lastId = batch.get(batch.size() - 1).getId();
                if (batch.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
        } finally {
            writer.finish();
        }
    }

    private Map<String, String> dictNameMap(String typeCode) {
        Map<String, String> map = new HashMap<>();
        for (DictItemVO item : dictService.itemsByTypeCode(typeCode)) {
            map.put(item.getCode(), item.getName());
        }
        return map;
    }

    private Case requireCase(Long id) {
        Case entity = caseMapper.selectById(id);
        if (entity == null) {
            throw ServiceException.notFound("案件不存在");
        }
        return entity;
    }

    /**
     * 校验引用的警情/场所不仅存在，而且落在当前登录人的数据范围内：
     * 警情按承办人口径（handle_user_id）、场所按创建人口径（create_by），
     * 避免只判存在时通过报错差异跨部门探测业务编号/名称。
     */
    private void validateAlarmAndPlace(Long alarmId, Long placeId) {
        if (alarmId != null) {
            CaseMapper.OwnershipRef alarm = caseMapper.selectAlarmOwnership(alarmId);
            if (alarm == null) {
                throw ServiceException.badRequest("来源警情不存在");
            }
            SecurityUtils.assertHandlerVisible(alarm.getDeptId(), alarm.getHandleUserId());
        }
        if (placeId != null) {
            CaseMapper.OwnershipRef place = caseMapper.selectPlaceOwnership(placeId);
            if (place == null) {
                throw ServiceException.badRequest("案发场所不存在");
            }
            SecurityUtils.assertCreatorVisible(place.getDeptId(), place.getCreateBy());
        }
    }

    private void requireVisibleDept(Long deptId) {
        if (deptMapper.selectById(deptId) == null) {
            throw ServiceException.badRequest("办案部门不存在");
        }
        SecurityUtils.assertDeptVisible(deptId);
    }

    private void requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw ServiceException.badRequest("承办民警不存在");
        }
        // 用户按所属部门做数据范围校验，避免把案件指派给当前登录人不可见部门的民警
        SecurityUtils.assertDeptVisible(user.getDeptId());
    }

    /**
     * 状态流转校验：不允许回退、不允许越级；目标状态必须是字典 CASE_STATUS 中的合法编码。
     */
    private void assertTransition(String from, String to) {
        if (to == null || !TRANSITIONS.containsKey(to)) {
            throw ServiceException.badRequest("非法的案件状态: " + to);
        }
        if (to.equals(from)) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "案件已处于 " + to + " 状态");
        }
        Set<String> allowed = TRANSITIONS.getOrDefault(from, Set.of());
        if (!allowed.contains(to)) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED,
                    "案件状态不允许从 " + from + " 变更为 " + to);
        }
    }
}
