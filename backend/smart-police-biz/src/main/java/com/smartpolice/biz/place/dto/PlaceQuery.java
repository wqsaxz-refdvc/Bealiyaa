package com.smartpolice.biz.place.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 场所查询条件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PlaceQuery extends PageQuery {

    private String code;
    private String name;
    private String placeType;
    private String riskLevel;
    private Integer isKey;
    private Long deptId;
    private String status;
}
