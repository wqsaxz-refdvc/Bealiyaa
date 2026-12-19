# 智慧公安综合管理系统（Java 重写版）

> 原型是 Django + SQLite 的毕业设计；本项目用 **Java 17 + Spring Boot 3 + MySQL 8 + Redis** 全量重写并改良，
> 目标是达到企业级 Java 后端开发岗位的代码水平：权限与安全、性能与高并发、智能预警、工程化四个方向都有可讲述的设计。

## 1. 技术栈

| 层次 | 选型 | 说明 |
|---|---|---|
| 后端框架 | Spring Boot 3.3.5 / Spring Security 6 / Jakarta EE | 前后端分离，JWT 无状态认证 |
| ORM | MyBatis-Plus 3.5.12 + 自定义 XML | 复杂查询写 XML，保留 SQL 可控性 |
| 数据库 | MySQL 8.0（InnoDB / utf8mb4） | Flyway 管理版本化迁移 |
| 缓存与锁 | Redis + Redisson | 会话、字典缓存、统计缓存、限流、分布式锁 |
| 调度 | Quartz（RAMJobStore，规则持久化在 MySQL） | 预警规则可动态启停与重调度 |
| 实时推送 | SSE（Server-Sent Events） | 预警产生后主动推送到前端 |
| 报表 | EasyExcel 3.3.4 | 导入导出走流式分批，不一次性加载全量 |
| 文档 | SpringDoc OpenAPI 3 / Swagger UI | 在线接口文档 |
| 前端 | Vue 3 + Vite 6 + Element Plus + Pinia + Vue Router + ECharts | 动态路由与按钮级权限由后端下发 |
| 工程化 | Maven 多模块、JUnit 5 + Mockito、Docker Compose、GitHub Actions | 单元测试、容器化、CI |

## 2. 工程结构

```
smart-police-java/
├── backend/                       Maven 多模块（父 POM：backend/pom.xml）
│   ├── smart-police-common/       通用层：统一响应、异常、注解与切面、工具、配置
│   ├── smart-police-system/       系统管理：认证授权、用户、角色、菜单、部门、字典、审计、号段发号
│   ├── smart-police-biz/          业务：警情、案件、人员、场所、物品、数据共享
│   ├── smart-police-warning/      预警引擎：规则、扫描调度、实时推送、处置闭环
│   ├── smart-police-analysis/     统计分析：驾驶舱、统计图表、报表
│   └── smart-police-admin/        启动模块：应用入口、配置、Flyway 迁移、API 文档
├── frontend/                      Vue 3 + Vite + Element Plus
├── deploy/                        Dockerfile、Nginx、压测脚本
├── docs/                          开发规范、论文/设计文档、面试亮点说明
└── docker-compose.yml             MySQL + Redis + 后端 + 前端 一键启动
```

依赖方向单向：`common ← system ← biz ← warning ← analysis ← admin`。
接口契约、编码约定、状态机见 [docs/开发规范.md](docs/开发规范.md)。

## 3. 功能概览

- **系统管理**：用户、角色、菜单（目录/菜单/按钮三级权限）、部门、字典、操作审计、登录审计
- **警情管理**：接警登记、处置流转（待处理 → 处理中 → 已处理）、场所关联、游标分页、流式导出
- **案件管理**：立案、状态机（未立案 → 已立案 → 侦查中 → 已结案）、案件-人员关联（嫌疑人/受害人/证人）、导出
- **人员管理**：身份证号、手机号 AES 加密落库 + HMAC 摘要精确查询、出参按权限脱敏、Excel 脱敏导出
- **场所管理**：重点场所台账、风险等级、近 30 天警情数冗余计数、Excel 批量导入
- **涉案物品**：登记、状态流转、案件关联
- **数据共享**：跨部门共享申请 → 审批 → 接收，授权带有效期，审批人不能审批自己的申请
- **预警引擎**：可配置规则（阈值/时间窗/作用范围/去重窗口）+ Quartz 动态调度 + SSE 推送 + 处置闭环与流水
- **统计分析**：驾驶舱总览、趋势与分布、跨维度报表，热点结果 Redis 缓存

## 4. 快速开始（本机开发）

### 4.1 准备中间件
- MySQL 8.0+，创建库 `smart_police`（字符集 `utf8mb4` / `utf8mb4_0900_ai_ci`）
- Redis 5.0+（默认 `127.0.0.1:6379`）

表结构与种子数据由 Flyway 在应用启动时自动迁移，无需手工执行 SQL。

### 4.2 配置本机密钥
```bash
cp backend/smart-police-admin/src/main/resources/application-local.yml.example \
   backend/smart-police-admin/src/main/resources/application-local.yml
```
填入 MySQL 密码与三个密钥（AES 密钥 16 位、HMAC 密钥、JWT 密钥 ≥ 32 位）。
该文件已加入 `.gitignore`，不会被提交。

