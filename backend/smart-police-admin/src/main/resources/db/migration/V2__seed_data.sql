-- ============================================================
-- 智慧公安综合管理系统 · 初始化数据
-- 菜单、角色、部门、用户、字典、预警规则、号段
-- ============================================================

-- ------------------------------------------------------------
-- 部门
-- ------------------------------------------------------------
INSERT INTO sys_dept (id, parent_id, ancestors, code, name, leader, phone, sort_order, create_by) VALUES
(1, 0, '0', 'HQ', '市公安局', '王建国', '024-12345678', 1, 'system'),
(2, 1, '0,1', 'PCS_CD', '城东派出所', '李明', '024-22330001', 2, 'system'),
(3, 1, '0,1', 'PCS_CX', '城西派出所', '赵刚', '024-22330002', 3, 'system'),
(4, 1, '0,1', 'PCS_CN', '城南派出所', '孙伟', '024-22330003', 4, 'system'),
(5, 1, '0,1', 'PCS_CB', '城北派出所', '周涛', '024-22330004', 5, 'system'),
(6, 1, '0,1', 'XC', '刑侦支队', '吴强', '024-22330005', 6, 'system'),
(7, 1, '0,1', 'ZA', '治安支队', '郑华', '024-22330006', 7, 'system'),
(8, 1, '0,1', 'JJ', '交警支队', '冯磊', '024-22330007', 8, 'system'),
(9, 1, '0,1', 'ZH', '指挥中心', '陈静', '024-22330008', 9, 'system'),
(10, 1, '0,1', 'WA', '网安支队', '褚健', '024-22330009', 10, 'system'),
(11, 1, '0,1', 'JZ', '经侦支队', '卫东', '024-22330010', 11, 'system'),
(12, 1, '0,1', 'JD', '禁毒支队', '蒋勇', '024-22330011', 12, 'system');

-- ------------------------------------------------------------
-- 角色
-- ------------------------------------------------------------
INSERT INTO sys_role (id, code, name, data_scope, sort_order, builtin, remark, create_by) VALUES
(1, 'super_admin', '超级管理员', '1', 1, 1, '拥有全部权限与全部数据范围', 'system'),
(2, 'pcs_director', '派出所所长', '3', 2, 1, '本部门及下级部门数据，可管理本所用户', 'system'),
(3, 'officer', '办案民警', '4', 3, 1, '仅本人经办的警情、案件数据', 'system'),
(4, 'dispatcher', '值班接警员', '2', 4, 1, '本部门数据，负责接警录入与派警', 'system'),
(5, 'auditor', '数据共享审批员', '2', 5, 1, '负责跨部门数据共享审批', 'system'),
(6, 'analyst', '情报分析员', '1', 6, 1, '全局只读，用于统计分析', 'system');

-- ------------------------------------------------------------
-- 用户（初始密码均为 123456，BCrypt 存储）
-- ------------------------------------------------------------
INSERT INTO sys_user (id, dept_id, username, password, nick_name, police_no, phone, sex, status, remark, create_by) VALUES
(1, 1, 'admin', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '系统管理员', '000001', '13800000001', '1', '0', '超级管理员', 'system'),
(2, 2, 'cd_director', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '李明', '100001', '13800000002', '1', '0', '城东派出所所长', 'system'),
(3, 2, 'officer01', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '张磊', '100002', '13800000003', '1', '0', '城东派出所办案民警', 'system'),
(4, 2, 'officer02', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '林悦', '100003', '13800000004', '2', '0', '城东派出所办案民警', 'system'),
(5, 2, 'dispatcher01', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '王芳', '100004', '13800000005', '2', '0', '城东派出所接警员', 'system'),
(6, 2, 'auditor01', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '刘洋', '100005', '13800000006', '1', '0', '城东派出所共享审批员', 'system'),
(7, 3, 'cx_director', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '赵刚', '200001', '13800000007', '1', '0', '城西派出所所长', 'system'),
(8, 3, 'officer03', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '陈浩', '200002', '13800000008', '1', '0', '城西派出所办案民警', 'system'),
(9, 9, 'analyst01', '$2a$10$VjjDM2z3Ohn/VBOGKDAvL.wxf33NP3ud1d/0.I09gWrnJ9FF0N2Q.', '徐静', '900001', '13800000009', '2', '0', '指挥中心情报分析员', 'system');

INSERT INTO sys_user_role (user_id, role_id) VALUES
(1, 1), (2, 2), (3, 3), (4, 3), (5, 4), (6, 5), (7, 2), (8, 3), (9, 6);

