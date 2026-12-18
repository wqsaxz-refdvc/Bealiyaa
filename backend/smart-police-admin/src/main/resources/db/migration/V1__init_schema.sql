-- ============================================================
-- 智慧公安综合管理系统 · 初始化表结构
-- MySQL 8.0+ / InnoDB / utf8mb4
-- 由 Flyway 管理，禁止手工修改已发布的迁移脚本
-- ============================================================

-- ------------------------------------------------------------
-- 一、系统管理
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS sys_dept (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '部门ID',
    parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父部门ID，0为根节点',
    ancestors   VARCHAR(255) NOT NULL DEFAULT '0' COMMENT '祖级ID链，逗号分隔，如 0,1,2',
    code        VARCHAR(32)  NOT NULL COMMENT '部门编码',
    name        VARCHAR(64)  NOT NULL COMMENT '部门名称',
    leader      VARCHAR(32)  DEFAULT NULL COMMENT '负责人',
    phone       VARCHAR(20)  DEFAULT NULL COMMENT '联系电话',
    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
    status      CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
    shareable   TINYINT      NOT NULL DEFAULT 1 COMMENT '是否参与跨部门数据共享：1是 0否',
    create_by   VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by   VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark      VARCHAR(500) DEFAULT NULL COMMENT '备注',
    del_flag    TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dept_code (code),
    KEY idx_dept_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '部门（警务单位）';

CREATE TABLE IF NOT EXISTS sys_user (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    dept_id         BIGINT       NOT NULL COMMENT '所属部门ID',
    username        VARCHAR(64)  NOT NULL COMMENT '登录账号',
    password        VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希后的密码',
    nick_name       VARCHAR(64)  NOT NULL COMMENT '姓名',
    police_no       VARCHAR(32)  DEFAULT NULL COMMENT '警号',
    phone           VARCHAR(20)  DEFAULT NULL COMMENT '联系电话',
    email           VARCHAR(64)  DEFAULT NULL COMMENT '邮箱',
    avatar          VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
    sex             CHAR(1)      NOT NULL DEFAULT '0' COMMENT '性别：0未知 1男 2女',
    status          CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
    login_ip        VARCHAR(64)  DEFAULT NULL COMMENT '最后登录IP',
    login_time      DATETIME     DEFAULT NULL COMMENT '最后登录时间',
    pwd_update_time DATETIME     DEFAULT NULL COMMENT '密码最后修改时间',
    create_by       VARCHAR(64)  DEFAULT NULL,
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64)  DEFAULT NULL,
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500) DEFAULT NULL,
    del_flag        TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY idx_user_dept (dept_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '系统用户（民警/工作人员）';

CREATE TABLE IF NOT EXISTS sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    code        VARCHAR(32)  NOT NULL COMMENT '角色编码',
    name        VARCHAR(64)  NOT NULL COMMENT '角色名称',
    data_scope  CHAR(1)      NOT NULL DEFAULT '2' COMMENT '数据范围：1全部 2本部门 3本部门及以下 4仅本人 5自定义部门',
    sort_order  INT          NOT NULL DEFAULT 0,
    status      CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
    builtin     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否内置角色：1是（禁止删除）0否',
    create_by   VARCHAR(64)  DEFAULT NULL,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64)  DEFAULT NULL,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark      VARCHAR(500) DEFAULT NULL,
    del_flag    TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '角色';

CREATE TABLE IF NOT EXISTS sys_menu (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '菜单ID',
    parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父菜单ID',
    name        VARCHAR(64)  NOT NULL COMMENT '菜单名称',
    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
    path        VARCHAR(128) DEFAULT NULL COMMENT '路由地址',
    component   VARCHAR(128) DEFAULT NULL COMMENT '前端组件路径',
    menu_type   CHAR(1)      NOT NULL COMMENT '类型：M目录 C菜单 F按钮',
    visible     CHAR(1)      NOT NULL DEFAULT '0' COMMENT '是否显示：0显示 1隐藏',
    icon        VARCHAR(64)  DEFAULT NULL COMMENT '菜单图标',
    perms       VARCHAR(100) DEFAULT NULL COMMENT '权限标识，如 alarm:add',
    status      CHAR(1)      NOT NULL DEFAULT '0',
    create_by   VARCHAR(64)  DEFAULT NULL,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64)  DEFAULT NULL,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark      VARCHAR(500) DEFAULT NULL,
    del_flag    TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_menu_parent (parent_id),
    KEY idx_menu_perms (perms)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '菜单与权限';

