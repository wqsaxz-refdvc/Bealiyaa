# 智慧公安综合管理系统 · 前端（smart-police-frontend）

基于 **Vue 3 + Vite 6 + Element Plus + Pinia + Vue Router 4 + Axios** 的管理端前端，已对接 `smart-police-java` 后端（context-path = `/api`）。当前已实现登录、首页占位及 7 个系统管理页面（用户、角色、菜单、部门、字典、操作日志、登录日志）；后端路由表中尚未实现的业务菜单会自动回退到「功能建设中」占位页，不会白屏。

---

## 1. 技术栈与环境要求

| 项 | 版本 / 说明 |
| --- | --- |
| Node.js | `>= 18`（实测 Node v24.2.0 / npm 11.3.0） |
| 包管理器 | npm，建议 registry 使用 `https://registry.npmmirror.com` |
| 框架 | Vue 3.5（全部使用 `<script setup>`） |
| 构建 | Vite 6 + `@vitejs/plugin-vue` |
| UI | Element Plus 2.x + `@element-plus/icons-vue`（全量图标全局注册） |
| 状态 / 路由 | Pinia 2.x、Vue Router 4.x |
| 请求 / 时间 | Axios 1.x、dayjs |
| 图表 | ECharts 5（已预装，首页尚未接入图表） |

---

## 2. 快速开始

```bash
cd smart-police-java/frontend

# 1) 配置镜像源（国内网络建议）
npm config set registry https://registry.npmmirror.com

# 2) 安装依赖（Dockerfile 内使用 npm ci 严格按 package-lock.json 安装）
npm install --no-audit --no-fund

# 3) 启动开发服务器：http://localhost:5173
#    /api 原样代理到 http://127.0.0.1:8080（后端 context-path 本身是 /api，不做 rewrite）
npm run dev

# 4) 生产构建，产物输出到 dist/
npm run build

# 5) 本地预览构建产物（可选，不含 /api 代理，需自行配反向代理或直连后端）
npm run preview
```

启动前请确认后端已在 `http://127.0.0.1:8080/api` 运行；开发时浏览器只访问 5173，由 Vite 代理转发。

### 环境变量

变量文件位于根目录，构建期注入，修改后需重启 dev server / 重新构建：

| 文件 | 变量 | 值 | 说明 |
| --- | --- | --- | --- |
| `.env.development` | `VITE_API_BASE_URL` | `/api` | 走 Vite 代理 |
| `.env.development` | `VITE_APP_TITLE` | 智慧公安综合管理系统 | 登录页品牌文字等兜底标题 |
| `.env.production` | `VITE_API_BASE_URL` | `/api` | 走 Nginx 反向代理 |
| `.env.production` | `VITE_APP_TITLE` | 智慧公安综合管理系统 | 同上 |

`src/utils/request.js` 中 axios 的 `baseURL` 取自 `VITE_API_BASE_URL`，接口里写的都是相对路径（如 `/auth/login`）。因为前端与后端的 `/api` 前缀一致，**代理和反向代理都不能重写去掉 `/api`**。

---

## 3. 容器化部署

- `Dockerfile`：两阶段构建。第一阶段 `node:20-alpine`，设置 npmmirror，`npm ci` 后 `npm run build`；第二阶段 `nginx:1.27-alpine`，拷贝 `dist/` 到 `/usr/share/nginx/html`，暴露 80 端口。
- `nginx.conf`：
  - `try_files $uri $uri/ /index.html;` —— SPA history 路由回退，刷新 `/system/user` 不再 404；
  - gzip 压缩、`/assets/` 长缓存、`index.html` 不缓存；
  - `location /api/` 反向代理到 `http://backend:8080`，`proxy_pass http://backend:8080;` **不带尾斜杠**，保留 `/api` 前缀。

```bash
cd smart-police-java/frontend
docker build -t smart-police-frontend:latest .
# 需与后端容器处于同一 Docker 网络，且后端服务名为 backend、端口 8080
docker run -d --name smart-police-frontend --network <backend所在网络> -p 80:80 smart-police-frontend:latest
```

如果后端容器名/地址不是 `backend:8080`，请调整 `nginx.conf` 中 `proxy_pass` 的主机名与端口。

