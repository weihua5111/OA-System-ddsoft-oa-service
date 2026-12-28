# 9 个管理模块 AI 原生 — 运行层验收记录（2026-12-28 08:44–08:58 第一批；09:25–09:45 第二批补测）

- 后端：`http://127.0.0.1:8083`，独立 java 进程 pid 16276。`logs/sys-info.log`：`2026-12-28 08:43:07 [main] Started DromaraApplication in 391.483 seconds`。启动命令参数见 `evidence/VERIFY-AUDIT/backend_argfile.txt`（IDEA 原进程已停止，8083 现由该进程提供）。
- 前端：`http://localhost:9527` 内置浏览器会话 tab，管理员已登录（未读取/输出任何凭据、token、cookie、localStorage）。
- 全部通过界面操作：打开模块 AI 助手抽屉 → 点选意图 → 填参（如有）→ 执行，读取 `.mae-body` 渲染结果；未修改任何业务数据。

## 1. 逐模块只读动作实测（9 模块 19/19 只读意图全部成功）

第一批（08:44–08:58）：

| 模块 | 路由 | 动作 | 结果 | 调用单 | 返回条数 | 渲染业务列（首列示例） |
|---|---|---|---|---|---|---|
| 应用管理 | `/app-admin` | `app.list` | 成功 | 4091 | 28 | appName, appGroup, appShowStatus, sortNo, linkType, updateTime |
| 用户管理 | `/system/system/temp/migrate/user` | `org.user.query` | 成功 | 4138 | 20 | userId, userName, nickName, deptName, phone（脱敏 158****8888）, status, createTime |
| 用户管理 | `/system/system/temp/migrate/user` | `org.user.detail`（userId=1） | 成功 | 4147 | 1 | 扁平单对象投影 1 行：userId=1, userName=admin, nickName=管理员, deptName=研发部门, phone=158****8888, status=0 |
| 部门管理 | `/system/system/temp/migrate/dept` | `org.dept.query` | 成功 | 4139 | 12 | deptName, deptCode, parentId, leader, orderNum, status |
| 租户管理 | `/system/system/temp/migrate/tenant` | `platform.tenant.query` | 成功 | 4140 | 1 | tenantId=000000, companyName, contactUserName, contactPhone（脱敏）, packageId, accountCount=-1, status, expireTime |
| 岗位管理 | `/system/system/temp/migrate/post` | `org.position.query` | 成功 | 4141 | 4 | postId, postName, postCode, postCategory, deptId, status, postSort |
| 菜单管理 | `/menu-admin/home` | `menu.type.list` | 成功 | 4142 | 6 | name, type, status, isDefault, orderNum, layout, remark |
| 菜单管理 | `/menu-admin/home` | `menu.node.list` | 成功 | 4143 | 1771 | name, type, parentId, sort, path, component, perms, status |
| 角色管理 | `/role/role` | `org.role.query` | 成功 | 4144 | 4 | roleId, roleName, roleKey, roleSort, dataScope, status, remark |
| 轮播图管理 | `/portal/portal/carousel` | `carousel.list` | 成功 | 4145 | 1 | name, styleId, status, sortOrder, imageCount |
| 基础设置 | `/svc/basic`（builtin 别名路由） | `settings.config.list` | 成功 | 4146 | 11 | configType, configContent, createTime, updateTime |

第二批（09:25–09:45，补测其余 8 个只读意图 + `/wecom/apps-standalone` 别名页面）：

