-- ============================================================
-- V5：聚合查询覆盖索引（百万级压测后补）
--
-- 背景：
--   压测把 biz_alarm 灌到 100 万行后，驾驶舱冷启动要 290 秒。逐条计时定位到根因：
--   「分布 / 总数 / 排行」类聚合全部卡在逻辑删除标记 del_flag 上——
--   1) 类型分布、状态分布走 idx_alarm_type_time / idx_alarm_status_level 的索引扫描，
--      但索引里没有 del_flag，为了判删除标记要回表 96 万次
--      （EXPLAIN: type=index, Extra=Using where，没有 Using index），实测 137 秒 / 119 秒；
--   2) 来源分布没有索引，全表扫描 + 临时表，12 秒；
--   3) 汇总、列表 COUNT(*)、部门排行都是全表扫描，3.9 / 11 / 13 秒。
--
-- 方案：给高频聚合补覆盖索引，让「过滤 + 分组」都在索引内完成，不回表。
--   代价是 biz_alarm 多 4 个二级索引，写入放大与空间开销增加（已在性能优化说明中如实记录）。
--   之所以新增而不是改造既有索引：ADD KEY 可以 INPLACE 在线执行，不阻塞读写；
--   改造既有索引要先 DROP，中途会短暂失去该索引。
--
-- 索引职责：
--   idx_alarm_type_del        类型分布：GROUP BY alarm_type + del_flag 过滤，索引内完成
--   idx_alarm_status_del      状态分布：同上
--   idx_alarm_source_del      来源分布：补上原先没有的分组列索引
--   idx_alarm_del_dept_time   汇总 / 列表总数 / 部门排行：del_flag 过滤 + alarm_time、status、dept_id 全部覆盖
-- ============================================================

ALTER TABLE biz_alarm
    ADD KEY idx_alarm_type_del (alarm_type, del_flag),
    ADD KEY idx_alarm_status_del (status, del_flag),
    ADD KEY idx_alarm_source_del (source, del_flag),
    ADD KEY idx_alarm_del_dept_time (del_flag, dept_id, alarm_time, status),
    ALGORITHM = INPLACE, LOCK = NONE;
