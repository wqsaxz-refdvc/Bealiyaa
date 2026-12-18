package com.smartpolice.system.service;

import com.smartpolice.common.domain.OperLogCollector;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.OperLogQuery;
import com.smartpolice.system.domain.entity.SysOperLog;

public interface SysOperLogService extends OperLogCollector {

    PageResult<SysOperLog> page(OperLogQuery query);

    void delete(Long id);
}