CREATE TABLE IF NOT EXISTS sys_user_role (
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (user_id, role_id),
    KEY idx_ur_role (role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '用户-角色关联';

CREATE TABLE IF NOT EXISTS sys_role_menu (
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, menu_id),
    KEY idx_rm_menu (menu_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '角色-菜单关联';

CREATE TABLE IF NOT EXISTS sys_role_dept (
    role_id BIGINT NOT NULL,
    dept_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, dept_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '角色-自定义数据范围部门';

CREATE TABLE IF NOT EXISTS sys_dict_type (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(64)  NOT NULL COMMENT '字典类型编码，如 ALARM_TYPE',
    name        VARCHAR(100) NOT NULL COMMENT '字典名称',
    sort_order  INT          NOT NULL DEFAULT 0,
    status      CHAR(1)      NOT NULL DEFAULT '0',
    create_by   VARCHAR(64)  DEFAULT NULL,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64)  DEFAULT NULL,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark      VARCHAR(500) DEFAULT NULL,
    del_flag    TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_type_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '数据字典类型';

CREATE TABLE IF NOT EXISTS sys_dict_item (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    dict_type_id BIGINT       NOT NULL COMMENT '所属字典类型ID',
    code         VARCHAR(64)  NOT NULL COMMENT '字典项编码',
    name         VARCHAR(100) NOT NULL COMMENT '字典项名称',
    value        VARCHAR(255) DEFAULT NULL COMMENT '字典项值',
    sort_order   INT          NOT NULL DEFAULT 0,
    status       CHAR(1)      NOT NULL DEFAULT '0',
    create_by    VARCHAR(64)  DEFAULT NULL,
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by    VARCHAR(64)  DEFAULT NULL,
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark       VARCHAR(500) DEFAULT NULL,
    del_flag     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_item (dict_type_id, code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '数据字典项';

CREATE TABLE IF NOT EXISTS sys_oper_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    module        VARCHAR(64)  DEFAULT NULL COMMENT '所属模块',
    business_type VARCHAR(16)  DEFAULT NULL COMMENT '业务类型：INSERT/UPDATE/DELETE/EXPORT/GRANT/OTHER',
    method        VARCHAR(200) DEFAULT NULL COMMENT '方法名称',
    request_method VARCHAR(16) DEFAULT NULL COMMENT 'HTTP 方法',
    operator_id   BIGINT       DEFAULT NULL COMMENT '操作人ID',
    operator_name VARCHAR(64)  DEFAULT NULL COMMENT '操作人账号',
    dept_name     VARCHAR(64)  DEFAULT NULL COMMENT '操作人部门',
    oper_ip       VARCHAR(64)  DEFAULT NULL COMMENT '主机地址',
    oper_param    TEXT         DEFAULT NULL COMMENT '请求参数（敏感字段已脱敏）',
    json_result   TEXT         DEFAULT NULL COMMENT '返回结果摘要',
    status        CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态：0成功 1异常',
    error_msg     VARCHAR(1000) DEFAULT NULL COMMENT '错误消息',
    cost_time     BIGINT       NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
    oper_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_oper_time (oper_time),
    KEY idx_oper_operator (operator_id, oper_time),
    KEY idx_oper_module (module, business_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '操作审计日志';

CREATE TABLE IF NOT EXISTS sys_login_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    username   VARCHAR(64)  NOT NULL COMMENT '登录账号',
    ip         VARCHAR(64)  DEFAULT NULL,
    browser    VARCHAR(64)  DEFAULT NULL COMMENT '浏览器',
    os         VARCHAR(64)  DEFAULT NULL COMMENT '操作系统',
    status     CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态：0成功 1失败',
    msg        VARCHAR(255) DEFAULT NULL COMMENT '提示消息',
    login_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_login_time (login_time),
    KEY idx_login_username (username, login_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '登录审计日志';

-- 号段发号表：业务编号采用「号段模式」生成，避免每次取号都压库
CREATE TABLE IF NOT EXISTS sys_sequence (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    biz_type    VARCHAR(32) NOT NULL COMMENT '业务类型：ALARM/CASE/PERSON/PLACE/ITEM/WARN',
    prefix      VARCHAR(16) NOT NULL DEFAULT '' COMMENT '编号前缀，如 JQ',
    next_val    BIGINT      NOT NULL DEFAULT 1 COMMENT '下一个可用号段起点',
    step        INT         NOT NULL DEFAULT 1000 COMMENT '号段步长',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_seq_biz (biz_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '号段发号表';

-- ------------------------------------------------------------
-- 二、业务数据
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS biz_place (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '场所ID',
    code         VARCHAR(32)   NOT NULL COMMENT '场所编号',
    name         VARCHAR(100)  NOT NULL COMMENT '场所名称',
    place_type   VARCHAR(32)   NOT NULL COMMENT '场所类别（字典 PLACE_TYPE）',
    address      VARCHAR(255)  NOT NULL COMMENT '详细地址',
    longitude    DECIMAL(10, 6) DEFAULT NULL COMMENT '经度',
    latitude     DECIMAL(10, 6) DEFAULT NULL COMMENT '纬度',
    manager      VARCHAR(50)   DEFAULT NULL COMMENT '负责人',
    phone        VARCHAR(20)   DEFAULT NULL COMMENT '联系电话',
    risk_level   VARCHAR(16)   NOT NULL DEFAULT 'LOW' COMMENT '风险等级（字典 RISK_LEVEL）',
    is_key       TINYINT       NOT NULL DEFAULT 0 COMMENT '是否重点关注：1是 0否',
    alarm_count  INT           NOT NULL DEFAULT 0 COMMENT '近30天警情数（冗余计数，供列表排序与预警使用）',
    dept_id      BIGINT        NOT NULL COMMENT '管辖部门ID',
    status       CHAR(1)       NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
    create_by    VARCHAR(64)   DEFAULT NULL,
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by    VARCHAR(64)   DEFAULT NULL,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark       VARCHAR(500)  DEFAULT NULL,
    del_flag     TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_place_code (code),
    KEY idx_place_dept (dept_id),
    KEY idx_place_risk (risk_level, is_key),
    KEY idx_place_name (name),
    KEY idx_place_type (place_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '场所';

CREATE TABLE IF NOT EXISTS biz_person (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '人员ID',
    code           VARCHAR(32)  NOT NULL COMMENT '人员编号',
    name           VARCHAR(50)  NOT NULL COMMENT '姓名',
    gender         CHAR(1)      NOT NULL DEFAULT '0' COMMENT '性别：0未知 1男 2女',
    id_number      VARCHAR(255) DEFAULT NULL COMMENT '身份证号（AES 密文，禁止明文落库）',
    id_number_hash CHAR(64)     DEFAULT NULL COMMENT '身份证号 HMAC-SHA256 摘要，用于精确查询',
    phone          VARCHAR(255) DEFAULT NULL COMMENT '联系电话（AES 密文）',
    phone_hash     CHAR(64)     DEFAULT NULL COMMENT '电话 HMAC-SHA256 摘要',
    person_type    VARCHAR(32)  NOT NULL COMMENT '人员类别（字典 PERSON_TYPE）',
    address        VARCHAR(255) DEFAULT NULL COMMENT '住址',
    risk_level     VARCHAR(16)  NOT NULL DEFAULT 'LOW' COMMENT '风险等级（字典 RISK_LEVEL）',
    dept_id        BIGINT       NOT NULL COMMENT '管辖部门ID',
    create_by      VARCHAR(64)  DEFAULT NULL,
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      VARCHAR(64)  DEFAULT NULL,
    update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark         VARCHAR(500) DEFAULT NULL,
    del_flag       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_person_code (code),
    UNIQUE KEY uk_person_id_hash (id_number_hash),
    KEY idx_person_phone_hash (phone_hash),
    KEY idx_person_name (name),
    KEY idx_person_type_risk (person_type, risk_level),
    KEY idx_person_dept (dept_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '人员';

CREATE TABLE IF NOT EXISTS biz_alarm (
    id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '警情ID',
    code                VARCHAR(32)  NOT NULL COMMENT '警情编号',
    title               VARCHAR(100) NOT NULL COMMENT '警情标题',
    alarm_type          VARCHAR(32)  NOT NULL COMMENT '警情类型（字典 ALARM_TYPE）',
    alarm_time          DATETIME     NOT NULL COMMENT '报警时间',
    place_id            BIGINT       DEFAULT NULL COMMENT '关联场所ID',
    address             VARCHAR(255) NOT NULL COMMENT '发生地点',
    longitude           DECIMAL(10, 6) DEFAULT NULL COMMENT '经度',
    latitude            DECIMAL(10, 6) DEFAULT NULL COMMENT '纬度',
    reporter            VARCHAR(50)  DEFAULT NULL COMMENT '报警人',
    reporter_phone      VARCHAR(255) DEFAULT NULL COMMENT '报警人电话（AES 密文）',
    reporter_phone_hash CHAR(64)     DEFAULT NULL COMMENT '报警人电话摘要',
    source              VARCHAR(32)  NOT NULL DEFAULT 'PHONE_110' COMMENT '警情来源（字典 ALARM_SOURCE）',
    level               VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT '紧急程度（字典 ALARM_LEVEL）',
    status              VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT '处置状态（字典 ALARM_STATUS）',
    description         TEXT         DEFAULT NULL COMMENT '警情描述',
    is_warning          TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已触发预警：1是 0否',
    dept_id             BIGINT       NOT NULL COMMENT '接警单位ID',
    handle_user_id      BIGINT       DEFAULT NULL COMMENT '处警人ID',
    handle_time         DATETIME     DEFAULT NULL COMMENT '处警时间',
    handle_result       VARCHAR(500) DEFAULT NULL COMMENT '处置结果',
    close_time          DATETIME     DEFAULT NULL COMMENT '结案（归档）时间',
    create_by           VARCHAR(64)  DEFAULT NULL,
    create_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64)  DEFAULT NULL,
    update_time         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT NULL,
    del_flag            TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_alarm_code (code),
    KEY idx_alarm_time (alarm_time),
    KEY idx_alarm_place_time (place_id, alarm_time),
    KEY idx_alarm_dept_time (dept_id, alarm_time),
    KEY idx_alarm_status_level (status, level),
    KEY idx_alarm_type_time (alarm_type, alarm_time),
    KEY idx_alarm_reporter_phone (reporter_phone_hash)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '警情';

CREATE TABLE IF NOT EXISTS biz_case (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '案件ID',
    code        VARCHAR(32)   NOT NULL COMMENT '案件编号',
    name        VARCHAR(100)  NOT NULL COMMENT '案件名称',
    case_type   VARCHAR(32)   NOT NULL COMMENT '案件类型（字典 CASE_TYPE）',
    filing_time DATETIME      NOT NULL COMMENT '立案时间',
    status      VARCHAR(16)   NOT NULL DEFAULT 'NOT_FILED' COMMENT '案件状态（字典 CASE_STATUS）',
    alarm_id    BIGINT        DEFAULT NULL COMMENT '来源警情ID',
    place_id    BIGINT        DEFAULT NULL COMMENT '案发场所ID',
    dept_id     BIGINT        NOT NULL COMMENT '办案部门ID',
    officer_id  BIGINT        DEFAULT NULL COMMENT '承办民警ID',
    amount      DECIMAL(14, 2) DEFAULT NULL COMMENT '涉案金额（元）',
    description TEXT          DEFAULT NULL COMMENT '案情描述',
    close_time  DATETIME      DEFAULT NULL COMMENT '结案时间',
    create_by   VARCHAR(64)   DEFAULT NULL,
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64)   DEFAULT NULL,
    update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark      VARCHAR(500)  DEFAULT NULL,
    del_flag    TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_case_code (code),
    KEY idx_case_status (status),
    KEY idx_case_dept_filing (dept_id, filing_time),
    KEY idx_case_alarm (alarm_id),
    KEY idx_case_officer (officer_id),
    KEY idx_case_type (case_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '案件';

-- 案件-人员关联：相比原系统纯多对多，增加「角色」维度（嫌疑人/受害人/证人）
CREATE TABLE IF NOT EXISTS biz_case_person (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    case_id     BIGINT      NOT NULL COMMENT '案件ID',
    person_id   BIGINT      NOT NULL COMMENT '人员ID',
    role_type   VARCHAR(16) NOT NULL COMMENT '在案件中的角色（字典 CASE_PERSON_ROLE）',
    remark      VARCHAR(255) DEFAULT NULL,
    create_by   VARCHAR(64) DEFAULT NULL,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_case_person_role (case_id, person_id, role_type),
    KEY idx_cp_person (person_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '案件-人员关联';

CREATE TABLE IF NOT EXISTS biz_item (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '物品ID',
    code          VARCHAR(32)   NOT NULL COMMENT '物品编号',
    name          VARCHAR(100)  NOT NULL COMMENT '物品名称',
    item_type     VARCHAR(32)   NOT NULL COMMENT '物品类别（字典 ITEM_TYPE）',
    quantity      INT           NOT NULL DEFAULT 1 COMMENT '数量',
    value         DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '价值（元）',
    status        VARCHAR(16)   NOT NULL DEFAULT 'IN_STOCK' COMMENT '物品状态（字典 ITEM_STATUS）',
    case_id       BIGINT        DEFAULT NULL COMMENT '所属案件ID',
    dept_id       BIGINT        NOT NULL COMMENT '保管部门ID',
    keeper        VARCHAR(50)   DEFAULT NULL COMMENT '保管人',
    register_time DATETIME      NOT NULL COMMENT '登记时间',
    create_by     VARCHAR(64)   DEFAULT NULL,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     VARCHAR(64)   DEFAULT NULL,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark        VARCHAR(500)  DEFAULT NULL,
    del_flag      TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_code (code),
    KEY idx_item_case (case_id),
    KEY idx_item_status (status),
    KEY idx_item_dept (dept_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '涉案物品';

CREATE TABLE IF NOT EXISTS biz_share_record (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '共享记录ID',
    code            VARCHAR(32) NOT NULL COMMENT '共享单号',
    from_dept_id    BIGINT      NOT NULL COMMENT '发起部门ID',
    to_dept_id      BIGINT      NOT NULL COMMENT '接收部门ID',
    data_type       VARCHAR(32) NOT NULL COMMENT '数据类型（字典 SHARE_DATA_TYPE）',
    data_ids        JSON        DEFAULT NULL COMMENT '共享的数据ID集合',
    data_count      INT         NOT NULL DEFAULT 0 COMMENT '共享条数',
    reason          VARCHAR(500) DEFAULT NULL COMMENT '共享事由',
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '状态（字典 SHARE_STATUS）',
    apply_user_id   BIGINT      NOT NULL COMMENT '申请人ID',
    apply_time      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    approve_user_id BIGINT      DEFAULT NULL COMMENT '审批人ID',
    approve_time    DATETIME    DEFAULT NULL COMMENT '审批时间',
    approve_note    VARCHAR(500) DEFAULT NULL COMMENT '审批意见',
    expire_time     DATETIME    DEFAULT NULL COMMENT '共享授权到期时间',
    create_by       VARCHAR(64) DEFAULT NULL,
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT NULL,
    update_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500) DEFAULT NULL,
    del_flag        TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_share_code (code),
    KEY idx_share_from_to (from_dept_id, to_dept_id, status),
    KEY idx_share_to_status (to_dept_id, status),
    KEY idx_share_apply_user (apply_user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '跨部门数据共享记录';

-- ------------------------------------------------------------
-- 三、预警引擎
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS warn_rule (
    id                BIGINT        NOT NULL AUTO_INCREMENT COMMENT '规则ID',
    code              VARCHAR(32)   NOT NULL COMMENT '规则编码',
    name              VARCHAR(100)  NOT NULL COMMENT '规则名称',
    rule_type         VARCHAR(32)   NOT NULL COMMENT '规则类型：PLACE_RISK/PERSON_RISK/ALARM_FREQ/ALARM_CLUSTER',
    metric_key        VARCHAR(64)   NOT NULL COMMENT '监控指标键，由规则执行器解释',
    compare_op        VARCHAR(8)    NOT NULL DEFAULT 'GTE' COMMENT '比较运算符：GT/GTE/LT/LTE/EQ',
    threshold         DECIMAL(18, 4) NOT NULL COMMENT '阈值',
    time_window_hours INT           NOT NULL DEFAULT 24 COMMENT '统计时间窗（小时）',
    scope_type        VARCHAR(16)   NOT NULL DEFAULT 'ALL' COMMENT '作用范围：ALL全部 DEPT部门 PLACE_TYPE场所类型',
    scope_value       VARCHAR(255)  DEFAULT NULL COMMENT '作用范围取值',
    level             VARCHAR(16)   NOT NULL DEFAULT 'MEDIUM' COMMENT '预警级别：LOW/MEDIUM/HIGH/CRITICAL',
    cron              VARCHAR(64)   NOT NULL DEFAULT '0 */10 * * * ?' COMMENT '调度表达式（Quartz Cron）',
    dedup_hours       INT           NOT NULL DEFAULT 24 COMMENT '去重窗口（小时），同一键在该窗口内不重复预警',
    is_enabled        TINYINT       NOT NULL DEFAULT 1 COMMENT '是否启用：1是 0否',
    sort_order        INT           NOT NULL DEFAULT 0,
    description       VARCHAR(500)  DEFAULT NULL COMMENT '规则说明',
    create_by         VARCHAR(64)   DEFAULT NULL,
    create_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by         VARCHAR(64)   DEFAULT NULL,
    update_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark            VARCHAR(500)  DEFAULT NULL,
    del_flag          TINYINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warn_rule_code (code),
    KEY idx_warn_rule_enabled (is_enabled, rule_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '预警规则';

CREATE TABLE IF NOT EXISTS warn_record (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '预警记录ID',
    code              VARCHAR(32)  NOT NULL COMMENT '预警编号',
    rule_id           BIGINT       DEFAULT NULL COMMENT '关联规则ID',
    rule_code         VARCHAR(32)  DEFAULT NULL COMMENT '规则编码快照',
    rule_name         VARCHAR(100) DEFAULT NULL COMMENT '规则名称快照',
    title             VARCHAR(200) NOT NULL COMMENT '预警标题',
    level             VARCHAR(16)  NOT NULL COMMENT '预警级别：LOW/MEDIUM/HIGH/CRITICAL',
    status            VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待处理 ASSIGNED已派发 PROCESSING处理中 REVIEWING待复核 RESOLVED已解决 CLOSED已关闭',
    dedup_key         VARCHAR(191) NOT NULL COMMENT '去重键，如 PLACE_RISK:12:20261219',
    active_key        VARCHAR(191) GENERATED ALWAYS AS (IF(status IN ('PENDING', 'ASSIGNED', 'PROCESSING', 'REVIEWING'), dedup_key, NULL)) STORED COMMENT '活跃预警唯一键：仅未结案的预警参与唯一约束，结案后置空释放',
    content           TEXT         DEFAULT NULL COMMENT '预警详情',
    payload           JSON         DEFAULT NULL COMMENT '指标明细快照（触发值、阈值、样本ID等）',
    related_alarm_id  BIGINT       DEFAULT NULL COMMENT '关联警情ID',
    related_place_id  BIGINT       DEFAULT NULL COMMENT '关联场所ID',
    related_person_id BIGINT       DEFAULT NULL COMMENT '关联人员ID',
    dept_id           BIGINT       NOT NULL COMMENT '责任部门ID',
    assignee_id       BIGINT       DEFAULT NULL COMMENT '承办人ID',
    handle_user_id    BIGINT       DEFAULT NULL COMMENT '处理人ID',
    handle_note       VARCHAR(1000) DEFAULT NULL COMMENT '处理意见',
    handle_time       DATETIME     DEFAULT NULL COMMENT '处理时间',
    resolve_time      DATETIME     DEFAULT NULL COMMENT '解决时间',
    create_by         VARCHAR(64)  DEFAULT NULL,
    create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by         VARCHAR(64)  DEFAULT NULL,
    update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark            VARCHAR(500) DEFAULT NULL,
    del_flag          TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warn_code (code),
    UNIQUE KEY uk_warn_active (active_key),
    KEY idx_warn_status_level (status, level),
    KEY idx_warn_dept_time (dept_id, create_time),
    KEY idx_warn_rule_time (rule_id, create_time),
    KEY idx_warn_assignee (assignee_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '预警记录';

CREATE TABLE IF NOT EXISTS warn_handle_log (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    record_id   BIGINT        NOT NULL COMMENT '预警记录ID',
    action      VARCHAR(16)   NOT NULL COMMENT '动作：CREATE/ASSIGN/ACCEPT/HANDLE/SUBMIT_REVIEW/REVIEW_PASS/REVIEW_REJECT/CLOSE',
    from_status VARCHAR(16)   DEFAULT NULL COMMENT '变更前状态',
    to_status   VARCHAR(16)   DEFAULT NULL COMMENT '变更后状态',
    user_id     BIGINT        DEFAULT NULL COMMENT '操作人ID',
    user_name   VARCHAR(64)   DEFAULT NULL COMMENT '操作人姓名',
    note        VARCHAR(1000) DEFAULT NULL COMMENT '处理说明',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_warn_log_record (record_id, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT '预警处置流水';
