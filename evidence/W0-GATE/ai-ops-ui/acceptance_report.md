# W0-GATE AI 运营三页 前端类型检查与浏览器验收报告

- 验收日期：2026-12-25（UTC+8），类型检查 17:20~17:50，浏览器验收 17:23~17:52；**2026-12-26 01:03~01:05 完成无补丁干净复验**（见 3.5 节，最终版）
- **最新状态（2026-12-26 01:05 更新）**：并行会话已补齐 audit 视图（缺失视图 50→0），9527 的 `extended-views.ts` / `routes/index.ts` 已恢复 HTTP 200；已执行**无补丁干净验收**，`acceptance_result.json` 与三张 `*.png` 现为 `patched=False` 的最终结果（三页全 pass）。下文 3.2/3.3 节为 12-25 17:xx 中间态记录，保留作过程证据。
- 验收范围：3 个 AI 运营/管理页面的 vue-tsc 类型检查 + 浏览器渲染验收
- 前端仓库：`D:\dev\ddsoft-oa-web`（Vue3 + Vite 7 + naive-ui，dev server `http://localhost:9527`，pid 29348，`node --max-old-space-size=12288 vite.js --mode dev`，未杀/未重启）
- 后端仓库：`D:\dev\ddsoft-oa-service`（仅用于存放本目录验收产物；8083 在线，未修改后端任何文件）
- 运行环境：Windows，PowerShell 5.1，Node v26.13.1；本机 32GB 物理内存（初始空闲约 14.6GB）

## 1. 页面清单与文件路径

| 页面 | 路由 | 文件 | 路由名 / router 映射 |
| --- | --- | --- | --- |
| 知识 RAG 运营 | `/ai/knowledge-ops` | `src/views/_business/ai/knowledge-ops/{index.vue,index.css,perms.ts}` | `ai_knowledge-ops`（routes/index.ts、elegant/{imports,routes,transform}.ts、typings/elegant-router.d.ts 均有映射） |
| UI Schema 管理 | `/ai/ui-schema-admin` | `src/views/_business/ai/ui-schema-admin/{index.vue,index.css,perms.ts}` | `ai_ui-schema-admin`（同上，映射完整） |
| 策略内核治理 | `/ai/policy-admin` | `src/views/_business/ai/policy-admin/{index.vue,index.css,perms.ts}` | `ai_policy-admin`（同上，映射完整） |

> 标题核对：路由 `meta.title` 分别为「知识 RAG 运营」「UI Schema 管理」「策略内核治理」；页面内 `<h2 class="ai-page-title">` 实际文案分别为「知识 RAG 运营」「UI Schema 管理与分享」「策略内核与权限治理」（UI Schema 与策略内核页 h2 比菜单标题更长，属页面自身设计，非缺陷）。

## 2. vue-tsc 类型检查

### 2.1 命令

```
node --max-old-space-size=24576 ./node_modules/vue-tsc/bin/vue-tsc.js -p D:\dev\ddsoft-oa-web\tsconfig.json --noEmit --skipLibCheck
```

### 2.2 第 1 次运行（17:20:26 启动，无任何补丁）

- 退出码：**2**；耗时约 2 分钟；**未 OOM**（进程在语法错误后提前结束，未进入语义检查）
- 输出仅 1 条：`src/router/routes/index.ts(4344,7): error TS1005: ',' expected.`
- 原因：**共享文件被并行会话（audit 路由新增）留下的语法错误**——第 4342 行 `}` 后缺逗号，紧接着第 4344 行注释后的新对象。该文件不属于本次 3 个页面，按约定未擅自修改。
- 日志：`D:\dev\ddsoft-oa-web\logs\vue-tsc-w0-gate.log`、`vue-tsc-w0-gate.exit`

### 2.3 辅助诊断运行（17:25~17:31，仅内存补丁，不改磁盘文件）

