package com.smartpolice.biz.alarm.vo;

import com.smartpolice.biz.alarm.entity.Alarm;
import com.smartpolice.common.annotation.Sensitive;
import com.smartpolice.common.enums.SensitiveType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 警情展示对象。
 */
@Data
public class AlarmVO {

    private Long id;
    private String code;
    private String title;
    private String alarmType;
    private LocalDateTime alarmTime;
    private Long placeId;
    private String placeName;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String reporter;

    /** 报警人电话：有 person:sensitive 权限输出明文，否则输出掩码 */
    @Sensitive(type = SensitiveType.PHONE, permission = "person:sensitive")
    private String reporterPhone;

    private String source;
    private String level;
    private String status;
    private String description;
    private Integer isWarning;
    private Long deptId;
    private String deptName;
    private Long handleUserId;
    private String handleUserName;
    private LocalDateTime handleTime;
    private String handleResult;
    private LocalDateTime closeTime;
    private String createBy;
    private LocalDateTime createTime;
    private String remark;

    public static AlarmVO from(Alarm alarm) {
        AlarmVO vo = new AlarmVO();
        vo.setId(alarm.getId());
        vo.setCode(alarm.getCode());
        vo.setTitle(alarm.getTitle());
        vo.setAlarmType(alarm.getAlarmType());
        vo.setAlarmTime(alarm.getAlarmTime());
        vo.setPlaceId(alarm.getPlaceId());
        vo.setPlaceName(alarm.getPlaceName());
        vo.setAddress(alarm.getAddress());
        vo.setLongitude(alarm.getLongitude());
        vo.setLatitude(alarm.getLatitude());
        vo.setReporter(alarm.getReporter());
        vo.setReporterPhone(alarm.getReporterPhone());
        vo.setSource(alarm.getSource());
        vo.setLevel(alarm.getLevel());
        vo.setStatus(alarm.getStatus());
        vo.setDescription(alarm.getDescription());
        vo.setIsWarning(alarm.getIsWarning());
        vo.setDeptId(alarm.getDeptId());
        vo.setDeptName(alarm.getDeptName());
        vo.setHandleUserId(alarm.getHandleUserId());
        vo.setHandleUserName(alarm.getHandleUserName());
        vo.setHandleTime(alarm.getHandleTime());
        vo.setHandleResult(alarm.getHandleResult());
        vo.setCloseTime(alarm.getCloseTime());
        vo.setCreateBy(alarm.getCreateBy());
        vo.setCreateTime(alarm.getCreateTime());
        vo.setRemark(alarm.getRemark());
        return vo;
    }
}
