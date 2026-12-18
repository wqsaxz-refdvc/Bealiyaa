package com.smartpolice.common.domain;

/**
 * 操作日志收集器。
 * <p>通用层只负责采集事件，落库实现由系统模块提供（{@code @Async} 异步写入），
 * 避免通用层反向依赖业务模块。</p>
 */
public interface OperLogCollector {

    /**
     * 收集一条操作日志。
     *
     * @param event 操作日志事件
     */
    void collect(OperLogEvent event);
}
