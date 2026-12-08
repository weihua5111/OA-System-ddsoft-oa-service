# OnlyOffice 集成审计报告（接管优先级 / 可用状态 / 正确性 / 性能）

> 审计时间：2026-10-25
> 范围：`oa-service`（filemanager 域）+ `oa-web`（file-viewer 域）
> 结论一句话：**文件中心 / 文件库 / 文库 的 Office 文件已做到「OnlyOffice 可用时第一走 OnlyOffice，不可用时自动回落原方案」**；
> 流程域附件因不在文件中心表内，仍走原方案（需后端扩展，见第 6 节）。

---

## 1. 结论速览

| 审计项 | 结论 | 证据 |
| --- | --- | --- |
| 级联链里 OnlyOffice 是否排第一 | ✅ 是 | `CascadeFilePreviewModal.vue` 模板顺序：OnlyOffice → open-file-viewer → Flyfish → kk → 下载；后三者都有 `if (showOnlyOffice.value) return false;` 的让位判断 |
| OnlyOffice 不可用时是否回落 | ✅ 是 | `canOnlyOffice` 首行即 `isOnlyOfficeLikelyAvailable()`，false 时 `showOnlyOffice=false`，后续通道按序接管 |
| 扩展名覆盖是否完整 | ⚠️ **原先不全，已补全** | 原 `editedDocs` 只有 9 种，漏掉 docm/odt/ods/odp/模板类等；本轮已按 DS 官方清单补全 |
| 扩展名匹配是否正确 | ⚠️ **原先有 bug，已修** | `isEditable`/`isViewable` 原用 `String.contains()` 子串匹配，已改为精确匹配 |
| pdf 会不会被误当 text | ⚠️ **原先会，已修** | `getDocumentType` 缺 pdf 分支，pdf 会以 `documentType=text` 送进 DS；已补 |
| 后端启动时是否给出可用状态 | ⚠️ **原先没有，已加** | 新增 `OnlyOfficeEngineMonitor`，启动即探活并打印明确结论 |
| DS 恢复后前端能否立即用 | ⚠️ **原先不能，已改** | 前端坏状态缓存原为 10 分钟；现改 15 秒 + 打开文件时强制穿透 + SSE 推送 |
| 有没有绕过统一入口的 Office 预览 | ⚠️ **有 2 处死链，已修** | 两处 `window.open('/file/pdfDetail?...')`，该路由与组件**都不存在**（点了 404） |
| 回源 / 回调 / 签名是否正确 | ✅ 正确 | 签名通道 + fileId + 路径穿越防护 + SSRF 主机白名单 |
| 性能是否到位 | ✅ 已到位，本轮再补两处 | 见第 5 节 |

---

## 2. 接管优先级盘点

### 2.1 统一入口（走 OnlyOffice 的路径）

所有文件预览最终都汇到：

```
业务代码 → openFilePreview({...}) → FilePreviewHost → CascadeFilePreviewModal
                                                └─ 级联链：图片原生 → OnlyOffice → open-file-viewer → Flyfish → kk → 下载
```

`CascadeFilePreviewModal.vue` 的 `canOnlyOffice` 判据（全部满足才走 OnlyOffice）：

1. 不是图片、不是「文件过大只能下载」
2. 有 `fileId`（**关键** —— 见 2.3）
3. `isOnlyOfficeLikelyAvailable()` 为真（后台说 DS 可用）
4. 扩展名在后台下发的 `editableTypes` / `viewableTypes` 里

### 2.2 各业务模块实测结论