- 目的：语法错误会使 tsc 跳过全部语义检查。使用 `logs/vue-tsc-virtual-patch.cjs` 预加载，在当前 node 进程 `fs.readFileSync` 读取 `src/router/routes/index.ts` 时于内存中补一个逗号（磁盘文件未变）。
- 退出码：2；总错误 **5767**；**未 OOM**（进程峰值约 12.5GB 工作集 / 13.0GB 私有内存）
- 3 页相关错误（修复前，共 4 条）：
  - `src/views/_business/ai/knowledge-ops/index.vue(169,13)` TS7034：`Variable 'buttons' implicitly has type 'any[]' ...`
  - `src/views/_business/ai/knowledge-ops/index.vue(215,43)` TS7005：`Variable 'buttons' implicitly has an 'any[]' type.`
  - `src/views/_business/ai/policy-admin/index.vue(307,13)` TS7034：同上
  - `src/views/_business/ai/policy-admin/index.vue(374,43)` TS7005：同上
  - `ui-schema-admin`：0 条；`ai/perms.ts`、`ai/shared.ts`、`ui-schema/UiSchemaRenderer.vue`、`service/api/{ai-native,ui-schema}.ts`、`types/api/{ai-native,ui-schema}.ts`、`typings/elegant-router.d.ts`：均 0 条
- 日志：`logs/vue-tsc-w0-gate-virtualpatch.log`、`logs/vue-tsc-analysis-target.txt`

### 2.4 最小类型修复（只改 3 页目录内文件）

- `src/views/_business/ai/knowledge-ops/index.vue:169`：`const buttons = []` → `const buttons: ReturnType<typeof h>[] = []`
- `src/views/_business/ai/policy-admin/index.vue:307`：`const buttons = []` → `const buttons: ReturnType<typeof h>[] = []`
- 无其它改动（未改导入、未改共享文件、未改后端）。

### 2.5 第 2 次运行（17:44:09~17:50:45，无任何补丁的干净复验）

- 前置：主会话于 17:41:34 对 `src/router/routes/index.ts` 的缺逗号做了最小 1 字符修复（文件大小 284345→284346；语法诊断已为 0，dev server 对 `/src/router/routes/index.ts` 返回 200；worker 初稿误记为并行会话修复，已更正）。
- 退出码：**2**（仓库存在大量既有错误，退出码 2 不代表本次 3 页有问题）；**未 OOM**（峰值约 12.2GB 工作集 / 13.7GB 私有内存；运行期间系统空闲内存最低约 0.8GB）；耗时约 6.6 分钟
- 总错误数：**5841**（出现在 1060 个文件；`type-baseline.json` 基线 total 为 5995，基线更新于 2026-12-02，仓库既有基线量很大）
- 3 页相关错误（修复后）：**knowledge-ops 0 条、ui-schema-admin 0 条、policy-admin 0 条**；`ai/perms.ts` / `ai/shared.ts` / `ui-schema/UiSchemaRenderer.vue` / `service/api/{ai-native,ui-schema}.ts` / `types/api/{ai-native,ui-schema}.ts` / `typings/elegant-router.d.ts` 均 **0 条**；日志中无 TS1005/TS1003/TS1128 语法错误，无上述 3 页目录的任何错误行
- 日志：`D:\dev\ddsoft-oa-web\logs\vue-tsc-w0-gate.clean2.log`、`vue-tsc-w0-gate.clean2.exit`、`vue-tsc-analysis-target-clean2.txt`

### 2.6 路由相关错误归属（干净复验，共 19 条，均非本次 3 页引入）

| 文件 | 条数 | 归属 |
| --- | --- | --- |
| `src/router/elegant/routes.ts` | 16（TS2322） | 生成文件；`type-baseline.json` 基线记录为 17 条，略低于基线 |
| `src/router/guard/index.ts` | 1（TS2339） | 基线既有 1 条 |
| `src/router/index.ts` | 1（TS7053） | 基线既有 1 条 |
| `src/router/routes/index.ts:1379` | 1（TS2741 `Property 'title' is missing ... RouteMeta`） | 共享文件；由今日 12:43 的他人提交 `d41beed32f`（`/workai` 重定向路由 `meta:{hideInMenu:true}` 缺 `title`）引入，不在基线、非本次页面范围，未擅自修改 |

结论：3 个页面自身类型错误已清零；vue-tsc 全过程**未发生 OOM**。

## 3. 浏览器验收

### 3.1 环境与登录方式

