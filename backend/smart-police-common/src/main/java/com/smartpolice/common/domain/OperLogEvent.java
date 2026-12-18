package com.smartpolice.common.domain;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作审计事件，由 {@code LogAspect} 采集后投递给 {@code OperLogCollector} 异步落库。
 */
@Data
public class OperLogEvent implements Serializable {

    private String module;
    private String businessType;
    private String method;
    private String requestMethod;
    private Long operatorId;
    private String operatorName;
    private String deptName;
    private String operIp;
    private String operParam;
    private String jsonResult;
    private String status;
    private String errorMsg;
    private Long costTime;
    private LocalDateTime operTime;
}