-- ------------------------------------------------------------
-- 菜单与权限
-- ------------------------------------------------------------
INSERT INTO sys_menu (id, parent_id, name, sort_order, path, component, menu_type, icon, perms) VALUES
(1000, 0, '首页', 1, '/dashboard', 'dashboard/index', 'C', 'HomeFilled', 'dashboard:view'),

(100, 0, '警情管理', 2, '/alarm', NULL, 'M', 'Bell', NULL),
(110, 100, '警情列表', 1, '/alarm/list', 'alarm/index', 'C', 'List', 'alarm:list'),
(111, 110, '警情查询', 1, NULL, NULL, 'F', NULL, 'alarm:query'),
(112, 110, '警情新增', 2, NULL, NULL, 'F', NULL, 'alarm:add'),
(113, 110, '警情编辑', 3, NULL, NULL, 'F', NULL, 'alarm:edit'),
(114, 110, '警情删除', 4, NULL, NULL, 'F', NULL, 'alarm:delete'),
(115, 110, '警情处警', 5, NULL, NULL, 'F', NULL, 'alarm:handle'),
(116, 110, '警情导出', 6, NULL, NULL, 'F', NULL, 'alarm:export'),

(200, 0, '案件管理', 3, '/case', NULL, 'M', 'FolderOpened', NULL),
(210, 200, '案件列表', 1, '/case/list', 'case/index', 'C', 'List', 'case:list'),
(211, 210, '案件查询', 1, NULL, NULL, 'F', NULL, 'case:query'),
(212, 210, '案件新增', 2, NULL, NULL, 'F', NULL, 'case:add'),
(213, 210, '案件编辑', 3, NULL, NULL, 'F', NULL, 'case:edit'),
(214, 210, '案件删除', 4, NULL, NULL, 'F', NULL, 'case:delete'),
(215, 210, '关联人员', 5, NULL, NULL, 'F', NULL, 'case:person'),
(216, 210, '案件结案', 6, NULL, NULL, 'F', NULL, 'case:close'),

(300, 0, '人员管理', 4, '/person', NULL, 'M', 'User', NULL),
(310, 300, '人员列表', 1, '/person/list', 'person/index', 'C', 'List', 'person:list'),
(311, 310, '人员查询', 1, NULL, NULL, 'F', NULL, 'person:query'),
(312, 310, '人员新增', 2, NULL, NULL, 'F', NULL, 'person:add'),
(313, 310, '人员编辑', 3, NULL, NULL, 'F', NULL, 'person:edit'),
(314, 310, '人员删除', 4, NULL, NULL, 'F', NULL, 'person:delete'),
(315, 310, '人员导出', 5, NULL, NULL, 'F', NULL, 'person:export'),
(316, 310, '查看敏感信息明文', 6, NULL, NULL, 'F', NULL, 'person:sensitive'),

(400, 0, '场所管理', 5, '/place', NULL, 'M', 'Location', NULL),
(410, 400, '场所列表', 1, '/place/list', 'place/index', 'C', 'List', 'place:list'),
(411, 410, '场所查询', 1, NULL, NULL, 'F', NULL, 'place:query'),
(412, 410, '场所新增', 2, NULL, NULL, 'F', NULL, 'place:add'),
(413, 410, '场所编辑', 3, NULL, NULL, 'F', NULL, 'place:edit'),
(414, 410, '场所删除', 4, NULL, NULL, 'F', NULL, 'place:delete'),

(500, 0, '物品管理', 6, '/item', NULL, 'M', 'Box', NULL),
(510, 500, '物品列表', 1, '/item/list', 'item/index', 'C', 'List', 'item:list'),
(511, 510, '物品查询', 1, NULL, NULL, 'F', NULL, 'item:query'),
(512, 510, '物品新增', 2, NULL, NULL, 'F', NULL, 'item:add'),
(513, 510, '物品编辑', 3, NULL, NULL, 'F', NULL, 'item:edit'),
(514, 510, '物品删除', 4, NULL, NULL, 'F', NULL, 'item:delete'),

