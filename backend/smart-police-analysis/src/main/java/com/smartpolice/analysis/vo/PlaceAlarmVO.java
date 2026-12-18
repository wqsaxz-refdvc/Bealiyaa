package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 场所警情排行条目。
 */
@Data
public class PlaceAlarmVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long placeId;
    private String placeName;
    private String placeType;
    private String riskLevel;
    private Long alarmCount;
}