---

## 4. 目录结构

```text
frontend/
├─ .env.development / .env.production   # 环境变量
├─ index.html                           # HTML 入口（标题取自 VITE_APP_TITLE）
├─ vite.config.js                       # @ 别名、dev 代理、构建配置
├─ Dockerfile / nginx.conf              # 容器化与 Nginx 配置
├─ public/favicon.svg
└─ src/
   ├─ main.js                           # 应用入口：Pinia、Router、Element Plus(zh-cn)、全局图标、指令、样式
   ├─ App.vue
   ├─ styles/index.css                  # 警务蓝主题变量、卡片/表格/操作列/弹层通用样式
   ├─ api/                              # 接口封装（与后端路径一一对应）
   │  ├─ auth.js                        # 登录/登出/刷新/用户信息/路由/改密
   │  └─ system/{user,role,menu,dept,dict,operlog,loginlog}.js
   ├─ stores/
   │  ├─ user.js                        # 令牌、用户信息、角色、权限点
   │  ├─ permission.js                  # 动态路由注册 + 侧边栏菜单 + 兜底 404 路由（登出时移除）
   │  ├─ dict.js                        # 字典缓存 + 并发请求合并
   │  └─ app.js                         # 侧边栏折叠状态（持久化）
   ├─ router/
   │  ├─ index.js                       # 常量路由：/login、Layout+首页、/404（不含 CatchAll）
   │  ├─ dynamic.js                     # views 组件 glob、视图解析与回退、菜单树、面包屑、路由拍平
   │  └─ guard.js                       # 路由守卫：白名单、拉取用户信息与路由、safeRedirect、页面标题
   ├─ directives/                       # v-has-permi / v-has-role
   ├─ layout/                           # Layout、侧边栏、顶部导航（面包屑/改密/退出）
   ├─ components/                       # 通用组件（见第 8 节）
   ├─ utils/                            # request/auth/permission/dict/format/constants/icons
   └─ views/
      ├─ login/index.vue                # 登录页
      ├─ dashboard/index.vue            # 首页（静态占位，不请求接口）
      ├─ error/{404,building}.vue       # 404 与「功能建设中」兜底页
      └─ system/{user,role,menu,dept,dict,operlog,loginlog}/index.vue
```

---

## 5. 后端契约与实测要点

后续开发务必以这里记录的事实为准（均经真实后端实测）：

