-- ============================================================
-- V4：补齐列表分页与区间查询的复合索引
--
-- 背景与支撑查询：
--   1. biz_case (filing_time, id)
--      案件列表 selectCasePage 在全局数据范围（data_scope=1，不追加 dept_id/officer_id 条件）
--      下按 ORDER BY filing_time DESC, id DESC 分页，同时支撑按 filing_time 区间的报表/导出；
--      已有 idx_case_dept_filing 以 dept_id 为前导列，全局范围用不上，排序会退化为 filesort。
--   2. warn_record (create_time, id)
--      最新预警列表 / 驾驶舱 recentWarnings 按 create_time 倒序取前 N 条，
--      已有 idx_warn_dept_time / idx_warn_rule_time 都带前导过滤列，无部门/规则条件时无法避免排序。
--   3. biz_share_record (from_dept_id, apply_time, id) 与 (to_dept_id, apply_time, id)
--      共享列表 selectSharePage 按方向强制 from_dept_id 或 to_dept_id 等值过滤，
--      再 ORDER BY apply_time DESC, id DESC；原有 idx_share_from_to / idx_share_to_status
--      都不含 apply_time，需要回表排序，补复合索引同时满足过滤与排序。
--
-- 索引设计：均按「等值/范围过滤列在前、排序列与主键在后」排列，支持索引有序扫描避免 filesort。
-- ============================================================

ALTER TABLE biz_case
    ADD KEY idx_case_filing_time (filing_time, id);

ALTER TABLE warn_record
    ADD KEY idx_warn_create_time (create_time, id);

ALTER TABLE biz_share_record
    ADD KEY idx_share_from_apply (from_dept_id, apply_time, id),
    ADD KEY idx_share_to_apply (to_dept_id, apply_time, id);
