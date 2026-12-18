package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 驾驶舱最新警情条目。
 * <p>只取列表展示所需字段，不查询报警人、联系电话等敏感列，避免统计接口成为敏感信息泄露入口。</p>
 */
@Data
public class RecentAlarmVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String code;
    private String title;
    private String alarmType;
    private LocalDateTime alarmTime;
    private String level;
    private String status;
    private String address;
    private Long deptId;
    private String deptName;
}
