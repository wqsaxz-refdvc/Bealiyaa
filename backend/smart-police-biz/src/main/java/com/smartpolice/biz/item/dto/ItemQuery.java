package com.smartpolice.biz.item.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物品分页查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ItemQuery extends PageQuery {

    /** 物品编号（模糊） */
    private String code;

    /** 物品名称（模糊） */
    private String name;

    private String itemType;
    private String status;
    private Long caseId;
    private Long deptId;
}
