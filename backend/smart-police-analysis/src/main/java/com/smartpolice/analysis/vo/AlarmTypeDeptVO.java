package com.smartpolice.analysis.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 警情类型 × 部门交叉统计行。
 * <p>前端拿到行列表后可按 alarmType 做行、deptName 做列拼成交叉表或堆叠柱状图。</p>
 */
@Data
public class AlarmTypeDeptVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 警情类型（字典 ALARM_TYPE 编码） */
    private String alarmType;
    private Long deptId;
    private String deptName;
    private Long count;
}
