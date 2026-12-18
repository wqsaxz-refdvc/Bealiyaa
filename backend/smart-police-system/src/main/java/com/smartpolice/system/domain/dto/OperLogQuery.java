package com.smartpolice.system.domain.dto;

import com.smartpolice.common.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
public class OperLogQuery extends PageQuery {

    private String module;
    private String businessType;
    private String operatorName;
    private String status;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
}
