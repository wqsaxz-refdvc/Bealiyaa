-- ============================================================
-- 压测数据清理脚本：删除 create_by = 'perf' 的全部数据
-- 用法与 seed-perf-data.sql 相同（source deploy/perf/clean-perf-data.sql）
-- ============================================================
SET autocommit = 0;

-- 先删关联表，再删主表，避免留下指向已删除主记录的孤儿行
DELETE FROM biz_case_person WHERE create_by = 'perf';
COMMIT;
DELETE FROM biz_item WHERE create_by = 'perf';
COMMIT;
DELETE FROM biz_case WHERE create_by = 'perf';
COMMIT;
DELETE FROM biz_alarm WHERE create_by = 'perf';
COMMIT;
DELETE FROM biz_person WHERE create_by = 'perf';
COMMIT;
DELETE FROM biz_place WHERE create_by = 'perf';
COMMIT;

ANALYZE TABLE biz_alarm, biz_case, biz_item, biz_person, biz_place, biz_case_person;
SET autocommit = 1;

SELECT '清理完成' AS 结果;