1. **统一返回结构** `Result<T>`：`{ code, message, data, timestamp, success }`；`request.js` 响应拦截器按 `success / code` 解包，成功直接返回 `data`。
2. **分页**：请求参数 `pageNum`（从 1 开始）、`pageSize`（1–200，默认 10）；响应 `PageResult`：`{ records, total, pageNum, pageSize, hasNext }`。
3. **状态字段**：`status` 为字符串，`'0'` = 正常/成功，`'1'` = 停用/失败。
4. **时间参数（重要）**：后端 `LocalDateTime` 查询参数只接受 ISO 格式 `yyyy-MM-ddTHH:mm:ss`（带空格的 `yyyy-MM-dd HH:mm:ss` 会返回 400）。日期选择器统一用 `value-format="YYYY-MM-DDTHH:mm:ss"`，或用 `toQueryDateTime()` 转换。**展示**格式仍用 `YYYY-MM-DD HH:mm:ss`（`formatDateTime`）。
5. **认证**：`POST /auth/login` → `TokenVO`（含 `accessToken`、`refreshToken` 等）；请求头 `Authorization: Bearer <accessToken>`。`GET /auth/info` 返回 `{ user, roles, permissions }`，admin 的 `roles=['super_admin']`、`permissions` 含 `*:*:*`（前端 `hasPermi` / `v-has-permi` 已兼容通配符与 `super_admin`）。
6. **错误码**：登录失败是 HTTP 400 + 业务码 1004（不是 401）；未登录/令牌失效为 HTTP 401 + 业务码 401；无权限 403。`request.js` 仅对 HTTP 401 走刷新令牌逻辑，其余错误统一提示（1.5 秒内相同提示去重）。
7. **动态路由**：登录后调用 `GET /auth/routers`，后端返回树形路由（目录节点 `component='Layout'`，叶子页面 `path` 为绝对路径、`component` 如 `system/user/index`）。前端把叶子拍平挂到唯一 Layout 下，侧边栏按树渲染，面包屑按祖先链生成。
8. **刷新令牌已知后端缺陷**：`POST /auth/refresh` 目前即使刚登录也返回 HTTP 401「刷新令牌已失效，请重新登录」。只读定位为后端 `RedisConfig` 默认类型序列化与 `TokenService.consumeRefreshToken` 中 `userId instanceof Long` 判断不匹配（小整数反序列化成 Integer）。前端已实现「401 单飞刷新 + 重放原请求」，在后端修复后即可生效；当前后端下 access token 过期后会清理登录态并跳转登录页，属于预期降级。**不要在前端绕过或伪造刷新逻辑。**
9. **用户模块**：列表 `UserVO.roleIds` 为 `null`，只有 `GET /system/users/{id}` 才返回 `roleIds`；`UserUpdateRequest` 必填 `deptId, nickName, roleIds`；没有独立的状态接口，状态开关需要先取详情再整单 PUT。admin（id=1 / username=admin）页面层禁用停用、删除、改角色。`GENDER` 是「值字典」：`sys_user.sex` 存的是 value（0/1/2），其他业务字典存 code（如 `ALARM_TYPE=SECURITY`）。
10. **角色模块**：`GET /system/roles` 参数 `pageNum,pageSize,keyword,status`；`GET /system/roles/all` 需要 `system:role:query` 权限（`cd_director` 没有，用户页已静默降级并保留原角色）；内置角色后端拒绝修改/删除，前端只读展示；PUT 会删后重建 `role_menu` 与 `role_dept`，因此**任何局部更新（状态、基础信息、菜单、数据范围）都必须带上完整字段**，页面已从 `menu-ids` / `dept-ids` 拉取补齐。
11. **部门模块**：根部门 `id=1, parentId=0` 无法编辑/删除（后端 `requireParent(0)` 失败），前端已禁用对应按钮；`shareable` 为 1/0。
12. **菜单模块**：`menuType` 为 `M`（目录）/ `C`（菜单）/ `F`（按钮）；MyBatis-Plus `updateById` 忽略 null，编辑时清空字段要用空串 `''` 覆盖。
13. **字典模块**：字典项结构 `{ code, name, value }`；`GET /system/dict/data/{typeCode}` 登录即可访问，返回启用中的字典项；`DictSelect` 默认绑定 `code`，`GENDER` 传 `value-field="value"`，`DictTag` 自动兼容两种匹配并推断颜色。写操作后清空前端字典缓存。
14. **日志模块**：`GET /system/operlogs` 参数 `pageNum,pageSize,module`（精确）、`businessType`、`operatorName`（模糊）、`status`、`beginTime`、`endTime`；`BusinessType` 取值 `INSERT/UPDATE/DELETE/QUERY/EXPORT/IMPORT/GRANT/HANDLE/OTHER`。`GET /system/loginlogs` 参数 `username,status,beginTime,endTime`，后端无删除接口，页面仅提供查询与详情。
15. **系统管理后端没有批量删除/导出接口**，对应页面未启用工具栏的批量删除/导出按钮（组件能力已具备，留给后续有接口的业务页）。

---

## 6. 已实现页面与接口对照