(600, 0, '预警中心', 7, '/warning', NULL, 'M', 'Warning', NULL),
(610, 600, '预警记录', 1, '/warning/record', 'warning/record/index', 'C', 'List', 'warning:record:list'),
(611, 610, '预警查询', 1, NULL, NULL, 'F', NULL, 'warning:record:query'),
(612, 610, '预警派发', 2, NULL, NULL, 'F', NULL, 'warning:record:assign'),
(613, 610, '预警处理', 3, NULL, NULL, 'F', NULL, 'warning:record:handle'),
(614, 610, '预警复核', 4, NULL, NULL, 'F', NULL, 'warning:record:review'),
(615, 610, '预警关闭', 5, NULL, NULL, 'F', NULL, 'warning:record:close'),
(620, 600, '预警规则', 2, '/warning/rule', 'warning/rule/index', 'C', 'List', 'warning:rule:list'),
(621, 620, '规则查询', 1, NULL, NULL, 'F', NULL, 'warning:rule:query'),
(622, 620, '规则新增', 2, NULL, NULL, 'F', NULL, 'warning:rule:add'),
(623, 620, '规则编辑', 3, NULL, NULL, 'F', NULL, 'warning:rule:edit'),
(624, 620, '规则删除', 4, NULL, NULL, 'F', NULL, 'warning:rule:delete'),
(625, 620, '规则启停', 5, NULL, NULL, 'F', NULL, 'warning:rule:toggle'),

(700, 0, '统计分析', 8, '/analysis', NULL, 'M', 'DataAnalysis', NULL),
(710, 700, '统计看板', 1, '/analysis/index', 'analysis/index', 'C', 'DataLine', 'analysis:view'),
(720, 700, '报表中心', 2, '/analysis/report', 'analysis/report', 'C', 'Document', 'analysis:report:view'),
(721, 720, '报表导出', 1, NULL, NULL, 'F', NULL, 'analysis:report:export'),

(800, 0, '数据共享', 9, '/share', NULL, 'M', 'Share', NULL),
(810, 800, '共享申请', 1, '/share/apply', 'share/apply/index', 'C', 'List', 'share:apply:list'),
(811, 810, '发起共享', 1, NULL, NULL, 'F', NULL, 'share:apply:add'),
(812, 810, '共享查询', 2, NULL, NULL, 'F', NULL, 'share:apply:query'),
(820, 800, '共享审批', 2, '/share/approve', 'share/approve/index', 'C', 'Stamp', 'share:approve:list'),
(821, 820, '审批处理', 1, NULL, NULL, 'F', NULL, 'share:approve:handle'),

(900, 0, '系统管理', 10, '/system', NULL, 'M', 'Setting', NULL),
(910, 900, '用户管理', 1, '/system/user', 'system/user/index', 'C', 'UserFilled', 'system:user:list'),
(911, 910, '用户查询', 1, NULL, NULL, 'F', NULL, 'system:user:query'),
(912, 910, '用户新增', 2, NULL, NULL, 'F', NULL, 'system:user:add'),
(913, 910, '用户编辑', 3, NULL, NULL, 'F', NULL, 'system:user:edit'),
(914, 910, '用户删除', 4, NULL, NULL, 'F', NULL, 'system:user:delete'),
(915, 910, '重置密码', 5, NULL, NULL, 'F', NULL, 'system:user:resetPwd'),
(920, 900, '角色管理', 2, '/system/role', 'system/role/index', 'C', 'Avatar', 'system:role:list'),
(921, 920, '角色查询', 1, NULL, NULL, 'F', NULL, 'system:role:query'),
(922, 920, '角色新增', 2, NULL, NULL, 'F', NULL, 'system:role:add'),
(923, 920, '角色编辑', 3, NULL, NULL, 'F', NULL, 'system:role:edit'),
(924, 920, '角色删除', 4, NULL, NULL, 'F', NULL, 'system:role:delete'),
(925, 920, '分配权限', 5, NULL, NULL, 'F', NULL, 'system:role:grant'),
(930, 900, '菜单管理', 3, '/system/menu', 'system/menu/index', 'C', 'Menu', 'system:menu:list'),
(931, 930, '菜单查询', 1, NULL, NULL, 'F', NULL, 'system:menu:query'),
(932, 930, '菜单新增', 2, NULL, NULL, 'F', NULL, 'system:menu:add'),
(933, 930, '菜单编辑', 3, NULL, NULL, 'F', NULL, 'system:menu:edit'),
(934, 930, '菜单删除', 4, NULL, NULL, 'F', NULL, 'system:menu:delete'),
(940, 900, '部门管理', 4, '/system/dept', 'system/dept/index', 'C', 'OfficeBuilding', 'system:dept:list'),
(941, 940, '部门查询', 1, NULL, NULL, 'F', NULL, 'system:dept:query'),
(942, 940, '部门新增', 2, NULL, NULL, 'F', NULL, 'system:dept:add'),
(943, 940, '部门编辑', 3, NULL, NULL, 'F', NULL, 'system:dept:edit'),
(944, 940, '部门删除', 4, NULL, NULL, 'F', NULL, 'system:dept:delete'),
(950, 900, '字典管理', 5, '/system/dict', 'system/dict/index', 'C', 'Collection', 'system:dict:list'),
(951, 950, '字典查询', 1, NULL, NULL, 'F', NULL, 'system:dict:query'),
(952, 950, '字典新增', 2, NULL, NULL, 'F', NULL, 'system:dict:add'),
(953, 950, '字典编辑', 3, NULL, NULL, 'F', NULL, 'system:dict:edit'),
(954, 950, '字典删除', 4, NULL, NULL, 'F', NULL, 'system:dict:delete'),
(960, 900, '操作日志', 6, '/system/operlog', 'system/operlog/index', 'C', 'DocumentChecked', 'system:operlog:list'),
(961, 960, '日志查询', 1, NULL, NULL, 'F', NULL, 'system:operlog:query'),
(962, 960, '日志删除', 2, NULL, NULL, 'F', NULL, 'system:operlog:delete'),
(970, 900, '登录日志', 7, '/system/loginlog', 'system/loginlog/index', 'C', 'Key', 'system:loginlog:list'),
(971, 970, '登录日志查询', 1, NULL, NULL, 'F', NULL, 'system:loginlog:query');

