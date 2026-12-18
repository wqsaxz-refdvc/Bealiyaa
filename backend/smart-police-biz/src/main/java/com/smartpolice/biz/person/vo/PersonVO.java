package com.smartpolice.biz.person.vo;

import com.smartpolice.biz.person.entity.Person;
import com.smartpolice.common.annotation.Sensitive;
import com.smartpolice.common.enums.SensitiveType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 人员展示对象。
 * <p>身份证号、手机号、住址按当前登录人是否拥有 person:sensitive 权限决定输出明文或掩码。</p>
 */
@Data
public class PersonVO {

    private Long id;
    private String code;
    private String name;
    private String gender;

    @Sensitive(type = SensitiveType.ID_CARD, permission = "person:sensitive")
    private String idNumber;

    @Sensitive(type = SensitiveType.PHONE, permission = "person:sensitive")
    private String phone;

    private String personType;

    @Sensitive(type = SensitiveType.ADDRESS, permission = "person:sensitive")
    private String address;

    private String riskLevel;
    private Long deptId;
    private String deptName;
    private String remark;
    private LocalDateTime createTime;

    public static PersonVO from(Person person) {
        PersonVO vo = new PersonVO();
        vo.setId(person.getId());
        vo.setCode(person.getCode());
        vo.setName(person.getName());
        vo.setGender(person.getGender());
        vo.setIdNumber(person.getIdNumber());
        vo.setPhone(person.getPhone());
        vo.setPersonType(person.getPersonType());
        vo.setAddress(person.getAddress());
        vo.setRiskLevel(person.getRiskLevel());
        vo.setDeptId(person.getDeptId());
        vo.setDeptName(person.getDeptName());
        vo.setRemark(person.getRemark());
        vo.setCreateTime(person.getCreateTime());
        return vo;
    }
}
