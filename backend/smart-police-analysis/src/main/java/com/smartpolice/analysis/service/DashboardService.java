package com.smartpolice.analysis.service;

import com.smartpolice.analysis.vo.DashboardVO;

/**
 * 驾驶舱服务。
 */
public interface DashboardService {

    /**
     * 驾驶舱总览。结果按登录人数据范围隔离缓存，热点数据走 Redis + 分布式锁重建。
     */
    DashboardVO overview();

    /**
     * 手动刷新统计缓存（清理驾驶舱与分析类缓存），返回实际清理的缓存键数量。
     */
    long refreshCache();
}