- 浏览器：Google Chrome `C:/Program Files/Google/Chrome/Application/chrome.exe`（Playwright `chromium.launch({ headless: true, executablePath })`，脚本位于 `D:\dev\ddsoft-oa-web\logs\ai-ops-ui-smoke.mjs`）
- 视口：1440×900；仅访问 `http://localhost:9527`
- 登录方式：**项目自带开发环境自动登录**（9527 以 `--mode dev` 启动，加载 `.env.dev.local` 的 `VITE_AUTO_LOGIN=Y`；`src/utils/auth/devAutoLogin.ts` 走真实 `POST /dev-api/auth/login`，接口 200 后取得令牌；脚本与证据中均未写入任何凭据）
- 未触发 need_human：自动登录成功，接口 `POST /dev-api/auth/login`、`GET /dev-api/system/user/getInfo` 均 HTTP 200 / code 200

### 3.2 阻塞情况（共享文件中间态）

验收期间并行会话正在 Edit 其它页面（indicator/audit/dashboard/ai-center 等），造成 9527 dev server 两处共享模块瞬时不可编译：

1. `src/router/routes/index.ts` 缺逗号（TS1005，并行会话 17:36 的 audit 路由改动留下）→ 主会话于 17:41:34 最小修复（仅补 1 个逗号），最终已恢复 200；
2. `src/store/modules/route/extended-views.ts` 新登记了约 82 个 audit 视图动态导入，其中 **50 个 audit `.vue` 尚未创建**（截至 17:52 仍缺 50 个；另有 1 条被注释掉的 workflow 表单路径属盘点脚本误报）→ 该模块 Vite 转译持续返回 **HTTP 500**（`Failed to resolve import "@/views/audit/...vue"`）。

因此**未修补的干净验收当前会被阻塞**：3 页均停在启动页「DDSOFT智能办公系统 正在加载应用」（body 文本长度 19、无标题/卡片/表格、console 报 500）。该阻塞态证据已保留：

- `acceptance_result.unpatched-blocked.json`（17:24 首轮未修补运行：3 页全部 `fail`）
- `knowledge-ops.unpatched-blocked.png`、`ui-schema-admin.unpatched-blocked.png`、`policy-admin.unpatched-blocked.png`

### 3.3 最终验收方式（最小化浏览器层内存修补，不改仓库/后端）

为在并行会话未收尾时验证 3 页**自身**渲染，最后一次运行设置 `PATCH_SHARED_MODULES=1`，仅做两件事，且均在报告与结果 JSON 中如实标记：

- **模块修补**：脚本启动时先直连检测；`routes/index.ts` 已健康（`routesIndex: false`，未拦截，走 Vite 原生转译）；仅对仍返回 500 的 `extended-views` 用 Playwright `page.route` 在浏览器侧内存返回 esbuild 转译结果（`extendedViews: true`）。该模块动态导入的缺失 audit 视图在本 3 页不会触发。
- **覆盖层隐藏**：因并行会话仍在改文件，Vite HMR 会向已连接页面推错误覆盖层；修补模式下仅用样式隐藏 `vite-error-overlay` 覆盖层，不改页面 DOM 与接口行为（`overlaySuppressed: true`）。

结果文件：`acceptance_result.json`（= `acceptance_result.patched-diagnostic.json`）；规范截图 `{knowledge-ops,ui-schema-admin,policy-admin}.png` 与 `*.patched-diagnostic.png` 为同一最终渲染画面。

### 3.4 逐页验收结论

