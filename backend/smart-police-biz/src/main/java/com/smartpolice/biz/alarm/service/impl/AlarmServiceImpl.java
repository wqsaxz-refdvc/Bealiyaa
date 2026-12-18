package com.smartpolice.biz.alarm.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.alarm.dto.AlarmCreateRequest;
import com.smartpolice.biz.alarm.dto.AlarmCursorQuery;
import com.smartpolice.biz.alarm.dto.AlarmHandleRequest;
import com.smartpolice.biz.alarm.dto.AlarmQuery;
import com.smartpolice.biz.alarm.dto.AlarmUpdateRequest;
import com.smartpolice.biz.alarm.entity.Alarm;
import com.smartpolice.biz.alarm.mapper.AlarmMapper;
import com.smartpolice.biz.alarm.service.AlarmService;
import com.smartpolice.biz.alarm.vo.AlarmExportVO;
import com.smartpolice.biz.alarm.vo.AlarmOptionVO;
import com.smartpolice.biz.alarm.vo.AlarmVO;
import com.smartpolice.biz.place.mapper.PlaceMapper;
import com.smartpolice.common.enums.SensitiveType;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.CursorPage;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.result.ResultCode;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.DateUtils;
import com.smartpolice.common.util.HashUtils;
import com.smartpolice.common.util.MaskUtils;
import com.smartpolice.system.domain.vo.DictItemVO;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.service.CodeGenerator;
import com.smartpolice.system.service.SysDictService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.OutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlarmServiceImpl implements AlarmService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_PROCESSING = "PROCESSING";
    private static final String STATUS_CLOSED = "CLOSED";
    private static final String DEFAULT_SOURCE = "PHONE_110";
    private static final String DEFAULT_LEVEL = "NORMAL";
    /** 导出每批拉取条数，控制在 5000 以内，避免一次性加载全量数据 */
    private static final int EXPORT_BATCH_SIZE = 5000;
    private static final List<String> EXPORT_DICT_TYPES =
            List.of("ALARM_TYPE", "ALARM_SOURCE", "ALARM_LEVEL", "ALARM_STATUS");

    private final AlarmMapper alarmMapper;
    private final PlaceMapper placeMapper;
    private final SysDeptMapper deptMapper;
    private final SysDictService dictService;
    private final CodeGenerator codeGenerator;

    @Override
    public PageResult<AlarmVO> page(AlarmQuery query) {
        normalizeQuery(query);
        Page<Alarm> page = alarmMapper.selectAlarmPage(query.toPage(), query);
        List<AlarmVO> records = new ArrayList<>(page.getRecords().size());
        for (Alarm alarm : page.getRecords()) {
            records.add(AlarmVO.from(alarm));
        }
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public CursorPage<AlarmVO> cursor(AlarmCursorQuery query) {
        normalizeQuery(query);
        LocalDateTime lastTime = parseDateTime(query.getLastTime(), "lastTime");
        boolean hasLastTime = StringUtils.hasText(query.getLastTime());
        boolean hasLastId = query.getLastId() != null;
        if (hasLastTime != hasLastId) {
            throw ServiceException.badRequest("游标参数 lastTime 与 lastId 必须同时提供");
        }
        int size = query.getSize();
        // 多查一条用于判断是否还有下一页，返回前裁掉
        List<Alarm> fetched = alarmMapper.selectAlarmCursor(query, lastTime, query.getLastId(), size + 1);
        boolean hasNext = fetched.size() > size;
        if (hasNext) {
            fetched = new ArrayList<>(fetched.subList(0, size));
        }
        List<AlarmVO> records = new ArrayList<>(fetched.size());
        for (Alarm alarm : fetched) {
            records.add(AlarmVO.from(alarm));
        }
        LocalDateTime nextLastTime = null;
        Long nextLastId = null;
        if (!fetched.isEmpty()) {
            Alarm tail = fetched.get(fetched.size() - 1);
            nextLastTime = tail.getAlarmTime();
            nextLastId = tail.getId();
        }
        return CursorPage.of(records, nextLastTime, nextLastId, hasNext);
    }

    @Override
    public AlarmVO get(Long id) {
        Alarm alarm = alarmMapper.selectAlarmDetail(id);
        if (alarm == null) {
            throw ServiceException.notFound("警情不存在");
        }
        SecurityUtils.assertHandlerVisible(alarm.getDeptId(), alarm.getHandleUserId());
        return AlarmVO.from(alarm);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(AlarmCreateRequest request) {
        Long deptId = resolveDeptId(request.getDeptId());
        if (request.getPlaceId() != null) {
            requirePlace(request.getPlaceId());
        }
        Alarm alarm = new Alarm();
        BeanUtils.copyProperties(request, alarm);
        String phone = normalizeText(request.getReporterPhone());
        alarm.setReporterPhone(phone);
        alarm.setReporterPhoneHash(HashUtils.hash(phone));
        if (!StringUtils.hasText(alarm.getSource())) {
            alarm.setSource(DEFAULT_SOURCE);
        }
        if (!StringUtils.hasText(alarm.getLevel())) {
            alarm.setLevel(DEFAULT_LEVEL);
        }
        alarm.setCode(codeGenerator.nextCode("ALARM"));
        alarm.setStatus(STATUS_PENDING);
        alarm.setIsWarning(0);
        alarm.setDeptId(deptId);
        // 未指定承办人时默认承办人 = 创建人：数据范围「仅本人」按 handle_user_id 过滤，
        // handle_user_id 为空会导致新建者列表看不到、详情/修改/删除/处警全部被拒，办案流程不可用
        alarm.setHandleUserId(SecurityUtils.getUserId());
        alarmMapper.insert(alarm);
        if (request.getPlaceId() != null) {
            int affected = placeMapper.incrementAlarmCount(request.getPlaceId());
            if (affected == 0) {
                // 场所在校验后被并发删除时计数更新影响 0 行，抛错回滚警情插入，避免产生悬空关联
                throw ServiceException.badRequest("关联场所不存在或已删除");
            }
        }
        return alarm.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, AlarmUpdateRequest request) {
        Alarm existing = requireAlarm(id);
        SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getHandleUserId());

        Alarm alarm = new Alarm();
        BeanUtils.copyProperties(request, alarm);
        alarm.setId(id);
        // 编号、状态、预警标记等由系统维护，不接受修改请求覆盖
        alarm.setCode(null);
        alarm.setStatus(null);
        if (request.getDeptId() != null) {
            alarm.setDeptId(resolveDeptId(request.getDeptId()));
        }
        if (!StringUtils.hasText(alarm.getSource())) {
            alarm.setSource(null);
        }
        if (!StringUtils.hasText(alarm.getLevel())) {
            alarm.setLevel(null);
        }
        if (request.getReporterPhone() != null) {
            String phone = normalizeText(request.getReporterPhone());
            alarm.setReporterPhone(phone);
            alarm.setReporterPhoneHash(HashUtils.hash(phone));
        }
        Long oldPlaceId = existing.getPlaceId();
        Long newPlaceId = request.getPlaceId();
        if (newPlaceId != null && !Objects.equals(oldPlaceId, newPlaceId)) {
            requirePlace(newPlaceId);
            if (oldPlaceId != null) {
                placeMapper.decrementAlarmCount(oldPlaceId);
            }
            int affected = placeMapper.incrementAlarmCount(newPlaceId);
            if (affected == 0) {
                throw ServiceException.badRequest("关联场所不存在或已删除");
            }
        }
        alarmMapper.updateById(alarm);
        if (request.isPlaceIdPresent() && newPlaceId == null && oldPlaceId != null) {
            // 显式传 placeId=null 表示解除场所关联；updateById 会忽略 null，需用 SET 显式置空
            alarmMapper.update(null, Wrappers.<Alarm>lambdaUpdate()
                    .eq(Alarm::getId, id)
                    .set(Alarm::getPlaceId, null));
            placeMapper.decrementAlarmCount(oldPlaceId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Alarm existing = requireAlarm(id);
        SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getHandleUserId());
        alarmMapper.deleteById(id);
        if (existing.getPlaceId() != null) {
            placeMapper.decrementAlarmCount(existing.getPlaceId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long id, AlarmHandleRequest request) {
        Alarm existing = requireAlarm(id);
        if (existing.getHandleUserId() == null) {
            // 认领：原记录尚无承办人时按部门口径校验，通过后把承办人指派给当前用户，
            // 使历史空承办人警情可由本部门民警接手；已有承办人时仍按承办人口径校验
            SecurityUtils.assertDeptVisible(existing.getDeptId());
        } else {
            SecurityUtils.assertHandlerVisible(existing.getDeptId(), existing.getHandleUserId());
        }
        if (STATUS_CLOSED.equals(existing.getStatus())) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "警情已结案，不允许继续流转");
        }
        LocalDateTime now = LocalDateTime.now();
        Alarm update = new Alarm();
        update.setId(id);
        update.setHandleUserId(SecurityUtils.getUserId());
        update.setHandleTime(now);
        update.setHandleResult(request.getHandleResult());
        if (Boolean.TRUE.equals(request.getClose())) {
            // 允许 PENDING/PROCESSING 直接结案
            update.setStatus(STATUS_CLOSED);
            update.setCloseTime(now);
        } else {
            update.setStatus(STATUS_PROCESSING);
        }
        // 条件更新：WHERE id = ? AND status = 流转前状态，并发下防止已结案警情被重新处置或状态回退
        int rows = alarmMapper.update(update, Wrappers.<Alarm>lambdaUpdate()
                .eq(Alarm::getId, id)
                .eq(Alarm::getStatus, existing.getStatus()));
        if (rows == 0) {
            throw new ServiceException(ResultCode.STATUS_NOT_ALLOWED, "警情状态已发生变化，请刷新后重试");
        }
    }

    @Override
    public void export(AlarmQuery query, OutputStream outputStream) {
        normalizeQuery(query);
        Map<String, Map<String, String>> dictMaps = loadDictMaps();
        ExcelWriter writer = EasyExcel.write(outputStream, AlarmExportVO.class)
                .autoCloseStream(false)
                .build();
        int total = 0;
        try {
            WriteSheet sheet = EasyExcel.writerSheet("警情列表").build();
            LocalDateTime lastTime = null;
            Long lastId = null;
            while (true) {
                List<Alarm> batch = alarmMapper.selectAlarmCursor(query, lastTime, lastId, EXPORT_BATCH_SIZE);
                if (batch.isEmpty()) {
                    break;
                }
                List<AlarmExportVO> rows = new ArrayList<>(batch.size());
                for (Alarm alarm : batch) {
                    rows.add(toExportRow(alarm, dictMaps));
                }
                writer.write(rows, sheet);
                total += rows.size();
                if (batch.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
                Alarm tail = batch.get(batch.size() - 1);
                lastTime = tail.getAlarmTime();
                lastId = tail.getId();
            }
        } finally {
            writer.finish();
        }
        log.info("警情导出完成，共 {} 条", total);
    }

    @Override
    public List<AlarmOptionVO> options() {
        return alarmMapper.selectAlarmOptions();
    }

    /**
     * 统一整理查询条件：解析时间字符串、把 onlyMine 翻译成当前登录人的处警人过滤。
     * 放在服务层是为了让查询 DTO 的时间参数兼容多种格式（JSON 输出格式/ISO/日期）。
     */
    private void normalizeQuery(AlarmQuery query) {
        query.setBeginTimeValue(parseDateTime(query.getBeginTime(), "beginTime"));
        query.setEndTimeValue(parseDateTime(query.getEndTime(), "endTime"));
        query.setHandleUserId(Boolean.TRUE.equals(query.getOnlyMine()) ? SecurityUtils.getUserId() : null);
    }

    private LocalDateTime parseDateTime(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDateTime.parse(text, DateUtils.DATE_TIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试其他格式
        }
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException ignored) {
            // 继续尝试日期格式
        }
        try {
            return LocalDate.parse(text, DateUtils.DATE).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw ServiceException.badRequest(fieldName + " 时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    private Long resolveDeptId(Long requestDeptId) {
        if (requestDeptId != null) {
            SecurityUtils.assertDeptVisible(requestDeptId);
            if (deptMapper.selectById(requestDeptId) == null) {
                throw ServiceException.badRequest("所属部门不存在");
            }
            return requestDeptId;
        }
        Long deptId = SecurityUtils.getDeptId();
        if (deptId == null) {
            throw ServiceException.badRequest("当前登录用户未配置所属部门");
        }
        return deptId;
    }

    private Alarm requireAlarm(Long id) {
        Alarm alarm = alarmMapper.selectById(id);
        if (alarm == null) {
            throw ServiceException.notFound("警情不存在");
        }
        return alarm;
    }

    private void requirePlace(Long placeId) {
        AlarmMapper.OwnershipRef owner = alarmMapper.selectPlaceOwnership(placeId);
        if (owner == null) {
            throw ServiceException.badRequest("关联场所不存在");
        }
        // 场所按创建人口径校验，避免通过警情关联接口探测其他部门或他人创建的场所
        SecurityUtils.assertCreatorVisible(owner.getDeptId(), owner.getCreateBy());
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private Map<String, Map<String, String>> loadDictMaps() {
        Map<String, Map<String, String>> result = new HashMap<>();
        for (String typeCode : EXPORT_DICT_TYPES) {
            Map<String, String> itemMap = new HashMap<>();
            for (DictItemVO item : dictService.itemsByTypeCode(typeCode)) {
                itemMap.put(item.getCode(), item.getName());
            }
            result.put(typeCode, itemMap);
        }
        return result;
    }

    private AlarmExportVO toExportRow(Alarm alarm, Map<String, Map<String, String>> dictMaps) {
        AlarmExportVO vo = new AlarmExportVO();
        vo.setCode(alarm.getCode());
        vo.setTitle(alarm.getTitle());
        vo.setAlarmTypeName(dictName(dictMaps, "ALARM_TYPE", alarm.getAlarmType()));
        vo.setAlarmTimeText(DateUtils.format(alarm.getAlarmTime()));
        vo.setPlaceName(alarm.getPlaceName());
        vo.setAddress(alarm.getAddress());
        vo.setReporter(alarm.getReporter());
        // Excel 不走 Jackson 序列化器，导出时手动按手机号规则脱敏
        vo.setReporterPhone(MaskUtils.mask(SensitiveType.PHONE, alarm.getReporterPhone()));
        vo.setSourceName(dictName(dictMaps, "ALARM_SOURCE", alarm.getSource()));
        vo.setLevelName(dictName(dictMaps, "ALARM_LEVEL", alarm.getLevel()));
        vo.setStatusName(dictName(dictMaps, "ALARM_STATUS", alarm.getStatus()));
        vo.setDeptName(alarm.getDeptName());
        vo.setHandleUserName(alarm.getHandleUserName());
        vo.setHandleTimeText(DateUtils.format(alarm.getHandleTime()));
        vo.setHandleResult(alarm.getHandleResult());
        vo.setCloseTimeText(DateUtils.format(alarm.getCloseTime()));
        vo.setCreateBy(alarm.getCreateBy());
        vo.setCreateTimeText(DateUtils.format(alarm.getCreateTime()));
        vo.setRemark(alarm.getRemark());
        return vo;
    }

    private String dictName(Map<String, Map<String, String>> dictMaps, String typeCode, String code) {
        if (code == null) {
            return null;
        }
        Map<String, String> itemMap = dictMaps.get(typeCode);
        return itemMap == null ? code : itemMap.getOrDefault(code, code);
    }
}
