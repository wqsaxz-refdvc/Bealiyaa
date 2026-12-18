package com.smartpolice.biz.cases.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 案件-人员关联（含人员在案件中的角色）。
 * <p>该表没有更新审计字段与逻辑删除列，因此不继承 BaseEntity；
 * 创建人/创建时间仍由 AuditMetaObjectHandler 自动填充。</p>
 */
@Data
@TableName("biz_case_person")
public class CasePerson {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long caseId;
    private Long personId;

    /** 在案件中的角色（字典 CASE_PERSON_ROLE） */
    private String roleType;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
