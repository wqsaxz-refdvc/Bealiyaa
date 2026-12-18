package com.smartpolice.system.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作审计日志（只增不改，不做逻辑删除）。
 */
@Data
@TableName("sys_oper_log")
public class SysOperLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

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