| 业务模块 | 是否走 OnlyOffice | 说明 |
| --- | --- | --- |
| 文件中心 `filemanager/index.vue` | ✅ | 传了 `file.id` |
| 文库 `filemanager/library.vue` | ✅ | 传了 `file.id` |
| 文件库文档页 `file-library/document/DocumentPage.vue` | ✅ | 传了 `currentTarget.id`，且「编辑」也走 OnlyOffice |
| 文件预览页 `file/file/preview/index.vue` | ✅ | 传了 `file.id` |
| 文件完整性检查（filemanager） | ✅ **本轮修复** | 原为死链 `/file/pdfDetail` |
| 文件完整性检查（file-library） | ✅ **本轮修复** | 原为死链 `/file/pdfDetail` |
| 流程表单附件 `workflow/task/FormDetail.vue` | ❌ | 无 `fileId`（流程附件表，非文件中心） |
| 流程意见附件 `workflow/task/OpinionEditor.vue` | ❌ | 同上 |
| 流程附件 `components/workflow/AttachmentManager.vue` | ❌ | 传了 `attachment.fileId ?? null`，流程附件通常为 null |
| 表单设计器附件 `FormCreate/*` | ❌ | 同上 |
| 文件库筛选生成的临时文件 | ❌ | 动态生成的文件，无文件中心 ID |

### 2.3 为什么流程附件走不了（架构约束，不是漏配）

OnlyOffice 这条链依赖 `fe_file_manager`（文件中心元数据表）的三件事：

| 依赖 | 代码位置 | 流程附件能否满足 |
| --- | --- | --- |
| 文件 ID → 物理路径 | `OfficeDocumentFileService.resolvePhysicalPath(fileId)` | ❌ 流程附件在 `fe_wf_*` 附件表，物理路径规则不同 |
| 文件权限判定 | `FeFileAuthShareService.canEdit(fileId, uid, false)` | ❌ 流程附件的权限是「流程实例参与人」口径（`ProcessInstanceAccessGuard` / `isInstanceParticipant`），与文件中心的「创建者 / 分享授权」口径是两套 |
| 保存回调落盘 | `OfficeEditorCallbackController` 按 `document.key` → fileId 反查物理路径 | ❌ 同上 |

强行复用会出问题：把流程附件当成文件中心的文件来判权限，等于**用文件中心的权限口径盖掉流程的参与人校验 → 越权**。
所以这里必须新增后端能力，不能在前端补一个 `fileId` 就了事。方案见第 6 节。

### 2.4 死链修复（本轮）

两处「查看 Excel 文件」原来指向 `/file/pdfDetail?fileId=..&type=excel`，
而**路由表里只有 `/file/file/preview`，`pdfDetail.vue` 这个文件也不存在** —— 点了只会得到 404 页面。

已改为走统一入口 `openFilePreview({ fileId, fileName, fileHref, fileSize })`：
OnlyOffice 可用时由 DS 打开（可协同、可编辑），不可用时自动回落到原有通道。

---

## 3. 可用状态：启动即知 + 恢复即用

用户诉求：「启动后台时明确给出可用状态」「DS 后面启动或修好了前端也要能立即使用」。

### 3.1 后端：启动时给出明确结论

新增 `flowengine-server/.../web/runner/OnlyOfficeEngineMonitor.java`（`ApplicationRunner`）：

```
【OnlyOffice】引擎已就绪，文档预览/编辑将走 OnlyOffice。地址=http://host.docker.internal:8078
```
或
```
【OnlyOffice】引擎当前不可用，文档预览/编辑将回落到原有方案。地址=... 原因=Connect timed out
【OnlyOffice】请确认 Document Server 容器是否在运行：docker ps --filter name=onlyoffice
```

不可用时**直接给出排查命令**，而不是让用户猜。

### 3.2 后端：后台主动探活，状态一变就通知

同一个 Monitor 用 `@Scheduled`（默认 10 秒，`flowengine.onlyoffice.monitor-interval-seconds` 可调）持续探活。
**只在状态发生变化时**记日志并通过 SSE 广播 —— 状态不变时安静，避免每 10 秒刷一条日志。

### 3.3 前端：三条通道感知恢复

| 通道 | 机制 | 生效延迟 |
| --- | --- | --- |
| **SSE 推送** | 后端 `SseMessageUtils.publishAll` 群发 `{"type":"onlyoffice-status",...}`；前端 `utils/sse.ts` 新增 `sseBus` 事件总线出口，收到后立即更新本地状态 | 秒级 |
| **打开文件时强制刷新** | 前端本地已知「不可用」时，请求 `/fe/file/office/engine-status?refresh=true`，后端跳过缓存真打一次 DS 健康检查 | 即时（用户点文件那一刻） |
| **短缓存兜底** | 前端坏状态缓存由 **10 分钟缩短到 15 秒** | ≤15 秒 |