| 模块 | 路由 | 动作 | 结果 | 调用单 | 返回条数 | 渲染业务列 / 说明 |
|---|---|---|---|---|---|---|
| 应用管理 | `/wecom/apps-standalone`（企业微信「应用」独立页，真实路由，同源 /app-admin 数据） | `app.list` | 成功 | 4495 | 28 | 页内 FAB 为「应用管理 AI 助手」，appName…updateTime 业务列正常（路由归属修正后实测） |
| 应用管理 | `/wecom/apps-standalone` | `app.classify.list` | 成功 | 4496 | 9 | groupName, classifyCode, parentId, sort, isShow, showInApps, status |
| 应用管理 | `/app-admin` | `app.detail`（id=2122339073825673217） | 成功 | 4498 | 1 | 考试系统, appGroup=2118008727889928193, appShowStatus=1, linkType=url, linkUrl=/exam/dashboard?_full=1, openMode=newWindow, updateTime=2026-11-19 09:30:21 |
| 应用管理 | `/app-admin` | `app.detail`（id=2088988351691550721，DB 中 del_flag=1 已删除） | 成功（无数据） | 4497 | 1 空行 | 后端按删除态过滤返回空 item（note 应用不存在）；无障碍功能影响，但前端展示为 1 行空白而非「应用不存在」提示（记录为观察项） |
| 用户管理 | `/system/system/temp/migrate/user` | `org.user.role.query`（userId=1） | 成功 | 4579 | 1 | roleId=1, roleName=超级管理员, roleKey=superadmin, status=0 |
| 部门管理 | `/system/system/temp/migrate/dept` | `org.tree.query` | 成功 | 4538 | 1 | deptName=广东XX科技集团有限公司, parentId=0, orderNum=0, status=0（默认 limit 10） |
| 租户管理 | `/system/system/temp/migrate/tenant` | `platform.quota.get` | 成功 | 4537 | 1 | tenantId=000000, maxUsers=-1, maxStorageMb=-1, monthlyAiTokens=-1, rateLimitPerMinute=600, persisted=true |
| 岗位管理 | `/system/system/temp/migrate/post` | `org.post.list` | 成功 | 4540 | 4 | postId 1..4（董事长/项目经理/人力资源/普通员工）, postCode, postCategory, deptId=100, status=0 |
| 轮播图管理 | `/portal/portal/carousel` | `carousel.detail`（id=1，DB del_flag=1） | 成功（无数据） | 4580 | 0 | 正确返回「轮播图不存在」 |
| 轮播图管理 | `/portal/portal/carousel` | `carousel.detail`（id=4，有效记录） | 成功 | 4581 | 1 | 轮播图 1423423, styleId=1, gridColumns=2, autoPlay=true, displayTime=3000, transitionSpeed=0.80, status=1；imageCount 为空（VO 字段在 detail 下为 null，记录为观察项） |
| 基础设置 | `/svc/basic` | `settings.config.get`（configType=account） | 成功 | 4582 | 1 | configType=account, configContent={"twoFactor":true,"loginNotify":true,"newDeviceGuard":true} |

补充路由归属实测：
- `/wecom/apps-standalone` 与 `/wecom/apps`（`src/router/routes/index.ts` 真实路由，`WecomApps` 以 `use-app-admin-source` 复用 `/app-admin` 数据）：R2 最终归 `app-admin` 模块（前缀更长，优先于 IM 的 `/wecom`）。实测两页 `.mae-root` 抽屉均展示应用管理 10 个意图；`/wecom/apps-standalone` 执行 `app.list` 成功（调用单 4495）。`/wecom`、`/wecom/chat` 等仍归 IM 模块（单测断言保留）。

## 2. 写意图与人工确认闭环实测（应用管理）

- **L4 `app.delete`（删除应用）**：点击意图后仅显示 handoff 面板（"L4 高风险删除动作，后端契约 agent_allowed=false 且要求双人复核，请前往经典页面核对影响范围后人工办理" + 「去经典页面办理」按钮），无入参表单、无执行按钮、未发起网关调用。
- **L2 `app.status`（上下架应用）**：入参 `id=999999999`（不存在的应用 ID，确保即便误批也不会改动真实数据）、`appShowStatus=1`。
  1. 点击「执行：上下架应用」→ 前端前置确认条「高风险操作需要人工确认 / 取消 / 确认执行」；
  2. 点击「确认执行」→ `POST /dev-api/action/invoke` 返回 200；
  3. 抽屉显示网关待确认：「动作 app.status 需要人工确认（确认单 489，风险 L2）」，确认卡展示业务定义与参数 `{ "id": "999999999", "appShowStatus": "1" }`；
  4. 点击「拒绝」→ 提示「已拒绝动作 app.status，未产生业务写入」。