| 页面 | 结论 | 最终 URL / 标题 / 主标题 | 关键 DOM 断言 | 真实接口（经 9527 `/dev-api` 代理到 8083） | 控制台错误 / pageerror | 截图 |
| --- | --- | --- | --- | --- | --- | --- |
| `/ai/knowledge-ops` | **通过**（在 3.3 所述 extended-views 内存拦截前提下） | `/ai/knowledge-ops`；document.title=知识 RAG 运营；h2=知识 RAG 运营 | `.ai-page` 存在；NCard×1、NDataTable×1、表格行 42（表头+41 篇文档）、按钮 129（含「刷新」「新建文档」等）、选项卡 3 个：文档管理 / 检索与问答 / 缓存与注入检测；无告警条；无空白/404/登录重定向 | `GET /dev-api/knowledge/docs` → HTTP 200 code 200；`GET /dev-api/knowledge/cache/stats` → HTTP 200 code 200 | console error **0**；pageerror **0**；warning 4 条均为 `[theme-debug]` 主题调试日志；失败请求 0 | `knowledge-ops.png` |
| `/ai/ui-schema-admin` | **通过**（同上前提） | `/ai/ui-schema-admin`；document.title=UI Schema 管理；h2=UI Schema 管理与分享 | `.ai-page` 存在；NCard×1、NDataTable×1、表格行 10（表头+9 条视图）、按钮 54（含「刷新」「生成 / 校验」等）、选项卡 3 个：视图列表 / 生成与校验 / 分享 token 解析；无告警条；无空白/404/登录重定向 | `GET /dev-api/ui-schema/views` → HTTP 200 code 200（返回 9 条视图） | console error **0**；pageerror **0**；warning 1 条为 `[theme-debug]`；失败请求 2 条均为页面跳转时被浏览器主动中止的长连接/续期请求（`POST /dev-api/auth/refresh/establish`、`GET /dev-api/fe/im/transport/sse/connect`，`net::ERR_ABORTED`），非 4xx/5xx | `ui-schema-admin.png` |
| `/ai/policy-admin` | **通过**（同上前提） | `/ai/policy-admin`；document.title=策略内核治理；h2=策略内核与权限治理 | `.ai-page` 存在；NCard×1、NDataTable×1、表格行 1（仅表头，会话快照为空并显示「无数据」）、表单项 5（策略 code / 版本 / 优先级 / 效果 / DSL JSON）、按钮 29、选项卡 6 个：策略管理 / 冲突检测 / 决策日志 / 决策模拟 / 能力令牌验证 / RBAC 与脱敏；1 条蓝色提示条（页面自带说明：后端未提供策略列表查询端点，仅保留本次会话快照）；无空白/404/登录重定向 | `GET /dev-api/policy/kernel/conflicts` → HTTP 200 code 200；`GET /dev-api/policy/kernel/decisions` → HTTP 200 code 200 | console error **0**；pageerror **0**；warning 1 条为 `[theme-debug]`；失败请求 2 条同 UI Schema 页（导航中止的 refresh/establish 与 IM SSE 长连接） | `policy-admin.png` |

说明：3 页均未被重定向到 `/login` 或首页；`docTitle` 来自路由 meta，主标题 h2 均可见；页面为深色主题（后端同步主题 scheme=dark）。

### 3.5 无补丁干净复验（2026-12-26 01:03–01:05，最终版）

- 前置：并行会话在 12-26 00:59 前后补齐 audit 视图，`logs\_missing_views.py` 实测 extended-views 缺失视图 50→0（唯一剩余 `workflow/workflow/form/index.vue` 为注释掉的误报条目）；`extended-views.ts` 返回 **200**（290,063 bytes）、`routes/index.ts` 返回 **200**（935,875 bytes）。9527 未重启（仍为 pid 29348，15:32 启动）。
- 运行方式：**不设 `PATCH_SHARED_MODULES`**，`node D:\dev\ddsoft-oa-web\logs\ai-ops-ui-smoke.mjs` 直跑；无拦截、无覆盖层隐藏（`sharedModulePatchApplied=false`）。8083 已于 00:53:32 重启（pid 26612，classes 编译于 00:53:15–17，含 20:52–21:38 的 Java 改动）。
- 第 1 次（01:03）：3 页 verdict 均为 pass，但 knowledge-ops 首屏 `GET /dev-api/knowledge/docs` 10s 超时被中止（`net::ERR_ABORTED`，表格仅表头）——属重启后首次冷请求，不采纳。
- **第 2 次（01:05，最终结果）**：3 页全部 pass，业务接口全部 HTTP 200 / code 200：
  - `/ai/knowledge-ops`：h2「知识 RAG 运营」、3 选项卡、**表格 42 行（41 篇文档）**、按钮 129；`GET /dev-api/knowledge/docs` 200、`GET /dev-api/knowledge/cache/stats` 200；pageerror 0；`failedRequests=0`。
  - `/ai/ui-schema-admin`：h2「UI Schema 管理与分享」、3 选项卡、**表格 10 行（9 条视图）**、按钮 54；`GET /dev-api/ui-schema/views` 200；pageerror 0。
  - `/ai/policy-admin`：h2「策略内核与权限治理」、6 选项卡、5 表单项、1 条页面自带说明条；`GET /dev-api/policy/kernel/conflicts` 200、`GET /dev-api/policy/kernel/decisions` 200；pageerror 0。
  - 唯一 console error：三页各有 1 条 `GET /dev-api/fe/im/transport/sse/connect → 429 Too Many Requests`（IM SSE 通道短时间多次导航触发限流，**非 3 页业务接口**；本文件 3.4 节未含此条因当时为 patched 运行）。另 `GET /dev-api/actuator/health` 401 为前端健康探测（非本页业务接口）。