| 页面 | 路由路径（后端下发） | 视图组件 `component` | 调用的后端接口 | 权限标识（按钮级） |
| --- | --- | --- | --- | --- |
| 登录 | `/login`（常量路由） | `login/index` | `POST /auth/login`、`GET /auth/info`、`GET /auth/routers` | - |
| 首页 | `/dashboard`（常量路由） | `dashboard/index` | 无（静态占位） | - |
| 用户管理 | `/system/user` | `system/user/index` | `GET /system/users`、`GET /system/users/{id}`、`POST /system/users`、`PUT /system/users/{id}`、`DELETE /system/users/{id}`、`PUT /system/users/{id}/password/reset`、`GET /system/depts/tree`、`GET /system/roles/all`（无权限时静默降级） | `system:user:add`、`system:user:edit`、`system:user:reset`、`system:user:delete`、`system:role:query`（角色列表）、`system:dept:query` |
| 角色管理 | `/system/role` | `system/role/index` | `GET /system/roles`、`POST /system/roles`、`PUT /system/roles/{id}`、`DELETE /system/roles/{id}`、`GET /system/roles/{id}/menu-ids`、`GET /system/roles/{id}/dept-ids`、`GET /system/menus/tree`、`GET /system/depts/tree` | `system:role:add`、`system:role:edit`、`system:role:delete` |
| 菜单管理 | `/system/menu` | `system/menu/index` | `GET /system/menus/tree`、`POST /system/menus`、`PUT /system/menus/{id}`、`DELETE /system/menus/{id}` | `system:menu:add`、`system:menu:edit`、`system:menu:delete` |
| 部门管理 | `/system/dept` | `system/dept/index` | `GET /system/depts/tree`、`POST /system/depts`、`PUT /system/depts/{id}`、`DELETE /system/depts/{id}` | `system:dept:add`、`system:dept:edit`、`system:dept:delete` |
| 字典管理 | `/system/dict` | `system/dict/index` | `GET /system/dict/types`、`GET /system/dict/types/{id}/items`、类型/字典项新增、修改、删除接口 | `system:dict:add`、`system:dict:edit`、`system:dict:delete` |
| 操作日志 | `/system/operlog` | `system/operlog/index` | `GET /system/operlogs`、`DELETE /system/operlogs/{id}` | `system:operlog:delete` |
| 登录日志 | `/system/loginlog` | `system/loginlog/index` | `GET /system/loginlogs` | 无（仅查询与详情） |
| 顶部导航（Layout） | - | - | `PUT /auth/password`（修改密码）、`POST /auth/logout`（退出） | - |
| 业务菜单占位 | 后端下发的其余路径（如 `/alarm/list`） | 无对应视图时自动回退 `error/building` | 无 | - |

未实现视图时，占位页会显示路由标题、原始路径和 `component`，方便直接看出该补哪个 `src/views/**.vue` 文件。

---

## 7. 脚手架机制说明

- **路由守卫**（`router/guard.js`）：白名单（`/login`、`/404`）直接放行；有令牌但未拉取用户信息时，并行请求 `/auth/info` 与 `/auth/routers`，注册动态路由后按 `safeRedirect` 重进目标页（只允许站内相对路径，防开放重定向）；拉取失败会清理令牌回登录页；页面标题取 `meta.title` + `VITE_APP_TITLE`。
- **兜底路由**：常量路由中**不包含** CatchAll。`stores/permission.js` 在动态路由注册完成后才 `router.addRoute(CATCH_ALL_ROUTE)`（重定向到 `/404`），登出时随动态路由一并移除。这样修复了刷新或直接访问 `/system/user` 时在动态路由加载前先命中 `/:pathMatch(.*)*` 落到 404 的问题。后续新增常量路由时请保持这一点。
- **动态视图解析**（`router/dynamic.js`）：`import.meta.glob('../views/**/*.vue')` 收集全部视图，`component` 规范化为 `views` 下相对路径（去前导斜杠、去 `.vue` 后缀），先匹配 `<key>` 再匹配 `<key>/index`，都找不到才回退 `error/building.vue` 并控制台告警一次。
- **401 刷新**：`utils/request.js` 使用独立 `refreshClient`（不挂拦截器）和模块级单飞 `refreshPromise`，刷新成功后重放原请求；失败则清空令牌并用 `window.location.href` 跳登录，避免与 router/store 循环依赖。`api/auth.js` 中登录接口设了 `silentError: true`，由登录页自行提示业务错误。
- **按钮权限**：`v-has-permi="'system:user:add'"`（也支持数组，满足任一即可）、`v-has-role="'super_admin'"`；`hasPermi` 兼容 `*:*:*` 与 `super_admin`。页面里的权限标识与后端菜单表 `perms` 保持一致。

---

## 8. 通用组件用法速查

所有组件在 `src/components/`，文件头部均有中文用法注释，可直接参考。

### DictSelect 字典下拉

```vue
<DictSelect v-model="query.alarmType" type="ALARM_TYPE" placeholder="警情类型" style="width: 160px" />
<DictSelect v-model="form.sex" type="GENDER" value-field="value" :clearable="false" />
```

