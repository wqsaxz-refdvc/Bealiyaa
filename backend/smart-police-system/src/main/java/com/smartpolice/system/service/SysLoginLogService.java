package com.smartpolice.system.service;

import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.LoginLogQuery;
import com.smartpolice.system.domain.entity.SysLoginLog;

public interface SysLoginLogService {

    /** 记录登录日志（异步落库） */
    void record(String username, String status, String msg, String ip, String userAgent);

    PageResult<SysLoginLog> page(LoginLogQuery query);
}
