package com.smartpolice.biz.cases.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class CaseQuery extends PageQuery {

    private String code;
    private String name;
    private String caseType;
    private String status;
    private Long deptId;
    private Long officerId;
    private Long alarmId;

    /** 立案时间范围（对应 biz_case.filing_time） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