- 默认绑定字典项 `code`（多数业务字典）；**值字典**（如 `GENDER`）传 `value-field="value"`。
- 字典由 `stores/dict.js` 缓存并合并并发请求；外部已有选项时可用 `:options` 绕过请求。
- 其余属性（`style`、`collapse-tags` 等）透传给内部 `el-select`。

### DictTag 字典标签

```vue
<DictTag type="ALARM_STATUS" :value="row.status" />
<DictTag type="GENDER" :value="row.sex" />
<DictTag type="RISK_LEVEL" :value="row.riskLevel" :options="items" />
```

- 先按 `code` 匹配，匹配不到再按 `value` 匹配；颜色由 `utils/dict.js` 推断；空值显示 `emptyText`（默认 `-`）。

### SearchForm 可折叠查询表单

```vue
<SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
  <template #default="{ collapsed }">
    <el-form-item label="账号" prop="username">
      <el-input v-model="query.username" clearable placeholder="请输入账号" style="width: 180px" />
    </el-form-item>
    <el-form-item v-if="!collapsed" label="状态" prop="status">
      <el-select v-model="query.status" clearable placeholder="全部" style="width: 140px">...</el-select>
    </el-form-item>
  </template>
</SearchForm>
```

- 高频字段直接放；低频字段用 `v-if="!collapsed"`。查询/回车 emit `search`，重置 emit `reset`（页面负责复位字段、`pageNum=1` 后重新查询）。`collapsible=false` 可隐藏展开按钮。

### TableToolbar 表格工具栏

```vue
<script setup>
const columns = ref([
  { prop: 'username', label: '账号' },
  { prop: 'phone', label: '手机号' },
  { prop: 'loginTime', label: '最后登录', visible: false }
])
const showCol = (prop) => columns.value.find((c) => c.prop === prop)?.visible !== false
</script>

<TableToolbar
  v-model:columns="columns"
  show-add add-permi="system:user:add"
  show-export export-permi="system:user:export"
  show-batch-delete batch-delete-permi="system:user:delete" :batch-delete-disabled="!selectedIds.length"
  @add="openCreate" @batch-delete="handleBatchDelete" @export="handleExport" @refresh="fetchList"
/>
```

- 语义：`showXxx` 控制该功能是否启用，`xxxPermi` 传权限标识后内部用 `hasPermi` 判断当前用户是否可见；列表无对应后端接口时不要打开 `show-batch-delete` / `show-export`。
- 默认带刷新与列显隐；额外按钮放默认插槽。表格列用 `v-if="showCol('prop')"` 联动显隐。

### Pagination 分页

```vue
<Pagination
  v-model:page-num="query.pageNum"
  v-model:page-size="query.pageSize"
  :total="total"
  @change="fetchList"
/>
```

- 与后端 `PageQuery` / `PageResult` 对齐；修改每页条数会自动回到第 1 页，且内部去重，一次操作只触发一次 `change({ pageNum, pageSize })`。

### ConfirmButton 二次确认按钮

```vue
<ConfirmButton
  v-has-permi="'system:user:delete'"
  :message="'确定删除用户「' + row.nickName + '」吗？删除后不可恢复。'"
  :loading="deletingId === row.id"
  @confirm="handleDelete(row)"
>删除</ConfirmButton>
```

- 默认是 danger 文字按钮（适合表格操作列），确认后才 emit `confirm`，取消静默忽略；`title`、`confirmButtonText`、`type`、`text`、`link`、`plain` 均可调。

---

## 9. 新增业务页面标准步骤

以后端已下发但当前显示「功能建设中」的业务菜单（如警情、案件、预警、指挥调度）为例，后续子代理按以下步骤落地：