- 截图 `knowledge-ops.png` / `ui-schema-admin.png` / `policy-admin.png` 与结果 `acceptance_result.json` 已更新为本次无补丁最终产物（`patched=False`）；`*.patched-diagnostic.*`、`*.unpatched-blocked.*` 保留为历史过程证据。

## 4. 产物清单（相对本目录）

- `acceptance_report.md`（本文件，UTF-8）
- `acceptance_result.json`（最终机器可读结果，含每页 DOM 断言、接口调用、console/pageerror、修补标记）
- `acceptance_result.patched-diagnostic.json`（同上，最终运行原始文件）
- `acceptance_result.unpatched-blocked.json`（未修补阻塞态证据）
- `knowledge-ops.png` / `ui-schema-admin.png` / `policy-admin.png`（全页截图，1440×900 视口，最终渲染）
- `knowledge-ops.patched-diagnostic.png` / `ui-schema-admin.patched-diagnostic.png` / `policy-admin.patched-diagnostic.png`（同上的副本）
- `knowledge-ops.unpatched-blocked.png` / `ui-schema-admin.unpatched-blocked.png` / `policy-admin.unpatched-blocked.png`（未修补阻塞态：停在「正在加载应用」）

临时脚本与日志（均放在 `D:\dev\ddsoft-oa-web\logs\`，未提交、未污染 src）：`ai-ops-ui-smoke.mjs`、`vue-tsc-virtual-patch.cjs`、`prepare-patched-routes.cjs`、`analyze-vuetsc.cjs`、`check-missing-views.cjs`、`debug-routes-requests.mjs`、`patched-routes-index.ts`，以及 `vue-tsc-*.log`、`ai-ops-ui-smoke.*.log`、`vue-tsc-analysis-target*.txt`。

## 5. 未验证项与后续动作

1. ~~**完全无补丁的浏览器干净验收（待并行会话收尾后复跑）**~~ → **已完成（2026-12-26 01:05，见 3.5 节）**：并行会话补齐 audit 视图后，`extended-views.ts` 恢复 200，不设 `PATCH_SHARED_MODULES` 直跑通过（`patched=False`，三页全 pass）。
2. **页面交互操作未验证**：本次只做首屏渲染与首屏数据加载验收，未点击选项卡切换，未执行新建/编辑/审核/发布/回滚、检索/问答/注入检测、生成/校验/保存/固定/分享/撤销、策略创建/提交/审批/回滚/测试/决策模拟/令牌验证/RBAC 检查等写操作与二级视图（避免对共享环境产生副作用）。
3. **共享文件既有问题（非本次 3 页，未改）**：`src/router/routes/index.ts:1379` TS2741（今日 12:43 提交 `d41beed32f` 引入，`/workai` 重定向路由 meta 缺 `title`）；`src/router/elegant/routes.ts` 16 条生成文件 TS2322（基线 17 条）、`guard/index.ts` 1 条、`router/index.ts` 1 条（均属基线）。
4. **全量 vue-tsc 基线**：仓库当前共 5841 条既有/他人改动错误（基线 5995 条），本次仅清零了 3 页自身 4 条错误，未处理其它文件。
5. **部分请求中止说明**：UI Schema / 策略内核页的 2 条 `net::ERR_ABORTED`（`auth/refresh/establish` 与 IM SSE 长连接）发生在切换到下一页导航时被浏览器中止；页面加载完成后接口均 200，不影响页面通过结论。
