package com.smartpolice.biz.alarm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import com.smartpolice.common.handler.AesStringTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 警情。
 *
 * <p>报警人电话落库时由 {@link AesStringTypeHandler} 自动 AES 加密、读取时自动解密；
 * 需要按电话查询时只能走摘要列 {@code reporterPhoneHash}，不能对密文列做等值或模糊查询。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "biz_alarm", autoResultMap = true)
public class Alarm extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String title;
    private String alarmType;
    private LocalDateTime alarmTime;
    private Long placeId;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String reporter;

    /** 报警人电话（AES 密文） */
    @TableField(value = "reporter_phone", typeHandler = AesStringTypeHandler.class)
    private String reporterPhone;

    /** 报警人电话摘要，用于精确查询 */
    private String reporterPhoneHash;

    private String source;
    private String level;
    private String status;
    private String description;
    private Integer isWarning;
    private Long deptId;
    private Long handleUserId;
    private LocalDateTime handleTime;
    private String handleResult;
    private LocalDateTime closeTime;

    /** 关联场所名称（列表查询 JOIN 补齐，不落库） */
    @TableField(exist = false)
    private String placeName;

    /** 接警单位名称（列表查询 JOIN 补齐，不落库） */
    @TableField(exist = false)
    private String deptName;

    /** 处警人姓名（列表查询 JOIN 补齐，不落库） */
    @TableField(exist = false)
    private String handleUserName;
}
