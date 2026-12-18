package com.smartpolice.biz.cases.vo;

import com.smartpolice.biz.cases.entity.Case;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 案件展示对象。
 */
@Data
public class CaseVO {

    private Long id;
    private String code;
    private String name;
    private String caseType;
    private LocalDateTime filingTime;
    private String status;
    private Long alarmId;
    private String alarmCode;
    private Long placeId;
    private String placeName;
    private Long deptId;
    private String deptName;
    private Long officerId;
    private String officerName;
    private BigDecimal amount;
    private String description;
    private LocalDateTime closeTime;

    /** 关联人员，仅详情返回 */
    private List<CasePersonVO> persons;

    private String remark;
    private LocalDateTime createTime;

    public static CaseVO from(Case entity, List<CasePersonVO> persons) {
        CaseVO vo = new CaseVO();
        vo.setId(entity.getId());
        vo.setCode(entity.getCode());
        vo.setName(entity.getName());
        vo.setCaseType(entity.getCaseType());
        vo.setFilingTime(entity.getFilingTime());
        vo.setStatus(entity.getStatus());
        vo.setAlarmId(entity.getAlarmId());
        vo.setAlarmCode(entity.getAlarmCode());
        vo.setPlaceId(entity.getPlaceId());
        vo.setPlaceName(entity.getPlaceName());
        vo.setDeptId(entity.getDeptId());
        vo.setDeptName(entity.getDeptName());
        vo.setOfficerId(entity.getOfficerId());
        vo.setOfficerName(entity.getOfficerName());
        vo.setAmount(entity.getAmount());
        vo.setDescription(entity.getDescription());
        vo.setCloseTime(entity.getCloseTime());
        vo.setPersons(persons);
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}
