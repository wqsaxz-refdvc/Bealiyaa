package com.smartpolice.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartpolice.common.domain.OperLogEvent;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.OperLogQuery;
import com.smartpolice.system.domain.entity.SysOperLog;
import com.smartpolice.system.mapper.SysOperLogMapper;
import com.smartpolice.system.service.SysOperLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysOperLogServiceImpl implements SysOperLogService {

    private final SysOperLogMapper operLogMapper;

    /**
     * 异步落库：请求线程只负责采集，投递后立即返回。
     */
    @Async
    @Override
    public void collect(OperLogEvent event) {
        try {
            SysOperLog operLog = new SysOperLog();
            BeanUtils.copyProperties(event, operLog);
            operLogMapper.insert(operLog);
        } catch (Exception e) {
            log.error("操作日志落库失败: {}", event.getMethod(), e);
        }
    }

    @Override
    public PageResult<SysOperLog> page(OperLogQuery query) {
        LambdaQueryWrapper<SysOperLog> wrapper = new LambdaQueryWrapper<SysOperLog>()
                .eq(StringUtils.hasText(query.getModule()), SysOperLog::getModule, query.getModule())
                .eq(StringUtils.hasText(query.getBusinessType()), SysOperLog::getBusinessType, query.getBusinessType())
                .like(StringUtils.hasText(query.getOperatorName()), SysOperLog::getOperatorName, query.getOperatorName())
                .eq(StringUtils.hasText(query.getStatus()), SysOperLog::getStatus, query.getStatus())
                .ge(query.getBeginTime() != null, SysOperLog::getOperTime, query.getBeginTime())
                .le(query.getEndTime() != null, SysOperLog::getOperTime, query.getEndTime())
                .orderByDesc(SysOperLog::getOperTime);
        return PageResult.of(operLogMapper.selectPage(query.toPage(), wrapper));
    }

    @Override
    public void delete(Long id) {
        operLogMapper.deleteById(id);
    }
}
