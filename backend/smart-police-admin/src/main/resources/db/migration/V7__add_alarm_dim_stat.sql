-- ============================================================
-- V7：警情维度汇总表（驾驶舱聚合的预计算）
--
-- 背景：
--   百万行压测后，驾驶舱仍有 6 条聚合只能整表扫描 biz_alarm：
--     汇总     COUNT(*) + 条件聚合要同时读 alarm_time 与 status，没有索引能覆盖 → 1994 ms
--     部门排行 GROUP BY dept_id，且在聚合前 LEFT JOIN sys_dept → 100 万次主键回查 → 4045 ms
--     类型/状态/来源分布 走 V5 的覆盖索引，仍要扫 100 万个索引条目 → 各约 1.2 秒
--
--   覆盖索引这条路 V5/V6 已经试过：V5 加的 (del_flag, dept_id, alarm_time, status)
--   会劫持分组列上的覆盖索引，让类型分布从 1.4 秒退化到 179 秒，V6 只能回退。
--   精确计数本身就是 O(N)，只要还在扫 100 万行，就不可能下到 1 秒以内。
--
-- 方案：把「维度组合 → 行数」预先算好放进本表，前台只读这张几十行的小表。
--   维度取齐数据范围要用的两列（dept_id、handle_user_id）与三个分组列（类型/状态/来源）。
--   百万行压测数据下实际只有 62 种组合，重算一次约 2.5 秒。
--
--   handle_user_id 允许为空，这里归并为 0：查询侧「仅本人」的条件是 handle_user_id = 某值，
--   归并成 0 的行同样匹配不上，语义与原 SQL 完全一致。
--
-- 一致性口径：
--   本表由 Quartz 任务每 2 分钟全量重算（DELETE + INSERT 在同一事务内），
--   与驾驶舱既有的 3 分钟 Redis 缓存同量级，不引入新的数据滞后量级。
--   驾驶舱响应里新增 statUpdatedAt 字段，前端可据此展示「数据截至」时间。
-- ============================================================

CREATE TABLE stat_alarm_dim
(
    dept_id        BIGINT      NOT NULL COMMENT '部门 ID（数据范围维度）',
    handle_user_id BIGINT      NOT NULL COMMENT '承办人 ID，原值为 NULL 时归并为 0',
    alarm_type     VARCHAR(32) NOT NULL COMMENT '警情类型',
    status         VARCHAR(16) NOT NULL COMMENT '警情状态',
    source         VARCHAR(32) NOT NULL COMMENT '警情来源',
    cnt            BIGINT      NOT NULL COMMENT '未删除警情数',
    updated_at     DATETIME    NOT NULL COMMENT '本批次重算时间',
    PRIMARY KEY (dept_id, handle_user_id, alarm_type, status, source)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '警情维度汇总（驾驶舱预计算表，由 Quartz 定时全量重算）';