-- 超级管理员：全部菜单
INSERT INTO sys_role_menu (role_id, menu_id) SELECT 1, id FROM sys_menu;

-- 派出所所长：除角色/菜单/字典管理与角色授权外的全部功能
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 2, id FROM sys_menu
WHERE id NOT IN (920, 921, 922, 923, 924, 925, 930, 931, 932, 933, 934, 950, 951, 952, 953, 954);

-- 办案民警
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 3, id FROM sys_menu
WHERE id IN (1000, 100, 110, 200, 210, 300, 310, 400, 410, 500, 510, 600, 610, 700, 710)
   OR perms IN (
      'alarm:query', 'alarm:add', 'alarm:edit', 'alarm:handle',
      'case:query', 'case:add', 'case:edit', 'case:person', 'case:close',
      'person:query', 'person:add', 'person:edit', 'person:sensitive',
      'place:query',
      'item:query', 'item:add', 'item:edit',
      'warning:record:query', 'warning:record:handle',
      'analysis:view');

-- 值班接警员
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 4, id FROM sys_menu
WHERE id IN (1000, 100, 110, 400, 410, 600, 610)
   OR perms IN ('alarm:query', 'alarm:add', 'alarm:handle', 'place:query', 'warning:record:query');

-- 数据共享审批员
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 5, id FROM sys_menu
WHERE id IN (1000, 100, 110, 800, 810, 820)
   OR perms IN ('alarm:query', 'share:apply:query', 'share:approve:handle');

-- 情报分析员
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 6, id FROM sys_menu
WHERE id IN (1000, 100, 110, 200, 210, 300, 310, 400, 410, 700, 710, 720)
   OR perms IN ('analysis:report:export', 'alarm:query', 'case:query', 'person:query', 'place:query');

-- ------------------------------------------------------------
-- 数据字典
-- ------------------------------------------------------------
INSERT INTO sys_dict_type (id, code, name, sort_order, create_by) VALUES
(1, 'ALARM_TYPE', '警情类型', 1, 'system'),
(2, 'ALARM_LEVEL', '警情紧急程度', 2, 'system'),
(3, 'ALARM_STATUS', '警情处置状态', 3, 'system'),
(4, 'ALARM_SOURCE', '警情来源', 4, 'system'),
(5, 'CASE_TYPE', '案件类型', 5, 'system'),
(6, 'CASE_STATUS', '案件状态', 6, 'system'),
(7, 'CASE_PERSON_ROLE', '案件人员角色', 7, 'system'),
(8, 'PERSON_TYPE', '人员类别', 8, 'system'),
(9, 'RISK_LEVEL', '风险等级', 9, 'system'),
(10, 'GENDER', '性别', 10, 'system'),
(11, 'PLACE_TYPE', '场所类别', 11, 'system'),
(12, 'ITEM_TYPE', '物品类别', 12, 'system'),
(13, 'ITEM_STATUS', '物品状态', 13, 'system'),
(14, 'SHARE_DATA_TYPE', '共享数据类型', 14, 'system'),
(15, 'SHARE_STATUS', '共享状态', 15, 'system'),
(16, 'WARN_LEVEL', '预警级别', 16, 'system'),
(17, 'WARN_STATUS', '预警状态', 17, 'system');