> **为什么前端坏状态缓存原来要 10 分钟**：那是为了「DS 挂了以后每次点文件都别再探一次活」。
> 但代价是「DS 修好之后用户最长要等 10 分钟才能用上」，期间他看到的还是旧方案。
> 15 秒 + 强制刷新 + SSE 三管齐下，这个代价就没有必要了。

### 3.4 前端：界面上说清楚当前走哪条通道

预览弹窗底部新增状态标记：

- `OnlyOffice`（绿色）—— 正在用 DS 打开
- `兼容预览`（黄色，悬停显示原因）—— DS 不可用，已回落

> **为什么要显式告诉用户**：OnlyOffice 不可用时会静默回落，界面看起来几乎一样，
> 但功能差别很大（没有协同编辑、没有强制审阅）。不标出来，
> 用户会以为「这系统就这样」，而实际上是 DS 没起来 —— 该找运维的事却没人知道。

### 3.5 一个刻意的设计：前端不直连 DS

前端的「连接一下 OnlyOffice」实现为**问后台**，而不是浏览器直连 DS：

- 浏览器直连 DS 会暴露内网地址、引入跨域与鉴权问题
- 后端探活有 2 秒超时保护，不会让前端干等
- 后端探活结果被所有用户共享（一次往返，服务全部前端）

只有 SDK 脚本本身是浏览器直连 DS（走同源 `/onlyofficeds/` 代理），这是必须的。

---

## 4. 集成正确性核查

### 4.1 扩展名清单（已补全）

**原状**：`editedDocs = "docx|xlsx|pptx|doc|xls|ppt|rtf|txt|csv"` —— 只有 9 种。
大量 DS 明明支持的格式被漏在外面（宏文档、模板、OpenDocument 家族等），
表现是「同样是 Office 文件，有的能协同编辑，有的只能看」。

**现状**（按 DS 官方可编辑格式给全，pdf 等只读格式仍在 `viewedDocs`）：

```
docx|doc|docm|docxf|dot|dotm|dotx|rtf|txt|csv
xlsx|xls|xlsm|xlsb|xlt|xltm|xltx
pptx|ppt|pptm|pps|ppsx
odt|ott|fodt|ods|ots|fods|odp|otp|fodp
epub|html|htm|mht|fb2|xml|oform
vsd|vsdx|wv|wps|wpt
sxw|stw|str|sxc|sxi
```

仍然是配置项（`flowengine.onlyoffice.edited-docs`），要增减改配置即可，不用改码。

### 4.2 扩展名匹配 bug（已修）

```java
// 修复前：子串匹配！
return editedDocs.contains(ext.toLowerCase());
```

`contains` 是子串匹配：`"p"` 会被判成可编辑（清单里有 "ppt"）、`"oc"` 之类同理。
扩展名来自文件名或数据库，脏数据一进来就可能把本该只读的文件判成可编辑 —— 判成可编辑意味着 DS 会以编辑模式打开它。

已改为按 `|` 拆分后精确匹配（同时兼容清单里带空格、带前导点的写法）。

### 4.3 documentType 判定（已修 pdf）

`getDocumentType` 原先缺 pdf 分支，pdf 会落到兜底的 `"text"`，配上 `fileType=pdf` 送进 DS，
DS 会按「一个叫 pdf 的文本文件」去解析 → 打开失败或显示异常。

现已补 `pdf` 分支，并同步补齐了宏文档、模板、OpenDocument、StarOffice 系的新增扩展名。

### 4.4 回源与回调（核查通过）

