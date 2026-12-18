package com.smartpolice.biz.person.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 人员分页/导出查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PersonQuery extends PageQuery {

    /** 人员编号（模糊） */
    private String code;

    /** 姓名（模糊） */
    private String name;

    /** 身份证号（精确匹配，服务层换算成摘要后走 id_number_hash） */
    private String idNumber;

    /** 手机号（精确匹配，服务层换算成摘要后走 phone_hash） */
    private String phone;

    private String personType;
    private String riskLevel;
    private Long deptId;

    /** 身份证号摘要，仅由服务层按 idNumber 计算填充，不接受前端直接传值 */
    private String idNumberHash;

    /** 手机号摘要，仅由服务层按 phone 计算填充，不接受前端直接传值 */
    private String phoneHash;
}
