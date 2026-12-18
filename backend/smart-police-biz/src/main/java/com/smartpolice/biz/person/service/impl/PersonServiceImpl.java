package com.smartpolice.biz.person.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.person.dto.PersonCreateRequest;
import com.smartpolice.biz.person.dto.PersonQuery;
import com.smartpolice.biz.person.dto.PersonUpdateRequest;
import com.smartpolice.biz.person.entity.Person;
import com.smartpolice.biz.person.mapper.PersonMapper;
import com.smartpolice.biz.person.service.PersonService;
import com.smartpolice.biz.person.vo.PersonExportRow;
import com.smartpolice.biz.person.vo.PersonVO;
import com.smartpolice.common.enums.SensitiveType;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.HashUtils;
import com.smartpolice.common.util.MaskUtils;
import com.smartpolice.system.domain.entity.SysDept;
import com.smartpolice.system.domain.vo.DictItemVO;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.service.CodeGenerator;
import com.smartpolice.system.service.SysDictService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PersonServiceImpl implements PersonService {

    private static final String DEFAULT_GENDER = "0";
    private static final String DEFAULT_RISK_LEVEL = "LOW";
    /** 导出每批条数：单批不宜过大，避免一次性占用过多内存 */
    private static final int EXPORT_BATCH_SIZE = 5000;
    private static final DateTimeFormatter EXPORT_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final PersonMapper personMapper;
    private final SysDeptMapper deptMapper;
    private final CodeGenerator codeGenerator;
    private final SysDictService dictService;

    @Override
    public PageResult<PersonVO> page(PersonQuery query) {
        fillSensitiveHash(query);
        Page<Person> page = personMapper.selectPersonPage(query.toPage(), query);
        List<PersonVO> records = page.getRecords().stream().map(PersonVO::from).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public PersonVO get(Long id) {
        Person person = personMapper.selectById(id);
        if (person == null) {
            throw ServiceException.notFound("人员不存在");
        }
        SecurityUtils.assertCreatorVisible(person.getDeptId(), person.getCreateBy());
        fillDeptName(person);
        return PersonVO.from(person);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PersonCreateRequest request) {
        Long deptId = resolveDeptForCreate(request.getDeptId());

        String idNumber = normalizeIdNumber(request.getIdNumber());
        String idNumberHash = null;
        if (idNumber != null) {
            idNumberHash = HashUtils.hash(idNumber);
            if (personMapper.countByIdNumberHash(idNumberHash, null) > 0) {
                throw ServiceException.conflict("身份证号已存在");
            }
        }
        String phone = normalizePhone(request.getPhone());
        String phoneHash = null;
        if (phone != null) {
            phoneHash = HashUtils.hash(phone);
            if (personMapper.countByPhoneHash(phoneHash, null) > 0) {
                throw ServiceException.conflict("手机号已存在");
            }
        }

        Person person = new Person();
        BeanUtils.copyProperties(request, person);
        person.setCode(codeGenerator.nextCode("PERSON"));
        person.setIdNumber(idNumber);
        person.setIdNumberHash(idNumberHash);
        person.setPhone(phone);
        person.setPhoneHash(phoneHash);
        person.setGender(StringUtils.hasText(request.getGender()) ? request.getGender() : DEFAULT_GENDER);
        person.setRiskLevel(StringUtils.hasText(request.getRiskLevel()) ? request.getRiskLevel() : DEFAULT_RISK_LEVEL);
        person.setDeptId(deptId);
        personMapper.insert(person);
        return person.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, PersonUpdateRequest request) {
        Person existing = personMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("人员不存在");
        }
        SecurityUtils.assertCreatorVisible(existing.getDeptId(), existing.getCreateBy());

        Person update = new Person();
        update.setId(id);
        update.setName(request.getName());
        update.setPersonType(request.getPersonType());
        update.setAddress(request.getAddress());
        update.setRemark(request.getRemark());
        if (StringUtils.hasText(request.getGender())) {
            update.setGender(request.getGender());
        }
        if (StringUtils.hasText(request.getRiskLevel())) {
            update.setRiskLevel(request.getRiskLevel());
        }
        if (request.getDeptId() != null) {
            requireDept(request.getDeptId());
            SecurityUtils.assertDeptVisible(request.getDeptId());
            update.setDeptId(request.getDeptId());
        }

        // 身份证号：为空保持原值；与库中一致时不重算摘要也不查重，避免误判重复
        String newIdNumber = normalizeIdNumber(request.getIdNumber());
        if (newIdNumber != null && !newIdNumber.equals(normalizeIdNumber(existing.getIdNumber()))) {
            String hash = HashUtils.hash(newIdNumber);
            if (personMapper.countByIdNumberHash(hash, id) > 0) {
                throw ServiceException.conflict("身份证号已存在");
            }
            update.setIdNumber(newIdNumber);
            update.setIdNumberHash(hash);
        }

        // 手机号同上
        String newPhone = normalizePhone(request.getPhone());
        if (newPhone != null && !newPhone.equals(normalizePhone(existing.getPhone()))) {
            String hash = HashUtils.hash(newPhone);
            if (personMapper.countByPhoneHash(hash, id) > 0) {
                throw ServiceException.conflict("手机号已存在");
            }
            update.setPhone(newPhone);
            update.setPhoneHash(hash);
        }

        personMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Person existing = personMapper.selectById(id);
        if (existing == null) {
            return;
        }
        SecurityUtils.assertCreatorVisible(existing.getDeptId(), existing.getCreateBy());
        if (personMapper.countCaseRelation(id) > 0) {
            throw ServiceException.badRequest("该人员已被案件关联，无法删除");
        }
        personMapper.deleteById(id);
    }

    @Override
    public void export(PersonQuery query, OutputStream outputStream) {
        fillSensitiveHash(query);
        Map<String, String> genderNames = dictNames("GENDER");
        Map<String, String> personTypeNames = dictNames("PERSON_TYPE");
        Map<String, String> riskLevelNames = dictNames("RISK_LEVEL");

        ExcelWriter writer = EasyExcel.write(outputStream, PersonExportRow.class)
                .autoCloseStream(false)
                .build();
        WriteSheet sheet = EasyExcel.writerSheet("人员数据").build();
        try {
            long lastId = 0L;
            boolean wroteAny = false;
            while (true) {
                List<Person> batch = personMapper.selectExportBatch(query, lastId, EXPORT_BATCH_SIZE);
                if (batch.isEmpty()) {
                    // 没有任何数据时也写出表头，保证导出文件可打开
                    if (!wroteAny) {
                        writer.write(Collections.emptyList(), sheet);
                    }
                    break;
                }
                List<PersonExportRow> rows = new ArrayList<>(batch.size());
                for (Person person : batch) {
                    rows.add(toExportRow(person, genderNames, personTypeNames, riskLevelNames));
                }
                writer.write(rows, sheet);
                wroteAny = true;
                lastId = batch.get(batch.size() - 1).getId();
                if (batch.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
        } finally {
            writer.finish();
        }
    }

    /** 把查询条件里的身份证号、手机号明文换算成摘要，清掉前端可能直接传入的摘要值 */
    private void fillSensitiveHash(PersonQuery query) {
        query.setIdNumberHash(HashUtils.hash(normalizeIdNumber(query.getIdNumber())));
        query.setPhoneHash(HashUtils.hash(normalizePhone(query.getPhone())));
    }

    private void fillDeptName(Person person) {
        if (person.getDeptId() == null) {
            return;
        }
        SysDept dept = deptMapper.selectById(person.getDeptId());
        person.setDeptName(dept == null ? null : dept.getName());
    }

    private Long resolveDeptForCreate(Long deptId) {
        Long target = deptId == null ? SecurityUtils.getDeptId() : deptId;
        if (target == null) {
            throw ServiceException.badRequest("所属部门不能为空");
        }
        requireDept(target);
        SecurityUtils.assertDeptVisible(target);
        return target;
    }

    private void requireDept(Long deptId) {
        if (deptMapper.selectById(deptId) == null) {
            throw ServiceException.badRequest("所属部门不存在");
        }
    }

    /** 身份证号统一去空格并转大写，保证摘要计算与查询口径一致 */
    private static String normalizeIdNumber(String idNumber) {
        return StringUtils.hasText(idNumber) ? idNumber.trim().toUpperCase(Locale.ROOT) : null;
    }

    private static String normalizePhone(String phone) {
        return StringUtils.hasText(phone) ? phone.trim() : null;
    }

    /**
     * 字典「编码/值 → 中文名」映射。性别在库中存 0/1/2（对应字典项 value），
     * 其他字典存英文编码（对应字典项 code），这里两种键都放入，导出时无需区分。
     */
    private Map<String, String> dictNames(String typeCode) {
        Map<String, String> names = new HashMap<>();
        for (DictItemVO item : dictService.itemsByTypeCode(typeCode)) {
            if (item.getCode() != null) {
                names.put(item.getCode(), item.getName());
            }
            if (item.getValue() != null) {
                names.putIfAbsent(item.getValue(), item.getName());
            }
        }
        return names;
    }

    private PersonExportRow toExportRow(Person person,
                                        Map<String, String> genderNames,
                                        Map<String, String> personTypeNames,
                                        Map<String, String> riskLevelNames) {
        PersonExportRow row = new PersonExportRow();
        row.setCode(person.getCode());
        row.setName(person.getName());
        row.setGender(genderNames.getOrDefault(person.getGender(), person.getGender()));
        row.setIdNumber(MaskUtils.mask(SensitiveType.ID_CARD, person.getIdNumber()));
        row.setPhone(MaskUtils.mask(SensitiveType.PHONE, person.getPhone()));
        row.setPersonType(personTypeNames.getOrDefault(person.getPersonType(), person.getPersonType()));
        row.setAddress(MaskUtils.mask(SensitiveType.ADDRESS, person.getAddress()));
        row.setRiskLevel(riskLevelNames.getOrDefault(person.getRiskLevel(), person.getRiskLevel()));
        row.setDeptName(person.getDeptName());
        row.setCreateTime(person.getCreateTime() == null
                ? null : person.getCreateTime().format(EXPORT_TIME_FORMATTER));
        row.setRemark(person.getRemark());
        return row;
    }
}