| 环节 | 实现 | 核查结论 |
| --- | --- | --- |
| DS 回源下载 | `GET /fe/file/office-download/document?fileId=&sign=&expires=` | ✅ 签名通道；物理路径由服务端按 fileId 解析，两端不会解析出不同结果 |
| 路径穿越 | `SecurityPathUtils.resolveWithinRoot` 归一化根内校验 | ✅ 旧实现用 `replace("..","")` 可被 `....//` 绕过，已加固 |
| 保存回调 | `POST /fe/file/office/callback` | ✅ JWT 校验开关可控（`require-callback-token`） |
| 回调 URL 校验 | `assertCallbackDownloadAllowed(downloadUrl)` | ✅ 校验 host，防 SSRF（回调 url 来自请求体，是不可信输入） |
| 落盘 | `downloadAndSaveFile` | ✅ 按 document.key 反查物理路径 |

**一个待实测项**：DS 10.0 新增的 `checksumVerification`（默认开）会在回源时校验完整性头
（`Content-Digest` / `x-amz-checksum-*`）。我们的下载端点**不返回**这些头。
按 DS 的实现惯例「头不存在即跳过」，应该不受影响，但**需要在联调时确认**：
若 DS 报下载/校验错误，在下载端点补上对应头即可。

### 4.5 文档 key 与协同（正确）

`document.key = fileId_版本号_模式`，稳定值。协同生效的前提是两人连到同一个会话 ——
key 每次都换就变成两份独立副本互相覆盖。

---

## 5. 性能核查

### 5.1 已有的优化（全部在位）

| 位置 | 措施 | 效果 |
| --- | --- | --- |
| DS 侧 | `tenants.cache.stdTTL` + `runtimeConfig.cache.stdTTL` = 86400 | 转换结果缓存 1 天，当天再打开直接命中 —— **「打开慢」最主要的原因** |
| DS 侧 | `FileConverter.converter.maxprocesscount` = 3 | 全服同时转 3 个文档，不再排队 |
| DS 侧 | `services.CoAuthoring.server.mode` = production | 去掉调试级日志 |
| DS 侧 | `convertServiceEnable` / `docbuilderEnable` = false | 10.0 新增；默认 true 等于把公共转换接口暴露在外部 |
| 反代 | nginx 对 `/web-apps` `/sdkjs` 等静态资源给 7 天缓存头，动态路径 `no-store` | 避免每次打开重下几 MB 编辑器包 |
| 前端 | `prefetchOnlyOfficeSdk()` + 预拉 `OnlyOfficePreview.vue` chunk | 点开文件时编辑器程序已就位 |
| 前端 | 分阶段提示「正在加载编辑器…」→「正在打开文档…」 | 用户知道在等哪一步 |
| 后端 | 探活结果缓存 30 秒 | 不为每次打开文件都打一次网络 |
| 后端 | 关掉 chat / comments / recent / feedback（可配置） | 少加载一批插件资源 |

### 5.2 本轮新增的性能相关改动

1. **前端坏状态缓存 10 分钟 → 15 秒**
   代价是 DS 不可用时探活更频繁（15 秒一次而非 10 分钟一次），
   换来的是「DS 修好后 15 秒内全站生效」，并且打开文件时还会强制穿透一次。

2. **`/engine-status?refresh=true` 强制刷新**
   用户正要打开文件时的那一刻最该确认真实状态，此时穿透缓存是对的 ——
   多花 2 秒（探活超时上限），换来「点了就能用」。

3. **后端后台探活复用同一个 `HttpClient`**
   自带连接与读取超时（默认 2 秒），DS 被防火墙丢包时不会挂到操作系统的 TCP 超时（分钟级）。

### 5.3 一个仍然存在的等待点（已知，可接受）

弹窗打开时会 `await` 一次引擎状态同步。缓存命中时是 0 延迟；
首次（后端刚启动、缓存为空）时是一次真实探活 —— DS 健康是毫秒级，不可达是 2 秒超时。
**2 秒是「DS 挂了还要让用户等」的上限**，已由 `health-check-timeout-ms` 控制。

---

## 6. 遗留项：流程附件接入 OnlyOffice

### 6.1 目标

流程详情里的表单附件、意见附件、流程附件，也能像文件中心一样用 OnlyOffice 打开
（能协同编辑、能强制审阅）。

