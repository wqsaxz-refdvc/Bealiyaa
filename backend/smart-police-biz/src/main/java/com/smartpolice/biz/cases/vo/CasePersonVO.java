package com.smartpolice.biz.cases.vo;

import lombok.Data;

/**
 * 案件关联人员展示对象。
 */
@Data
public class CasePersonVO {

    private Long personId;
    private String personCode;
    private String personName;
    private String roleType;
    private String remark;
}
