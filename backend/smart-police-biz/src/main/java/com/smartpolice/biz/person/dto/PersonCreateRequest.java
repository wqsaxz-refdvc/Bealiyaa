package com.smartpolice.biz.person.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增人员请求。
 */
@Data
public class PersonCreateRequest {

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名长度不能超过 50")
    private String name;

    /** 性别：0未知 1男 2女，不传默认 0 */
    @Pattern(regexp = "^$|^[012]$", message = "性别取值不正确")
    private String gender;

    /** 身份证号，18 位校验；不传或传空表示不登记 */
    @Pattern(regexp = "^$|^[1-9]\\d{5}(18|19|20)\\d{2}((0[1-9])|(1[0-2]))(([0-2][1-9])|10|20|30|31)\\d{3}[0-9Xx]$",
            message = "身份证号格式不正确")
    private String idNumber;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "人员类别不能为空")
    @Size(max = 32, message = "人员类别长度不能超过 32")
    private String personType;

    @Size(max = 255, message = "住址长度不能超过 255")
    private String address;

    /** 风险等级（字典 RISK_LEVEL），不传默认 LOW */
    @Size(max = 16, message = "风险等级长度不能超过 16")
    private String riskLevel;

    /** 管辖部门，不传时默认取当前登录人部门 */
    private Long deptId;

    @Size(max = 500, message = "备注长度不能超过 500")
    private String remark;
}