### 4.3 构建与启动后端
```bash
cd backend
mvn -B clean package -DskipTests
java -jar smart-police-admin/target/smart-police-admin-1.0.0.jar
```
- 接口根路径：`http://127.0.0.1:8080/api`
- Swagger UI：`http://127.0.0.1:8080/api/swagger-ui.html`
- 健康检查：`http://127.0.0.1:8080/api/actuator/health`
- 种子测试账号：`admin / 123456`（超级管理员）；另有所长、办案民警、审批员、情报分析员等角色账号，密码相同

### 4.4 启动前端
```bash
cd frontend
npm install
npm run dev      # 开发：http://localhost:5173
npm run build    # 生产构建：dist/
```
详见 [frontend/README.md](frontend/README.md)。

## 5. Docker 一键启动

需要本机已安装 Docker Desktop（Windows 需启用 WSL 2）。

```bash
cp .env.example .env        # 填写 MySQL 密码与三个密钥
docker compose up -d --build
```

启动后：前端 `http://localhost`、后端 `http://localhost:8080/api`、MySQL `3306`、Redis `6379`。
数据卷 `mysql-data` / `redis-data` 持久化；`docker compose down` 不会丢数据。

几点说明：

- 后端容器跑 `prod` profile（日志 INFO，MyBatis 不逐条打印 SQL）。要看 SQL 把 `docker-compose.yml` 里的
  `SPRING_PROFILES_ACTIVE` 改回 `dev`。
- `.dockerignore` 已排除 `target`、`node_modules`、`.env*` 与 `application-local.yml`，本地密钥文件不会被打进镜像。
- 后端 `stop_grace_period` 设为 40 秒：审计日志异步队列停机最多等 30 秒，Compose 默认的 10 秒会把容器强杀、丢日志。
- **国内网络下 Docker Hub 可能不可达**（DNS 污染）。在 Docker Desktop → Settings → Docker Engine 的 JSON 里加镜像加速器，
  然后 Apply & Restart：

  ```json
  { "registry-mirrors": ["https://docker.m.daocloud.io", "https://docker.1ms.run"] }
  ```

- **本机已装 MySQL / Redis 时会端口冲突**（3306 / 6379）。可临时停掉本机服务，或用工程外的 override 改宿主端口：

  ```yaml
  # override.yml
  services:
    mysql:
      ports: !override
        - "13306:3306"
  ```

  ```bash
  docker compose -f docker-compose.yml -f /path/to/override.yml up -d
  ```

## 6. 单元测试与 CI

```bash
cd backend
mvn -B verify          # 编译 + 运行全部单元测试
```

已覆盖：敏感字段加解密与摘要、脱敏规则、树形结构构建、号段发号器（并发唯一性、预加载、故障降级）。
GitHub Actions（`.github/workflows/ci.yml`）在 push / PR 时自动执行后端 `mvn verify` 与前端 `npm run build`。

## 7. 性能压测

`deploy/perf/seed-perf-data.sql` 生成约 150 万行压测数据（警情 100 万、案件 20 万、物品 10 万、人员 5 万、场所 5000、案件-人员关联 10 万），
`deploy/perf/clean-perf-data.sql` 一键清理（压测数据统一标记 `create_by = 'perf'`）。

```bash
mysql -uroot -p --database=smart_police < deploy/perf/seed-perf-data.sql
```

压测对比数据与结论见 [docs/性能优化说明.md](docs/性能优化说明.md)。

## 8. 文档索引

| 文档 | 内容 |
|---|---|
| [docs/开发规范.md](docs/开发规范.md) | 分层职责、编码约定、数据权限、接口契约、状态机 |
| [docs/论文-系统设计.md](docs/论文-系统设计.md) | 需求分析、总体设计、数据库设计、详细实现 |
| [docs/面试亮点说明.md](docs/面试亮点说明.md) | 四个方向的技术亮点、问题-方案-效果、常见追问 |
| [docs/性能优化说明.md](docs/性能优化说明.md) | 索引设计、分页策略、缓存策略与压测对比 |
| [frontend/README.md](frontend/README.md) | 前端目录结构、启动方式、新增页面的标准步骤 |

## 9. 与原 Django 版的差异

| 维度 | 原版（Django + SQLite） | 本项目（Spring Boot + MySQL） |
|---|---|---|
| 认证 | Session | JWT 访问令牌 + 刷新令牌 + Redis 会话 |
| 权限 | 页面级 | 按钮级权限标识 + 五种数据范围（SQL 层自动追加条件） |
| 敏感数据 | 明文存储 | AES 加密落库 + HMAC 摘要查询 + 出参脱敏 |
| 编号 | 数据库自增或时间戳 | 号段模式（双 Buffer 预加载），可读、带前缀与日期 |
| 分页 | offset 分页 | offset + 游标分页（深分页不劣化） |
| 预警 | 无 | 可配置规则引擎 + Quartz 调度 + SSE 推送 + 处置闭环 |
| 部署 | 手工启动 | Docker Compose 一键启动 + Flyway 自动迁移 + CI |