INSERT INTO sys_dict_item (dict_type_id, code, name, value, sort_order, create_by) VALUES
(1, 'SECURITY', '治安', '治安', 1, 'system'),
(1, 'CRIMINAL', '刑事', '刑事', 2, 'system'),
(1, 'DISPUTE', '纠纷', '纠纷', 3, 'system'),
(1, 'FIRE', '消防', '消防', 4, 'system'),
(1, 'TRAFFIC', '交通', '交通', 5, 'system'),
(1, 'OTHER', '其他', '其他', 6, 'system'),

(2, 'NORMAL', '一般', '一般', 1, 'system'),
(2, 'IMPORTANT', '重要', '重要', 2, 'system'),
(2, 'URGENT', '紧急', '紧急', 3, 'system'),

(3, 'PENDING', '待处理', '待处理', 1, 'system'),
(3, 'PROCESSING', '处理中', '处理中', 2, 'system'),
(3, 'CLOSED', '已处理', '已处理', 3, 'system'),

(4, 'PHONE_110', '110电话报警', '110电话报警', 1, 'system'),
(4, 'WALK_IN', '群众上门', '群众上门', 2, 'system'),
(4, 'ONLINE', '网上报警', '网上报警', 3, 'system'),
(4, 'PATROL', '巡逻发现', '巡逻发现', 4, 'system'),
(4, 'OTHER', '其他', '其他', 5, 'system'),

(5, 'THEFT', '盗窃', '盗窃', 1, 'system'),
(5, 'FRAUD', '诈骗', '诈骗', 2, 'system'),
(5, 'ASSAULT', '伤害', '伤害', 3, 'system'),
(5, 'DISTURBANCE', '寻衅滋事', '寻衅滋事', 4, 'system'),
(5, 'ECONOMIC', '经济案件', '经济案件', 5, 'system'),
(5, 'OTHER', '其他', '其他', 6, 'system'),

(6, 'NOT_FILED', '未立案', '未立案', 1, 'system'),
(6, 'FILED', '已立案', '已立案', 2, 'system'),
(6, 'INVESTIGATING', '侦查中', '侦查中', 3, 'system'),
(6, 'CLOSED', '已结案', '已结案', 4, 'system'),

(7, 'SUSPECT', '嫌疑人', '嫌疑人', 1, 'system'),
(7, 'VICTIM', '受害人', '受害人', 2, 'system'),
(7, 'WITNESS', '证人', '证人', 3, 'system'),
(7, 'OTHER', '其他', '其他', 4, 'system'),

(8, 'CITIZEN', '群众', '群众', 1, 'system'),
(8, 'SUSPECT', '嫌疑人', '嫌疑人', 2, 'system'),
(8, 'VICTIM', '受害人', '受害人', 3, 'system'),
(8, 'WITNESS', '证人', '证人', 4, 'system'),
(8, 'OFFICER', '民警', '民警', 5, 'system'),
(8, 'KEY_PERSON', '重点人员', '重点人员', 6, 'system'),

(9, 'LOW', '低', '低', 1, 'system'),
(9, 'MEDIUM', '中', '中', 2, 'system'),
(9, 'HIGH', '高', '高', 3, 'system'),

(10, 'UNKNOWN', '未知', '0', 1, 'system'),
(10, 'MALE', '男', '1', 2, 'system'),
(10, 'FEMALE', '女', '2', 3, 'system'),

(11, 'COMMUNITY', '社区', '社区', 1, 'system'),
(11, 'MALL', '商场', '商场', 2, 'system'),
(11, 'SCHOOL', '学校', '学校', 3, 'system'),
(11, 'NETBAR', '网吧', '网吧', 4, 'system'),
(11, 'HOTEL', '宾馆', '宾馆', 5, 'system'),
(11, 'RENTAL', '出租屋', '出租屋', 6, 'system'),
(11, 'OTHER', '其他', '其他', 7, 'system'),

