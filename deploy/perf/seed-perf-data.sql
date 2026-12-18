-- ============================================================
-- 压测数据生成脚本
-- 规模：警情 100 万 / 案件 20 万 / 物品 10 万 / 人员 5 万 / 场所 5000 / 案件-人员关联 10 万
-- 所有压测数据的 create_by = 'perf'，可用 clean-perf-data.sql 一键清理
--
-- 用法（PowerShell，密码走环境变量，不写进命令行）：
--   $env:MYSQL_PWD='<MySQL 密码>'
--   & 'E:\MySQL\MySQL Server 8.0\bin\mysql.exe' --user=root --host=127.0.0.1 --port=3306 --protocol=TCP `
--       --default-character-set=utf8mb4 --database=smart_police --execute="source deploy/perf/seed-perf-data.sql"
--
-- 设计说明：
--   1. 用数字表（0..999999）批量造数，比逐条 INSERT 或递归 CTE 快一个数量级；
--   2. 按 10 万一批分批提交，避免单个超大事务撑爆 undo log；
--   3. 部门、场所、警情、案件之间用临时映射表保持引用完整，
--      这样数据权限（按部门过滤）与预警聚合（按场所统计）都能压到真实分布。
-- ============================================================

SET SESSION sql_mode = 'STRICT_TRANS_TABLES,NO_ENGINE_SUBSTITUTION';
SET autocommit = 0;
SET unique_checks = 0;
SET foreign_key_checks = 0;

-- ------------------------------------------------------------
-- 0. 数字表：0..999999
-- ------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_digit;
CREATE TEMPORARY TABLE tmp_digit (d INT UNSIGNED NOT NULL PRIMARY KEY);
INSERT INTO tmp_digit (d) VALUES (0),(1),(2),(3),(4),(5),(6),(7),(8),(9);

DROP TEMPORARY TABLE IF EXISTS tmp_num;
CREATE TEMPORARY TABLE tmp_num (n INT UNSIGNED NOT NULL PRIMARY KEY);
INSERT INTO tmp_num (n)
SELECT d6.d * 100000 + d5.d * 10000 + d4.d * 1000 + d3.d * 100 + d2.d * 10 + d1.d
FROM tmp_digit d1
         CROSS JOIN tmp_digit d2
         CROSS JOIN tmp_digit d3
         CROSS JOIN tmp_digit d4
         CROSS JOIN tmp_digit d5
         CROSS JOIN tmp_digit d6;

-- ------------------------------------------------------------
-- 1. 部门映射：把真实部门ID编号成 0..n-1，便于用取模均匀分配数据
-- ------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_dept;
CREATE TEMPORARY TABLE tmp_dept (rn INT UNSIGNED NOT NULL PRIMARY KEY, dept_id BIGINT NOT NULL);
INSERT INTO tmp_dept (rn, dept_id)
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1, id FROM sys_dept WHERE del_flag = 0;
SET @dept_cnt = (SELECT COUNT(*) FROM tmp_dept);

-- ------------------------------------------------------------
-- 2. 场所 5000 条
-- ------------------------------------------------------------
INSERT INTO biz_place (code, name, place_type, address, longitude, latitude, manager, phone,
                       risk_level, is_key, alarm_count, dept_id, status, create_by, create_time)
SELECT CONCAT('PC', LPAD(n.n, 6, '0')),
       CONCAT('压测场所', n.n),
       ELT(1 + n.n % 7, 'COMMUNITY', 'MALL', 'SCHOOL', 'NETBAR', 'HOTEL', 'RENTAL', 'OTHER'),
       CONCAT('测试路', n.n, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('负责人', n.n % 500),
       NULL,
       ELT(1 + n.n % 3, 'LOW', 'MEDIUM', 'HIGH'),
       IF(n.n % 10 = 0, 1, 0),
       0,
       d.dept_id,
       '0',
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
WHERE n.n < 5000;
COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_place;
CREATE TEMPORARY TABLE tmp_place (rn INT UNSIGNED NOT NULL PRIMARY KEY, id BIGINT NOT NULL);
INSERT INTO tmp_place (rn, id)
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1, id FROM biz_place WHERE create_by = 'perf';
SET @place_cnt = (SELECT COUNT(*) FROM tmp_place);

-- ------------------------------------------------------------
-- 3. 人员 5 万条（身份证/电话只写摘要列，密文列留空，避免出现无法解密的假密文）
-- ------------------------------------------------------------
INSERT INTO biz_person (code, name, gender, id_number, id_number_hash, phone, phone_hash,
                        person_type, address, risk_level, dept_id, create_by, create_time)
SELECT CONCAT('PP', LPAD(n.n, 6, '0')),
       CONCAT('压测人员', n.n),
       ELT(1 + n.n % 3, '0', '1', '2'),
       NULL,
       SHA2(CONCAT('perf-idcard-', n.n), 256),
       NULL,
       SHA2(CONCAT('perf-phone-', n.n), 256),
       ELT(1 + n.n % 6, 'CITIZEN', 'SUSPECT', 'VICTIM', 'WITNESS', 'OFFICER', 'KEY_PERSON'),
       CONCAT('测试住址', n.n % 3000, '号'),
       ELT(1 + n.n % 3, 'LOW', 'MEDIUM', 'HIGH'),
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
WHERE n.n < 50000;
COMMIT;

-- ------------------------------------------------------------
-- 4. 警情 100 万条：分 10 批提交，时间分布在最近 3 年内
-- ------------------------------------------------------------
INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 0 AND n.n < 100000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 100000 AND n.n < 200000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 200000 AND n.n < 300000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 300000 AND n.n < 400000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 400000 AND n.n < 500000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 500000 AND n.n < 600000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 600000 AND n.n < 700000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 700000 AND n.n < 800000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 800000 AND n.n < 900000;
COMMIT;

INSERT INTO biz_alarm (code, title, alarm_type, alarm_time, place_id, address, longitude, latitude,
                       reporter, reporter_phone_hash, source, level, status, description, is_warning,
                       dept_id, create_by, create_time)
SELECT CONCAT('PA', LPAD(n.n, 8, '0')),
       CONCAT('压测警情-', n.n),
       ELT(1 + n.n % 6, 'SECURITY', 'CRIMINAL', 'DISPUTE', 'FIRE', 'TRAFFIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY - INTERVAL (n.n % 86400) SECOND,
       p.id,
       CONCAT('测试地址', n.n % 2000, '号'),
       116.300000 + (n.n % 1000) / 1000,
       39.850000 + (n.n % 1000) / 1000,
       CONCAT('报警人', n.n % 3000),
       SHA2(CONCAT('perf-reporter-', n.n % 20000), 256),
       ELT(1 + n.n % 5, 'PHONE_110', 'WALK_IN', 'ONLINE', 'PATROL', 'OTHER'),
       ELT(1 + n.n % 3, 'NORMAL', 'IMPORTANT', 'URGENT'),
       CASE WHEN n.n % 10 < 4 THEN 'CLOSED' WHEN n.n % 10 < 7 THEN 'PROCESSING' ELSE 'PENDING' END,
       CONCAT('压测警情描述，编号 ', n.n),
       0,
       d.dept_id,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_place p ON p.rn = n.n % @place_cnt
WHERE n.n >= 900000 AND n.n < 1000000;
COMMIT;

-- ------------------------------------------------------------
-- 5. 案件 20 万条：前 20 万条警情各派生一起案件
-- ------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_alarm;
CREATE TEMPORARY TABLE tmp_alarm (rn INT UNSIGNED NOT NULL PRIMARY KEY, id BIGINT NOT NULL);
INSERT INTO tmp_alarm (rn, id)
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1, id
FROM biz_alarm WHERE create_by = 'perf'
LIMIT 200000;

INSERT INTO biz_case (code, name, case_type, filing_time, status, alarm_id, place_id, dept_id,
                      amount, description, close_time, create_by, create_time)
SELECT CONCAT('PX', LPAD(n.n, 8, '0')),
       CONCAT('压测案件-', n.n),
       ELT(1 + n.n % 6, 'THEFT', 'FRAUD', 'ASSAULT', 'DISTURBANCE', 'ECONOMIC', 'OTHER'),
       NOW() - INTERVAL (n.n % 1095) DAY,
       ELT(1 + n.n % 4, 'NOT_FILED', 'FILED', 'INVESTIGATING', 'CLOSED'),
       a.id,
       NULL,
       d.dept_id,
       ROUND((n.n % 500000) / 10, 2),
       CONCAT('压测案情描述，编号 ', n.n),
       IF(n.n % 4 = 3, NOW() - INTERVAL (n.n % 300) DAY, NULL),
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_alarm a ON a.rn = n.n
WHERE n.n < 200000;
COMMIT;

-- ------------------------------------------------------------
-- 6. 物品 10 万条 + 案件-人员关联 10 万条
-- ------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_case;
CREATE TEMPORARY TABLE tmp_case (rn INT UNSIGNED NOT NULL PRIMARY KEY, id BIGINT NOT NULL);
INSERT INTO tmp_case (rn, id)
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1, id
FROM biz_case WHERE create_by = 'perf'
LIMIT 100000;

INSERT INTO biz_item (code, name, item_type, quantity, value, status, case_id, dept_id, keeper,
                      register_time, create_by, create_time)
SELECT CONCAT('PI', LPAD(n.n, 8, '0')),
       CONCAT('压测物品-', n.n),
       ELT(1 + n.n % 6, 'PHONE', 'COMPUTER', 'VEHICLE', 'DOCUMENT', 'CASH', 'OTHER'),
       1 + n.n % 5,
       ROUND((n.n % 30000) / 10, 2),
       ELT(1 + n.n % 4, 'IN_STOCK', 'RETURNED', 'SEIZED', 'LOST'),
       c.id,
       d.dept_id,
       CONCAT('保管人', n.n % 800),
       NOW() - INTERVAL (n.n % 1095) DAY,
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_dept d ON d.rn = n.n % @dept_cnt
         JOIN tmp_case c ON c.rn = n.n
WHERE n.n < 100000;
COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_person;
CREATE TEMPORARY TABLE tmp_person (rn INT UNSIGNED NOT NULL PRIMARY KEY, id BIGINT NOT NULL);
INSERT INTO tmp_person (rn, id)
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1, id
FROM biz_person WHERE create_by = 'perf';
SET @person_cnt = (SELECT COUNT(*) FROM tmp_person);

INSERT INTO biz_case_person (case_id, person_id, role_type, remark, create_by, create_time)
SELECT c.id,
       p.id,
       ELT(1 + n.n % 3, 'SUSPECT', 'VICTIM', 'WITNESS'),
       '压测关联',
       'perf',
       NOW()
FROM tmp_num n
         JOIN tmp_case c ON c.rn = n.n
         JOIN tmp_person p ON p.rn = n.n % @person_cnt
WHERE n.n < 100000;
COMMIT;

-- ------------------------------------------------------------
-- 7. 回填场所近 30 天警情数（预警规则与列表排序依赖该冗余字段）
-- ------------------------------------------------------------
UPDATE biz_place p
    JOIN (SELECT place_id, COUNT(*) AS cnt
          FROM biz_alarm
          WHERE create_by = 'perf' AND alarm_time >= NOW() - INTERVAL 30 DAY
          GROUP BY place_id) x ON x.place_id = p.id
SET p.alarm_count = x.cnt;
COMMIT;

-- 统计信息更新到最新，否则优化器会沿用空表时的执行计划，压测结果失真
ANALYZE TABLE biz_alarm, biz_case, biz_item, biz_person, biz_place, biz_case_person;

SET unique_checks = 1;
SET foreign_key_checks = 1;
SET autocommit = 1;

SELECT '警情' AS 表, COUNT(*) AS 行数 FROM biz_alarm WHERE create_by = 'perf'
UNION ALL SELECT '案件', COUNT(*) FROM biz_case WHERE create_by = 'perf'
UNION ALL SELECT '物品', COUNT(*) FROM biz_item WHERE create_by = 'perf'
UNION ALL SELECT '人员', COUNT(*) FROM biz_person WHERE create_by = 'perf'
UNION ALL SELECT '场所', COUNT(*) FROM biz_place WHERE create_by = 'perf'
UNION ALL SELECT '案件-人员', COUNT(*) FROM biz_case_person WHERE create_by = 'perf';