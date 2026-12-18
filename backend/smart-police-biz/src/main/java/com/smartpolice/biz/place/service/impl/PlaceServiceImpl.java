package com.smartpolice.biz.place.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.exception.ExcelAnalysisException;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.place.dto.PlaceCreateRequest;
import com.smartpolice.biz.place.dto.PlaceImportRow;
import com.smartpolice.biz.place.dto.PlaceQuery;
import com.smartpolice.biz.place.dto.PlaceUpdateRequest;
import com.smartpolice.biz.place.entity.Place;
import com.smartpolice.biz.place.mapper.PlaceMapper;
import com.smartpolice.biz.place.service.PlaceService;
import com.smartpolice.biz.place.vo.PlaceImportErrorVO;
import com.smartpolice.biz.place.vo.PlaceImportResultVO;
import com.smartpolice.biz.place.vo.PlaceVO;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.system.domain.vo.DictItemVO;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.service.CodeGenerator;
import com.smartpolice.system.service.SysDictService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlaceServiceImpl implements PlaceService {

    private static final String DEFAULT_RISK_LEVEL = "LOW";
    private static final String DICT_PLACE_TYPE = "PLACE_TYPE";
    private static final String DICT_RISK_LEVEL = "RISK_LEVEL";
    /** 单次导入允许的最大数据行数，避免超大文件占用过多内存与数据库连接 */
    private static final int MAX_IMPORT_ROWS = 5000;
    /** 导入分批提交大小：每批独立事务，失败批次不拖累已成功提交的批次 */
    private static final int IMPORT_BATCH_SIZE = 300;

    private final PlaceMapper placeMapper;
    private final SysDeptMapper deptMapper;
    private final SysDictService dictService;
    private final CodeGenerator codeGenerator;
    private final PlatformTransactionManager transactionManager;

    @Override
    public PageResult<PlaceVO> page(PlaceQuery query) {
        Page<Place> page = placeMapper.selectPlacePage(query.toPage(), query);
        List<PlaceVO> records = new ArrayList<>(page.getRecords().size());
        for (Place place : page.getRecords()) {
            records.add(PlaceVO.from(place));
        }
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<PlaceVO> all() {
        List<Place> places = placeMapper.selectPlaceAll();
        List<PlaceVO> list = new ArrayList<>(places.size());
        for (Place place : places) {
            list.add(PlaceVO.from(place));
        }
        return list;
    }

    @Override
    public PlaceVO get(Long id) {
        Place place = placeMapper.selectPlaceDetail(id);
        if (place == null) {
            throw ServiceException.notFound("场所不存在");
        }
        SecurityUtils.assertCreatorVisible(place.getDeptId(), place.getCreateBy());
        return PlaceVO.from(place);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PlaceCreateRequest request) {
        Long deptId = resolveDeptId(request.getDeptId());
        Place place = new Place();
        BeanUtils.copyProperties(request, place);
        place.setCode(codeGenerator.nextCode("PLACE"));
        place.setDeptId(deptId);
        if (!StringUtils.hasText(place.getRiskLevel())) {
            place.setRiskLevel(DEFAULT_RISK_LEVEL);
        }
        if (place.getIsKey() == null) {
            place.setIsKey(0);
        }
        if (!StringUtils.hasText(place.getStatus())) {
            place.setStatus(CommonConstants.STATUS_NORMAL);
        }
        if (!StringUtils.hasText(place.getManager())) {
            place.setManager(null);
        }
        if (!StringUtils.hasText(place.getPhone())) {
            place.setPhone(null);
        }
        place.setAlarmCount(0);
        placeMapper.insert(place);
        return place.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, PlaceUpdateRequest request) {
        Place existing = requirePlace(id);
        SecurityUtils.assertCreatorVisible(existing.getDeptId(), existing.getCreateBy());

        Place place = new Place();
        BeanUtils.copyProperties(request, place);
        place.setId(id);
        // 编号、警情计数由系统维护
        place.setCode(null);
        place.setAlarmCount(null);
        if (request.getDeptId() != null) {
            place.setDeptId(resolveDeptId(request.getDeptId()));
        }
        if (!StringUtils.hasText(place.getRiskLevel())) {
            place.setRiskLevel(null);
        }
        if (!StringUtils.hasText(place.getStatus())) {
            place.setStatus(null);
        }
        if (!StringUtils.hasText(place.getManager())) {
            place.setManager(null);
        }
        if (!StringUtils.hasText(place.getPhone())) {
            place.setPhone(null);
        }
        placeMapper.updateById(place);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Place existing = requirePlace(id);
        SecurityUtils.assertCreatorVisible(existing.getDeptId(), existing.getCreateBy());
        // 删除前对场所行加锁，与警情新增/改挂时对 alarm_count 的更新串行化：
        // 并发新增警情要么在删除前完成计数提交（此处能查到引用并拒绝删除），要么在删除后更新 0 行而回滚
        if (placeMapper.lockById(id) == null) {
            // 并发删除已先一步移除记录，按已删除返回
            return;
        }
        if (placeMapper.countAlarmRefs(id) > 0) {
            throw ServiceException.badRequest("该场所已被警情引用，无法删除");
        }
        if (placeMapper.countCaseRefs(id) > 0) {
            throw ServiceException.badRequest("该场所已被案件引用，无法删除");
        }
        placeMapper.deleteById(id);
    }

    @Override
    public PlaceImportResultVO importExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ServiceException.badRequest("导入文件不能为空");
        }
        Long deptId = SecurityUtils.getDeptId();
        if (deptId == null) {
            throw ServiceException.badRequest("当前登录用户未配置所属部门");
        }
        // 字典读取在解析前完成，便于逐行校验时不再反复查询字典
        ImportState state = new ImportState(
                deptId,
                loadDictCodes(DICT_PLACE_TYPE),
                loadDictCodeAndNameMap(DICT_RISK_LEVEL));

        // 解析与校验放在事务外：每批由 TransactionTemplate 独立提交，坏行/坏批不影响已成功批次
        List<PendingRow> pending = new ArrayList<>(IMPORT_BATCH_SIZE);
        PlaceImportListener listener = new PlaceImportListener(MAX_IMPORT_ROWS, (rowNum, row) -> {
            state.total++;
            pending.add(new PendingRow(rowNum, row));
            if (pending.size() >= IMPORT_BATCH_SIZE) {
                flushBatch(pending, state);
            }
        });
        try (InputStream in = file.getInputStream()) {
            EasyExcel.read(in, PlaceImportRow.class, listener)
                    .sheet()
                    .headRowNumber(1)
                    .doRead();
        } catch (IOException e) {
            throw ServiceException.badRequest("导入文件读取失败");
        } catch (ExcelAnalysisException e) {
            // EasyExcel 会把监听器 interrupt（行数超限/表头缺列）统一包装成 ExcelAnalysisException，
            // 不能在 catch 里先报通用解析失败：必须先看监听器标记，把缺列/超限还原成明确提示，
            // 其余解析异常才归为文件结构问题
            if (listener.isRowLimitExceeded() || !listener.isTemplateValid()) {
                throw interruptedError(listener);
            }
            throw ServiceException.badRequest("导入文件解析失败，请使用标准模板");
        }
        if (listener.isRowLimitExceeded() || !listener.isTemplateValid()) {
            throw interruptedError(listener);
        }
        if (!pending.isEmpty()) {
            flushBatch(pending, state);
        }

        PlaceImportResultVO result = new PlaceImportResultVO();
        result.setTotal(state.total);
        result.setSuccessCount(state.successCount);
        result.setFailCount(state.errors.size());
        result.setErrors(state.errors);
        return result;
    }

    private ServiceException interruptedError(PlaceImportListener listener) {
        if (listener.isRowLimitExceeded()) {
            return ServiceException.badRequest("单次导入最多支持 " + MAX_IMPORT_ROWS + " 行，请拆分文件后重试");
        }
        return ServiceException.badRequest(
                "导入模板不正确，缺少列：" + String.join("、", listener.getMissingHeaders()));
    }

    /**
     * 校验并分批提交一批导入行。
     * 校验在事务外完成；每批插入使用独立事务，批次失败时回退为逐行独立事务，
     * 把真正失败的行隔离出来，保证成功/失败分别统计且失败行不影响已成功批次。
     */
    private void flushBatch(List<PendingRow> batch, ImportState state) {
        try {
            Set<String> batchNames = new LinkedHashSet<>();
            for (PendingRow pending : batch) {
                String name = trimToNull(pending.row.getName());
                if (name != null) {
                    batchNames.add(name);
                }
            }
            Set<String> existingNames = loadExistingNames(batchNames);

            List<Place> places = new ArrayList<>();
            List<Integer> rowNums = new ArrayList<>();
            for (PendingRow pending : batch) {
                List<String> rowErrors = new ArrayList<>();
                Place place = validateRow(pending.row, state, existingNames, rowErrors);
                if (!rowErrors.isEmpty()) {
                    state.errors.add(new PlaceImportErrorVO(pending.rowNum, String.join("；", rowErrors)));
                    continue;
                }
                places.add(place);
                rowNums.add(pending.rowNum);
            }
            if (places.isEmpty()) {
                return;
            }
            try {
                newTemplate().executeWithoutResult(status -> {
                    for (Place place : places) {
                        placeMapper.insert(place);
                    }
                });
                state.successCount += places.size();
            } catch (Exception batchEx) {
                // 整批回滚后改为逐行独立事务，隔离坏行
                log.warn("场所导入第 {} 行起的批次提交失败，改为逐行提交: {}",
                        rowNums.get(0), batchEx.getMessage());
                insertRowByRow(places, rowNums, state);
            }
        } finally {
            batch.clear();
        }
    }

    private void insertRowByRow(List<Place> places, List<Integer> rowNums, ImportState state) {
        for (int i = 0; i < places.size(); i++) {
            Place place = places.get(i);
            int rowNum = rowNums.get(i);
            // 失败批次可能已给实体回填过主键，逐行重试前清空，避免带着旧主键重复插入
            place.setId(null);
            try {
                newTemplate().executeWithoutResult(status -> placeMapper.insert(place));
                state.successCount++;
            } catch (Exception rowEx) {
                state.errors.add(new PlaceImportErrorVO(rowNum, "保存失败，请检查数据后重试"));
                log.warn("场所导入第 {} 行保存失败: {}", rowNum, rowEx.getMessage());
            }
        }
    }

    private TransactionTemplate newTemplate() {
        return new TransactionTemplate(transactionManager);
    }

    /**
     * 单行校验并构造待插入实体；校验失败时把原因写入 rowErrors 并返回 null。
     */
    private Place validateRow(PlaceImportRow row, ImportState state, Set<String> existingNames,
                              List<String> rowErrors) {
        String name = trimToNull(row.getName());
        if (name == null) {
            rowErrors.add("场所名称不能为空");
        } else {
            if (name.length() > 100) {
                rowErrors.add("场所名称长度不能超过 100");
            }
            if (!state.seenNames.add(name)) {
                rowErrors.add("场所名称在文件中重复: " + name);
            } else if (existingNames.contains(name)) {
                rowErrors.add("场所名称已存在: " + name);
            }
        }

        String placeType = trimToNull(row.getPlaceType());
        if (placeType == null) {
            rowErrors.add("场所类别不能为空");
        } else if (!state.validPlaceTypes.contains(placeType)) {
            rowErrors.add("场所类别不合法（须为字典 PLACE_TYPE 的编码）: " + placeType);
        }

        String address = trimToNull(row.getAddress());
        if (address == null) {
            rowErrors.add("详细地址不能为空");
        } else if (address.length() > 255) {
            rowErrors.add("详细地址长度不能超过 255");
        }

        BigDecimal longitude = parseDecimal(row.getLongitude(), "经度", rowErrors);
        BigDecimal latitude = parseDecimal(row.getLatitude(), "纬度", rowErrors);

        String manager = trimToNull(row.getManager());
        if (manager != null && manager.length() > 50) {
            rowErrors.add("负责人长度不能超过 50");
        }
        String phone = trimToNull(row.getPhone());
        if (phone != null && phone.length() > 20) {
            rowErrors.add("联系电话长度不能超过 20");
        }
        String remark = trimToNull(row.getRemark());
        if (remark != null && remark.length() > 500) {
            rowErrors.add("备注长度不能超过 500");
        }

        String riskRaw = trimToNull(row.getRiskLevel());
        String riskLevel = DEFAULT_RISK_LEVEL;
        if (riskRaw != null) {
            String resolved = state.riskLevelMap.get(riskRaw);
            if (resolved == null) {
                resolved = state.riskLevelMap.get(riskRaw.toUpperCase());
            }
            if (resolved == null) {
                rowErrors.add("风险等级不合法: " + riskRaw);
            } else {
                riskLevel = resolved;
            }
        }

        Integer isKey = parseIsKey(row.getIsKey(), rowErrors);

        if (!rowErrors.isEmpty()) {
            return null;
        }

        Place place = new Place();
        place.setCode(codeGenerator.nextCode("PLACE"));
        place.setName(name);
        place.setPlaceType(placeType);
        place.setAddress(address);
        place.setLongitude(longitude);
        place.setLatitude(latitude);
        place.setManager(manager);
        place.setPhone(phone);
        place.setRiskLevel(riskLevel);
        place.setIsKey(isKey == null ? 0 : isKey);
        place.setAlarmCount(0);
        place.setDeptId(state.deptId);
        place.setStatus(CommonConstants.STATUS_NORMAL);
        place.setRemark(remark);
        return place;
    }

    /** 导入过程的可变状态，方法内创建避免单例 Service 持有请求数据 */
    private static final class ImportState {
        private final Long deptId;
        private final Set<String> validPlaceTypes;
        private final Map<String, String> riskLevelMap;
        /** 文件内已出现过的名称（跨批次保留，用于文件内判重） */
        private final Set<String> seenNames = new HashSet<>();
        private final List<PlaceImportErrorVO> errors = new ArrayList<>();
        private int total;
        private int successCount;

        private ImportState(Long deptId, Set<String> validPlaceTypes, Map<String, String> riskLevelMap) {
            this.deptId = deptId;
            this.validPlaceTypes = validPlaceTypes;
            this.riskLevelMap = riskLevelMap;
        }
    }

    private static final class PendingRow {
        private final int rowNum;
        private final PlaceImportRow row;

        private PendingRow(int rowNum, PlaceImportRow row) {
            this.rowNum = rowNum;
            this.row = row;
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

    private Place requirePlace(Long id) {
        Place place = placeMapper.selectById(id);
        if (place == null) {
            throw ServiceException.notFound("场所不存在");
        }
        return place;
    }

    private Set<String> loadDictCodes(String typeCode) {
        Set<String> codes = new HashSet<>();
        for (DictItemVO item : dictService.itemsByTypeCode(typeCode)) {
            if (item.getCode() != null) {
                codes.add(item.getCode().trim());
            }
        }
        return codes;
    }

    /**
     * 字典 code/name 都映射到编码，导入时既接受编码也接受中文名（如 LOW / 低）。
     */
    private Map<String, String> loadDictCodeAndNameMap(String typeCode) {
        Map<String, String> map = new HashMap<>();
        for (DictItemVO item : dictService.itemsByTypeCode(typeCode)) {
            if (item.getCode() == null) {
                continue;
            }
            String code = item.getCode().trim();
            map.put(code, code);
            map.put(code.toUpperCase(), code);
            if (item.getName() != null) {
                map.put(item.getName().trim(), code);
            }
        }
        return map;
    }

    /**
     * 查询本批名称中已存在的场所名称。Mapper 方法带 @DataScope，
     * 只比对学生当前可见范围内的场所，避免通过「名称已存在」报错探测其他部门数据。
     */
    private Set<String> loadExistingNames(Collection<String> names) {
        if (names == null || names.isEmpty()) {
            return new HashSet<>();
        }
        return new HashSet<>(placeMapper.selectExistingNames(new ArrayList<>(names)));
    }

    private BigDecimal parseDecimal(String value, String fieldName, List<String> errors) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            errors.add(fieldName + "格式不正确: " + text);
            return null;
        }
    }

    private Integer parseIsKey(String value, List<String> errors) {
        String text = trimToNull(value);
        if (text == null) {
            return 0;
        }
        if ("是".equals(text) || "1".equals(text) || "true".equalsIgnoreCase(text)) {
            return 1;
        }
        if ("否".equals(text) || "0".equals(text) || "false".equalsIgnoreCase(text)) {
            return 0;
        }
        errors.add("是否重点关注只能填写是/否或1/0");
        return null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
