-- ============================================================
-- V3：补齐业务模块并行开发阶段发现的缺失索引
--
-- 背景：
--   1. 场所删除前的引用检查要按 place_id 统计 biz_case，原表只有 idx_case_alarm，
--      没有 place_id 索引，百万级数据下会退化成全表扫描；
--   2. 警情「仅本人承办」的数据权限条件是 handle_user_id，原表没有该列索引，
--      普通民警查自己的警情列表会全表扫描。
--
-- 索引设计：
--   idx_case_place：place_id 等值过滤后只需计数，单列即可；
--   idx_alarm_handle_user：数据权限条件是等值，列表又按 alarm_time 倒序，
--     组合成 (handle_user_id, alarm_time) 可以同时满足过滤与排序，避免 filesort。
-- ============================================================

ALTER TABLE biz_case
    ADD KEY idx_case_place (place_id);

ALTER TABLE biz_alarm
    ADD KEY idx_alarm_handle_user (handle_user_id, alarm_time);
