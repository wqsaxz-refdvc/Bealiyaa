package com.smartpolice.biz.place.vo;

import com.smartpolice.biz.place.entity.Place;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 场所展示对象。
 */
@Data
public class PlaceVO {

    private Long id;
    private String code;
    private String name;
    private String placeType;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String manager;
    private String phone;
    private String riskLevel;
    private Integer isKey;
    private Integer alarmCount;
    private Long deptId;
    private String deptName;
    private String status;
    private String remark;
    private LocalDateTime createTime;

    public static PlaceVO from(Place place) {
        PlaceVO vo = new PlaceVO();
        vo.setId(place.getId());
        vo.setCode(place.getCode());
        vo.setName(place.getName());
        vo.setPlaceType(place.getPlaceType());
        vo.setAddress(place.getAddress());
        vo.setLongitude(place.getLongitude());
        vo.setLatitude(place.getLatitude());
        vo.setManager(place.getManager());
        vo.setPhone(place.getPhone());
        vo.setRiskLevel(place.getRiskLevel());
        vo.setIsKey(place.getIsKey());
        vo.setAlarmCount(place.getAlarmCount());
        vo.setDeptId(place.getDeptId());
        vo.setDeptName(place.getDeptName());
        vo.setStatus(place.getStatus());
        vo.setRemark(place.getRemark());
        vo.setCreateTime(place.getCreateTime());
        return vo;
    }
}