### 6.2 障碍

需要同时打通三件事，其中**权限是硬骨头**：

| 事项 | 现状 | 需要做的 |
| --- | --- | --- |
| 物理路径解析 | `OfficeDocumentFileService` 只认 `fe_file_manager` | 增加「按流程附件 ID 解析物理路径」的能力 |
| 权限判定 | `FeFileAuthShareService` 是文件中心口径 | 增加「按流程实例参与人判定」的口径（可复用 `ProcessInstanceAccessGuard`） |
| 保存回调落盘 | 回调按 document.key → fileId 反查路径 | key 里要能同时表达「这是流程附件」 |

### 6.3 建议的落地形态（避免越权）

**不要**把流程附件硬塞进 `fe_file_manager`，也不要在前端传一个假的 fileId。

建议：新增一组**流程域专属**的 OnlyOffice 端点，与文件中心的端点平行：

```
GET  /fe/file/office/wf-open?attachmentId=..&instId=..&mode=..
GET  /fe/file/office/wf-download?attachmentId=..&sign=..&expires=..
POST /fe/file/office/wf-callback
```

- 权限判定复用流程域既有的 `ProcessInstanceAccessGuard`（发起人 ∪ 办理人 ∪ 抄送人 ∪ 订阅者）
- 签名 subject 带上 `wf:<attachmentId>`，与文件中心的 `fileId:<id>` 区分，防止两个域的签名互相通用
- `document.key` 用 `wf_<attachmentId>_<版本>_<模式>`，与文件中心不冲突

### 6.4 工作量与风险

- 工作量：中等偏大（后端 3 个端点 + 权限口径 + 路径解析 + 前端 5 处调用点改造）
- 风险：**权限做错就是越权**。这是本轮明确没有动手的部分，
  建议单独排期，并配「非参与人访问流程附件」的越权用例。

---

## 7. 本轮改动清单

### 后端（`oa-service`）

| 文件 | 改动 |
| --- | --- |
| `flowengine-server/.../web/runner/OnlyOfficeEngineMonitor.java` | **新增**：启动探活 + 明确日志 + 定时探活 + SSE 广播 |
| `.../service/office/OnlyOfficeEngineService.java` | 新增 `probeNow()` / `getLastProbeResult()` / `getLastProbeAt()`；`getEngineStatus(boolean forceRefresh)` |
| `.../config/OnlyOfficeProperties.java` | 新增 `monitorIntervalSeconds`；补全 `editedDocs`；`isEditable`/`isViewable` 改精确匹配 |
| `.../service/office/OnlyOfficeConfigBuilder.java` | `getDocumentType` 补 pdf 与新增格式分支 |
| `.../web/office/OfficeEditorController.java` | `/engine-status` 增加 `refresh` 参数 |
| `flowengine-server/src/main/resources/application.yml` | 新增 `monitor-interval-seconds` |

### 前端（`oa-web`）

| 文件 | 改动 |
| --- | --- |
| `src/utils/sse.ts` | 新增 `sseBus` 事件总线；业务消息（`type !== '1'`）走总线不弹通知 |
| `src/components/file-viewer/onlyoffice-availability.ts` | 坏状态缓存 10 分钟 → 15 秒；本地已知不可用时打开文件强制穿透；订阅 SSE 状态推送 |
| `src/service/api/office/preview.ts` | `fetchOfficeEngineStatus(refresh)` |
| `src/components/file-viewer/CascadeFilePreviewModal.vue` | 底部新增「OnlyOffice / 兼容预览」状态标记 |
| `src/views/.../filemanager/components/FileIntegrityCheck.vue` | Excel 预览死链 → 统一入口 |
| `src/views/.../file-library/integrity-check/index.vue` | Excel 预览死链 → 统一入口 |

### 验证

| 项 | 结果 |
| --- | --- |
| 后端编译（35+ 模块） | BUILD SUCCESS |
| 前端 eslint（本轮改动文件） | 无新增违规 |
| 前端类型门禁 | 无新增类型错误 |
