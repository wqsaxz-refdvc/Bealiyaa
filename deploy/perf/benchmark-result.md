# 性能压测结果

生成时间：2026-12-19 04:48:37

| 项目 | 说明 | 结果 |
|---|---|---|
| 数据规模 | biz_alarm 中压测数据行数 | 1000000 |
| offset 第 1 页 | GET /alarms?pageNum=1&pageSize=200 | 862.7 ms |
| offset 第 1000 页 | 跳过 20 万行 | 5963.7 ms |
| offset 第 5000 页 | 跳过 100 万行 | 7705.3 ms |
| 游标分页 | 连续 20 页，平均 / 最慢 | 18.6 ms / 29 ms |
| 驾驶舱首次（回源） | 清缓存后第一次请求 | 13011 ms |
| 驾驶舱二次（命中） | 缓存命中，3 次平均 | 12 ms |
| 深分页 SQL（跳 20 万行） | 走 idx_alarm_time | 3612 ms |
| 深分页 SQL（跳 20 万行） | IGNORE INDEX | 3469 ms |
| 范围查询 SQL（近 1 日） | 走 idx_alarm_time | 64 ms |
| 范围查询 SQL（近 1 日） | IGNORE INDEX | 3253 ms |
| 聚合 SQL：类型分布 | GROUP BY alarm_type，V5 前 137632 ms | 1458 ms |
| 聚合 SQL：状态分布 | GROUP BY status，V5 前 119340 ms | 523 ms |
| 聚合 SQL：来源分布 | GROUP BY source，V5 前 12381 ms | 1502 ms |
| 聚合 SQL：列表总数 | COUNT(*) + del_flag，V5 前 11236 ms | 346 ms |
| 聚合 SQL：场所聚合（7 日） | 预警规则 PLACE_RISK 指标，与改写前同口径，改写前 20565 ms | 3113 ms |
| 警情导出 | 100 万行流式导出 | 96350 ms，文件 88.5 MB |