(12, 'PHONE', '手机', '手机', 1, 'system'),
(12, 'COMPUTER', '电脑', '电脑', 2, 'system'),
(12, 'VEHICLE', '车辆', '车辆', 3, 'system'),
(12, 'DOCUMENT', '证件', '证件', 4, 'system'),
(12, 'CASH', '现金', '现金', 5, 'system'),
(12, 'OTHER', '其他', '其他', 6, 'system'),

(13, 'IN_STOCK', '在库', '在库', 1, 'system'),
(13, 'RETURNED', '归还', '归还', 2, 'system'),
(13, 'SEIZED', '扣押', '扣押', 3, 'system'),
(13, 'LOST', '丢失', '丢失', 4, 'system'),

(14, 'ALARM', '警情数据', '警情数据', 1, 'system'),
(14, 'CASE', '案件数据', '案件数据', 2, 'system'),
(14, 'PERSON', '人员数据', '人员数据', 3, 'system'),
(14, 'PLACE', '场所数据', '场所数据', 4, 'system'),
(14, 'ITEM', '物品数据', '物品数据', 5, 'system'),

(15, 'PENDING', '待审批', '待审批', 1, 'system'),
(15, 'APPROVED', '已批准', '已批准', 2, 'system'),
(15, 'REJECTED', '已拒绝', '已拒绝', 3, 'system'),
(15, 'RECEIVED', '已接收', '已接收', 4, 'system'),
(15, 'EXPIRED', '已过期', '已过期', 5, 'system'),

(16, 'LOW', '低', '低', 1, 'system'),
(16, 'MEDIUM', '中', '中', 2, 'system'),
(16, 'HIGH', '高', '高', 3, 'system'),
(16, 'CRITICAL', '紧急', '紧急', 4, 'system'),

(17, 'PENDING', '待处理', '待处理', 1, 'system'),
(17, 'ASSIGNED', '已派发', '已派发', 2, 'system'),
(17, 'PROCESSING', '处理中', '处理中', 3, 'system'),
(17, 'REVIEWING', '待复核', '待复核', 4, 'system'),
(17, 'RESOLVED', '已解决', '已解决', 5, 'system'),
(17, 'CLOSED', '已关闭', '已关闭', 6, 'system');

-- ------------------------------------------------------------
-- 预警规则（可在界面中动态新增、启停、修改阈值）
-- ------------------------------------------------------------
INSERT INTO warn_rule (id, code, name, rule_type, metric_key, compare_op, threshold, time_window_hours, scope_type, scope_value, level, cron, dedup_hours, is_enabled, sort_order, description, create_by) VALUES
(1, 'PLACE_RISK_7D', '高风险场所警情频发预警', 'PLACE_RISK', 'ALARM_COUNT', 'GTE', 5, 168, 'ALL', NULL, 'HIGH', '0 0/10 * * * ?', 24, 1, 1,
 '高风险场所在统计时间窗内警情数达到阈值时触发，用于提示加强巡逻与隐患排查', 'system'),
(2, 'PERSON_RISK_30D', '重点人员涉案预警', 'PERSON_RISK', 'SUSPECT_CASE_COUNT', 'GTE', 2, 720, 'ALL', NULL, 'HIGH', '0 15 2 * * ?', 24, 1, 2,
 '重点人员在统计时间窗内作为嫌疑人关联的案件数达到阈值时触发', 'system'),
(3, 'ALARM_FREQ_24H', '辖区警情总量激增预警', 'ALARM_FREQ', 'TOTAL_ALARM_COUNT', 'GTE', 30, 24, 'ALL', NULL, 'MEDIUM', '0 0 * * * ?', 24, 1, 3,
 '统计时间窗内辖区警情总量达到阈值时触发，提示合理调配警力', 'system'),
(4, 'ALARM_CLUSTER_6H', '同一地点警情聚集预警', 'ALARM_CLUSTER', 'SAME_ADDRESS_ALARM_COUNT', 'GTE', 3, 6, 'ALL', NULL, 'CRITICAL', '0 0/5 * * * ?', 12, 1, 4,
 '统计时间窗内同一地址警情数达到阈值时触发，防范群体性事件', 'system');

-- ------------------------------------------------------------
-- 号段配置
-- ------------------------------------------------------------
INSERT INTO sys_sequence (biz_type, prefix, next_val, step) VALUES
('ALARM', 'JQ', 1, 1000),
('CASE', 'AJ', 1, 500),
('PERSON', 'RY', 1, 500),
('PLACE', 'CS', 1, 200),
('ITEM', 'WP', 1, 500),
('WARN', 'YJ', 1, 500),
('SHARE', 'GX', 1, 200);