- 全程未批准任何写操作，**业务数据零写入**。

## 3. 其他运行层核验

- **租户模块意图完整性**：`/system/system/temp/migrate/tenant` 抽屉展示 10 个意图，含新增 4 个 L2 写意图：切换租户上下文（`platform.tenant.switch`）、启停租户套餐（`platform.package.status`）、同步租户套餐（`platform.package.sync`）、调整租户配额（`platform.quota.update`）。
- **别名路由入口**：从 `/svc/basic`（builtin constant 路由，`layout.base$view.basic-settings`）进入时，"基础设置 AI 助手" FAB 正常渲染并可执行只读意图（证明 `/svc/*` 别名前缀已恢复）。
- **真实错误文案**：后端启动收尾/冷启动期间首次调用 `app.list` 超过前端 10s 超时，抽屉显示「动作 app.list 执行失败：timeout of 10000ms exceeded」并提供「重试 / 打开经典页面」；点重试后成功（调用单 4091）。已不再是吞后端 msg 的旧文案（`the backend request error`）。
- **DB 只读核对（psql，只读查询）**：
  - `ai_outbox_event`、`sys_event_outbox`、`im_message_outbox` 表均存在（Outbox fail-closed 不会因缺表触发）；
  - 租户 `000000` 的 `sys_user` 实际 107 行，而 `platform.tenant.query` 返回 `accountCount=-1`（未实时统计，占位值，记录为观察项）；
  - `platform.quota.get` 返回 `persisted=true` 且 `maxUsers/maxStorageMb/monthlyAiTokens=-1`、`rateLimitPerMinute=600`；
  - `fe_app` id=2088988351691550721 与 `sys_carousel` id=1 均为 `del_flag=1`（已删除），解释了两次「空结果/不存在」；`fe_app` 有效记录 id=2122339073825673217、`sys_carousel` 有效记录 id=4。

## 4. 运行层未覆盖项（如实声明）

1. 其余写意图（L2 共 38 个、L4 共 10 个，已测 `app.status` 1 个 L2 与 `app.delete` 1 个 L4 handoff）未逐一通过浏览器发起，仅由配置单测与契约交叉校验覆盖；L4 双人复核"第二审批人"跨账号流程未做 UI 端到端实测（服务端状态机由 `ActionGatewayActionServiceTest` 27 用例覆盖）。
2. 后端新接入的 12 个组织/平台只读 Action 中，`org.user.query/org.user.detail/org.user.role.query/org.dept.query/org.tree.query/org.position.query/org.post.list/org.role.query/platform.tenant.query/platform.quota.get` 10 个已运行层实测成功；`org.user.search` 与 `org.dept.list` 未作为 9 模块前端意图暴露（无前端入口），未在运行层调用。
3. 非超管账号的 AI 网关权限路径未实测；已知 `sys_menu` 缺 `sys:app*`/`sys:appClassify*`/`system:user-config:*` 权限行、`spec/permissions/registry.json` 缺 `system:user-config:query`/`system:user-config:save`（详见 FINAL-ACCEPTANCE §6）。
4. 在线 LLM 逐条评测、并发压测、EXPLAIN 未执行（仍为离线/静态证据）。
5. `menu.node.list` 实测返回 1771 行（无 limit 参数），响应体较大；属契约既有行为，记录为观察项，未在本轮收窄。
6. 观察项：`app.detail` 查已删除记录时抽屉显示 1 行空白（后端 `note: 应用不存在` 未在前端展示）；`carousel.detail` 的 `imageCount` 在该记录下为空；`platform.tenant.query` 的 `accountCount=-1` 与库中 107 行不一致。
