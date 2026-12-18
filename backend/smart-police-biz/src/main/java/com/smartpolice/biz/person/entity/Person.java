package com.smartpolice.biz.person.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import com.smartpolice.common.handler.AesStringTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 人员信息。
 * <p>身份证号、手机号在库中以 AES 密文保存，因此必须开启 autoResultMap 并在字段上声明
 * {@link AesStringTypeHandler}，MyBatis-Plus 内置方法才能自动加解密；
 * 精确查询与查重只走对应的摘要列 {@code idNumberHash} / {@code phoneHash}，
 * 严禁对密文列做等值或模糊匹配。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "biz_person", autoResultMap = true)
public class Person extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;
    private String gender;

    /** 身份证号（AES 密文落库，读取自动解密） */
    @TableField(typeHandler = AesStringTypeHandler.class)
    private String idNumber;

    /** 身份证号 HMAC 摘要，用于精确查询与查重 */
    private String idNumberHash;

    /** 联系电话（AES 密文落库，读取自动解密） */
    @TableField(typeHandler = AesStringTypeHandler.class)
    private String phone;

    /** 联系电话 HMAC 摘要，用于精确查询与查重 */
    private String phoneHash;

    private String personType;
    private String address;
    private String riskLevel;
    private Long deptId;

    /** 管辖部门名称（列表/详情查询时关联，不落库） */
    @TableField(exist = false)
    private String deptName;
}