1. **先查后端**：确认该业务模块的 Controller 路径、请求/响应字段、状态字典、时间格式与权限标识（`@PreAuthorize` 或菜单 `perms`），以实测为准，不要臆造接口。
2. **建接口文件** `src/api/<模块>/<业务>.js`：每个函数用 `request({ url, method, params/data })`；GET 加末位 `config = {}` 参数便于 `{ silentError: true }` 静默降级；路径写相对路径（不带 `/api`）。
3. **建视图** `src/views/<模块>/<页面>/index.vue`：文件名必须与后端菜单 `component` 对应（如 `component='alarm/list' → src/views/alarm/list.vue`；`component='alarm/index' → src/views/alarm/index.vue` 或 `alarm/index/index.vue`）。`dynamic.js` 通过 `import.meta.glob('../views/**/*.vue')` 自动发现，**无需手动注册路由**。
4. **菜单与权限**：菜单由后端 `/auth/routers` 下发，按钮用 `v-has-permi="'模块:资源:操作'"`（与菜单表 `perms` 一致）。新权限点在后端菜单管理里配置，前端不写死。
5. **复用基础设施**：分页用 `Pagination` + `pageNum/pageSize`；查询用 `SearchForm`；工具栏用 `TableToolbar`；下拉用 `DictSelect`，标签用 `DictTag`；时间查询参数用 ISO 格式（`YYYY-MM-DDTHH:mm:ss`）；破坏性操作用 `ConfirmButton`。
6. **字典约定**：普通业务字典存 `code`，`GENDER` 这类值字典存 `value`；新增字典类型后无需改前端代码，`DictSelect` / `DictTag` 按 `type` 自动拉取并缓存（写后清缓存）。
7. **验证**：`npm run build` 无告警；用真实后端登录后从侧边栏进入该页，确认列表、查询、分页、弹层与权限按钮；无权限账号登录后对应按钮不可见。

---

## 10. 已知问题与未验证项

**后端已知问题（前端只读适配，未修改后端）**

- `POST /auth/refresh` 恒返回 401（原因见第 5 节第 8 条）。前端已按规范实现单飞刷新与重放，待后端修复 `TokenService.consumeRefreshToken` 后重测。
- 分页用户列表 `roleIds` 为 `null`，需调用详情接口获取。
- `GET /system/roles/all` 对无 `system:role:query` 的账号返回 403，前端在用户页静默降级并保留原角色。
- 根部门（`id=1`）无法编辑/删除；内置角色不可改/删；admin 账号受保护；系统管理模块无批量删除/导出接口。

**未验证 / 限制**

- 未执行 Docker 镜像构建与 Nginx 实际运行验证，`Dockerfile` / `nginx.conf` 仅做了静态检查。
- 浏览器冒烟覆盖了登录与 7 个系统页的列表渲染、筛选、弹层打开与占位页回退（0 运行时错误），但**未在浏览器里实际提交写操作**（新增/编辑/删除/重置密码/状态切换/保存权限/保存数据范围），这部分仅通过接口契约与代码审查保证，后续建议用测试账号逐项点验。
- 未用非 admin 账号（如 `cd_director`、`officer01`）完整走查各页面按钮级权限与数据范围表现。
- 首页为静态占位，ECharts 尚未接入真实统计接口；后续做驾驶舱时可直接使用已安装的 `echarts`。

---

## 11. 给后续子代理的注意事项

- **后端文件只读**：`smart-police-java` 后端与数据库数据不要修改；遇到疑似后端问题（如刷新令牌 401）如实记录并规避，不要在前端伪造数据或绕过权限。
- **不要改动已确认的机制**：兜底路由在 `permission store` 中注册/移除；动态路由拍平挂单一 Layout；401 单飞刷新；登录接口 `silentError`。改动前先读 `router/`、`stores/permission.js`、`utils/request.js` 的注释。
- **请求参数**：时间范围查询必须用 ISO `yyyy-MM-ddTHH:mm:ss`；分页参数用 `pageNum/pageSize`；状态用字符串 `'0'/'1'`；菜单清空字段用空串。
- **角色更新**：任何 PUT 都必须补齐 `menuIds` 与 `deptIds`（后端删后重建），不要只传改动字段；菜单权限树回显只勾叶子并保存半选父节点。
- **占位页排查**：新页面仍显示「功能建设中」时，先看占位页显示的 `component` 与 `src/views/**` 实际路径是否一致（是否缺 `/index`、大小写是否一致）。
- **构建与依赖**：统一用 `https://registry.npmmirror.com`；新增依赖后更新 `package-lock.json`；提交由主会话统一处理。
