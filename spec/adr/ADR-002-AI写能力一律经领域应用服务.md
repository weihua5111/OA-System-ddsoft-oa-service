# ADR-002 AI 写能力一律经领域应用服务（直写清零）

- 状态：已决策，整改进行中
- 决策日期：2026-12-24
- 关联：v5.2 任务卡 W0-04；门禁 `scripts/ai-native/wave0_gate.py` 的 G3

## 背景

`wave0_gate.py` 的 G3 按「能力注册点 → 下一个 `@Bean` 或类结束」切段，扫描段内字符串字面量里的
`INSERT INTO` / `UPDATE … SET` / `DELETE FROM`，把每个 WRITE 能力归为三类。2026-12-24 实测：

| 通道 | 数量 | 说明 |
| --- | --- | --- |
| 直写业务表 | 42 | 处理器内直接 `jdbc.update(...)`，无事务、无 Outbox 事件、绕过领域状态机 |
| 经 `OaActionGateway` | 11 | 已接领域应用服务 |
| 通道未识别 | 0 | — |

（删除 `OaBizCapabilities` 的直写版 `task.create` 前为 43 项，见 ADR-001。）

直写项的共性缺陷：**没有事务**（多表写入可能部分成功）、**没有领域事件**（下游通知/日历/自动化不触发）、
**绕过状态机**（例如 `task.status.update` 直接写 `status` 与完成时间）、**幂等缺失**（仅 `task.member.add`、
`project.member.add` 有先查后插，且无唯一约束保护，仍有竞态）。

风险最高的几项：

- `task.status.update`：绕过状态机，status=3 时直接写完成时间与 100% 进度
- `okr.checkin.create`：三条语句（INSERT + 2×UPDATE）无事务，可能部分写入
- `asset.purchase_order.create`：金额字段，上限 1e12
- `task.delete` / `form.design.publish` / `meeting.cancel` / `info.article.create`（绕过审核直接发布）/
  `task.member.add` 与 `project.member.add`（扩大可见范围）

完整清单以 `evidence/W0-GATE/summary.json` 的 `checks[id=G3].items.directWrite` 为准（含能力码、文件、行号、涉及表）。

## 决策

**42 项直写全部改为走领域应用服务**，不做「只改高风险项」的部分整改，也不做「全部登记豁免」。

- 改造参照模板：现有 11 项经 `OaActionGateway` 的实现（`task.create` / `task.assign` / `task.complete` /
  `workflow.*` / `form.data.save` / `im.message.send` / `hr.leave.submit`）。
- 目标服务映射（每项该调哪个应用服务方法）由只读调研产出后逐项落地，映射结论补进本 ADR。
- 若某项确实无法在合理成本内接到领域服务，必须走**豁免登记**：`spec/adr/write-channel-exemptions.json`
  写入 `{code, reason, adr}`；未登记的直写一律门禁红。当前豁免文件不存在（即零豁免）。

## 后果

- 写操作获得事务、领域事件、状态机与归属校验；AI 与传统工作台走同一条领域路径，行为一致。
- 改造涉及多域（任务 / OKR / 表单 / 项目 / 文件 / 设计系统 / 文章 / 资产 / 客户 / 会议 / 日程 / 通知），
  工作量大，需分批交付并逐批编译验证。
- 期间 G3 保持 RED 属预期；每完成一项，G3 的 `directWrite` 数量应下降，门禁可观测进度。

## 门禁口径

G3 判定：存在未豁免的直写能力即 RED。豁免必须同时给出 `reason` 与 `adr` 引用，缺一仍判红。

## 目标服务映射结论（2026-12-24 逐项调研）

42 项直写逐项核对了 `flowengine-*-application` / `-domain` 中的等价写方法，结论分布：

| 结论 | 数量 | 含义 |
| --- | --- | --- |
| A 有等价服务 | 31 | 可直接接线，注意字段与校验差异 |
| B 有相近服务但语义不等价 | 10 | 接服务后会被硬门禁拒绝，需同时调能力参数或补领域入口 |
| C 完全没有对应服务 | 2 | 必须新建领域服务 |

难度：低 25 / 中 15 / 高 3。逐项的目标类#方法与文件行号见调研产出，落地时按批补进本节。

### C 类（必须新建领域服务）

- `form.table.create`（`fe_form_table_doc` / `fe_form_table_content`）：全仓无实体、无仓储、无应用服务，
  只有 workai 自己在直写。建议新建 `FormTableDoc` 聚合与 `FormTableDocApplicationService#create`，与 `FormDesignApplicationService` 平级。
- `meeting.participant.reply`（`mt_participant`）：领域把 reply 定义为只读，`ParticipantRepository` 只有
  save/saveAll/find/markSignin/delete，没有回执更新方法。建议新建 `MeetingParticipantApplicationService#reply`，
  复用 `MeetingGuard` / `MeetingStateMachine` / `ParticipantRepository`。

### 必须先决策才能接线的问题

1. **任务状态编码冲突（会写坏数据）**：能力侧 `task.status.update` / `task.update` / `task.create` 把 `status=3` 当「已完成」，
   而领域 `OaTaskStatus` 是 `IN_PROGRESS=3`、`COMPLETED=6`（`flowengine-oaproject-domain/.../common/constant/OaTaskStatus.java:23,29`）。
   直接接线会把状态写错，**必须先统一状态编码契约**。
2. **B 类硬门禁**：`project.create` 要 `typeId`、`project.update` 要乐观锁 `version`、`project.issue.create` 要 `targetDate`、
   `okr.plan.create` 要求至少一个支撑任务、`task.checklist.add` 要求 `subTaskId`、`meeting.create` 不建主持人参与人行。
   这些是产品口径决策：要么扩能力参数，要么在领域新增受控入口。
3. **登录态依赖**：CRM / PM / Studio 的应用服务用 `LoginHelper` 取操作人。AI 走定时任务等无 HTTP 会话路径时，
   需确认 `LoginHelper` 能否从上下文取用户；网关现有 `ensureLoginMatches` 只在会话存在时校验。
4. **模块边界**：`OaCalendarAppService` 位于 `flowengine-admin-api` 而非 `*-application`，能否被 `OaActionGatewayImpl` 直接依赖需确认。
5. **行为变更需确认**：`file.delete` 领域语义是「进回收站 + 写台账 + 发 `FileRecycledEvent`」，
   与当前直写的 `del_flag='1'` 不同；`task.delete` / `task.member.add` 的领域权限比能力更宽（协作者可删、角色值由数字 2 变 `teamworker`）。

## 已完成批次

### 批次 1：文件域 3 项（2026-12-24）

- `file.folder.create` → `FeFileOperationService#createFolder`（`FileOperationHelper.java:112`）
- `file.move` → `FeFileOperationService#moveFile`（`FeFileOperationService.java:556`）
- `file.rename` → `FeFileOperationService#renameFile`（`FeFileOperationService.java:741`）

改造方式：网关接口 `OaActionGateway` 增 3 个方法，`OaActionGatewayImpl`（server）注入 `FeFileOperationService` 委托，
handler 改为 `ObjectProvider<OaActionGateway>` 取网关。身份走 `uid()` + `ensureLoginMatches()`，租户走 `inTenant()`，
方法上 `@Transactional(rollbackFor = Exception.class)`。

**授权预检保留在能力侧**：领域 `createFolder` / `moveFile` 不校验父目录/目标目录的可见性
（`FileOperationHelper.java:112-136` 只推导层级并授权创建者），因此能力侧原有的 `FILE_SCOPE` 只读预检必须保留，
否则等于放宽权限。只读校验不是写操作，不计入 G3。

门禁复跑：直写 42 → 39，经网关 11 → 14。

## 决策记录（2026-12-24）

1. **任务状态编码**：采用**契约层映射表**——能力参数保持不变，由网关按映射表把能力侧编码转成领域 9 态，
   模型侧无感。映射表落在契约侧，接线前必须先建好。
2. **B 类硬门禁**：采用**扩能力参数补齐字段**（`typeId` / `version` / `targetDate` / 支撑任务 / `subTaskId` /
   主持人参与人），不动领域门禁。
3. **C 类两项**：**新建领域服务**——`FormTableDocApplicationService#create` 与 `MeetingParticipantApplicationService#reply`。
4. **行为变更**：**接受，按领域语义走**——`file.delete` 变「进回收站 + 台账 + 事件」、
   `task.delete` 权限放宽到协作者、`task.member.add` 角色值改为 `teamworker`，均写进本 ADR 备案。

## 字段级缺口：结论已修正并修复（2026-12-24）

`crm.customer.create` 曾被判为「领域侧不存在 `firstContactPhone`，直接接线会静默丢字段」。
**该结论经三种独立方法复核后不成立，已修正**：

- 领域实体 `FeCrmCustomer.java:173` **有** `firstContactPhone`；`FeCrmCustomerPO` / `FeCrmCustomerConverter` 均有映射；
  实库 `fe_crm_customer.first_contact_phone` 列**存在**（`information_schema` 实查）。
- 真正缺的是**应用层**：`CustomerCmd` 无该字段、`CustomerApplicationService#create()` 未赋值——
  经领域服务建档时该字段被静默丢弃。

**已修复**（不需要改数据库、不需要动迁移）：
`CustomerCmd` 增 `firstContactPhone`；`create()` 赋值；`update()` 采用「非空才覆盖」
（老前端不传该字段，无条件覆盖会把库里的值清成 null）；
`createByCapability(..., contactPhone)` 增第 6 个形参并做 ≤32 校验；
变更日志快照 `customerSnapshot()` **刻意不加**该字段（与税号/银行账号同理，日志可见范围比详情更宽）。

其余「A 类」结论在接线前同样需要逐字段比对，不能只按方法名判定——本次即为例证。

## 批次 3：网关层 + 能力处理器接线（2026-12-24，直写清零）

**结果：门禁 G3 由 RED 转为 PASS——写能力 53 个，直写业务表 0（未豁免 0）、经网关 53、通道未识别 0。**

- `OaActionGateway` 由 15 个方法扩到 **54 个**（15 原有 + 38 新增 + `invokeAction`）；
  `OaActionGatewayImpl` 注入 23 个领域服务，每个方法 `@Transactional` + `uid/ensureLoginMatches` + **`inTenant(tenantId, ...)`**。
- 7 个能力处理器文件改写完成，编译通过（`flowengine-workai-domain` + `flowengine-workai-infrastructure` BUILD SUCCESS）：
  `OaTaskOkrCapabilities`（12）、`OaFormProjectCapabilities`（10）、`OaWorkspaceCapabilities`（7）、
  `NoticeSendCapability`（1）、`OaCrmMeetingExtras`（4）、`OaCalendarMeetingCapabilities`（2）、`OaBizCapabilities`（2）。
- 能力侧保留的只读预检（只读不计入 G3）：`file.delete` 的 FILE_SCOPE 授权预检（领域走回收站口径、不校验父目录可见性，
  删掉等于放宽权限）、`task.comment.add` / `task.checklist.add` 的 TASK_SCOPE、`task.member.add` 的 TASK_OWNER 与成员存在性、
  OKR 侧 6 个能力的 OKR_OWNER 计数、`notice.send` 的接收人同租户校验、`asset.purchase_order.create` 的供应商校验、
  `project.member.add` / `project.issue.create` 的项目权限、CRM 侧的客户/商机可见性、`studio.page.create` 的项目成员校验。

### 接线时同步修正的三处

1. **`project.detail` 补 `version` 输出**：`project.update` 走领域乐观锁、强制要传当前版本号，
   而详情原先既不 SELECT `p.version` 也不输出 `version`——模型拿不到版本号，更新链路是断的。已补（只读能力，不影响 G3）。
2. **能力 schema 按库列宽收口**：`fe_okr_plan.title` 300→200、`description` 2000→1000、
   `collab_task_checklist.title` 300→255。领域与库列宽一致，能力层放得更宽只会让超长内容先过 schema 再被领域拒绝。
3. **`meeting.participant.reply` schema 上限 32→16**，与 `mt_participant.reply VARCHAR(16)` 对齐。

### 两处遗留缺口的处置（2026-12-24，按最佳实践定案）

1. **`project.update` 的 `status` / `progress`：从网关签名与能力 schema 中移除，传入即报错**。
   依据：项目状态由领域状态机承载——`PmProjectApplicationService` 有 `submitReview` / `review` / `start` /
   `cancel` / `archive`，各带 `requireSubmittable` / `requireReviewable` / `requireStartable` /
   `requireCancellable` / `requireArchivable` 门禁；通用 `update` 写 status 等于**绕过状态机**。
   而 `progress` 在领域侧**没有任何写入口**（只在创建时置 0），写进去只会得到一个没人维护的列。
   原先「收下参数但不落库、仍返回 `updated=true`」是**假成功**——模型会以为状态/进度已改。
   处置：`OaActionGateway#updateProject` 签名去掉这两个形参（签名层面不给口子）；
   能力 schema 去掉这两个字段，并在能力层**显式抛错**说明「状态须走立项评审/启动/取消/归档等专用流程」。
   后续若要让 AI 改项目状态，应新增**专用能力**（各自走对应领域方法），而不是塞回通用更新。
2. **`project.member.add` 的跳过原因不可区分：能力层补只读存在性预检**。
   领域对「已是成员」与「用户不存在」都按跳过处理，网关只能给出 `added=false`。
   处置：能力层补一条 `sys_user`（同租户、`del_flag='0'`）只读预检，把「用户不存在」挑出来报错；
   剩下的 `added=false` 就只可能意味着「已经是成员」（领域幂等），语义不再含糊。只读预检不计入 G3。

### 接线后门禁

`red=0 / warn=1 / pass=7 / skip=1`；G3：写能力 53 个，直写 0、经网关 53、通道未识别 0。


## 批次 2：38 个直写能力的领域侧写入口（2026-12-24）

按域切分并行完成，**38/38 全部有领域侧写入口**（能力处理器与网关接线见批次 3）：

| 域 | 能力数 | 落点 |
|---|---|---|
| 表单 | 10（form.* 6 + project.* 4） | `FormDesignApplicationService` 新增 5 个写方法；**新建** `FormTableDoc` 聚合/仓储/`FormTableDocApplicationService#create`（`form.table.create`） |
| 项目/任务/OKR | 12 | `OaTaskService` / `OaTaskCommentService` / `OaTaskCheckItemService` / `Objective` / `KeyResult` / `Checkin` / `Plan` 各增 `*FromCapability` 入口 |
| CRM/会议/日历 | 7 | `Customer/Opportunity/Followup` 各增 `createByCapability`；`MeetingAppService` 增 3 个入口；**新建** `OaCalendarEventApplicationService#createPersonalEvent` |
| 资产/文件/工作室/资讯/公告 | 8 | `AssetCommandAppService#updateOwnedInfo`、`PurchaseAppService#createDraft`、`FeFileOperationService#deleteOwnFile`、`StudioProject/StudioPage#createOwned`、`CommunityService#createOwnedArticle/updateOwnedArticle`、`SysNoticeApplicationService#sendDirectNotice` |
| 补漏 | 1 | `okr.objective.create`（位于 `OaBizCapabilities`，前两批都漏了）→ `ObjectiveApplicationService#createFromCapability` |

**接线硬要求**：这些入口的仓储查询走 MyBatis-Plus 租户拦截器，**无租户上下文时按默认租户 `000000` 过滤**，
非默认租户会「查不到关联数据」（写入行本身按入参显式写 `tenant_id`，不会写错租户）。
因此网关实现必须把调用包在 `inTenant(tenantId, ...)` 内，不能只靠方法签名传 `tenantId`。

### 批次 2 期间的三项处置

1. **`fe_okr_key_result.confidence` 与 `fe_okr_objective.progress`：领域打卡必须同步回写**。
   读侧直接读这两列的落库快照——`/okr/stat/radar` 健康率、`/okr/stat/summary` 三档卡片、
   `/okr/intervention/scan` 风险扫描、KR 列表/详情、目标列表/树/详情、统计对齐树、全局搜索、超级表单目标列表、
   AI 的 `okr.detail` / `okr.kr.list` / `okr.objective.list`。
   领域打卡原本只写 KR 的 current/progress/score，不回写这两列；AI 能力原本直写会回写。
   若不处理，接线后会出现「打卡成功但看板与目标进度停在旧值」。
   **处置**：`CheckinApplicationService#createFromCapability` 在打卡后同步回写 KR.confidence 与目标 progress，
   目标进度用领域统一的 `ProgressCalculator.weightedPercent`（与对齐树 `avgProgress`、`/progress` 接口同口径），
   而不是原直写的 `AVG(progress)`——两套算法并存正是读侧长期背离的来源。
   「目标进度应由 KR 派生、不该落库」记为技术债，不在本批次推翻。
2. **OKR confidence 入参收敛为枚举码**。列是 `varchar(16)` 存 `on_track/at_risk/off_track`，
   原能力却写 0-1 数值字符串，而 `ConfidenceEnum.ofCode` 对未知值**兜底返回 `ON_TRACK`**（脏值会被当成「正常」）。
   网关层显式拒绝数值入参，不自行发明数值→枚举阈值。
3. **`mt_participant.reply` 校验收紧到 16**。实库与迁移都是 `VARCHAR(16)`，领域与能力 schema 却按 32 放行，
   17~32 字符会先过校验、再在数据库层报「value too long」并回滚整个事务。
   收紧校验与列对齐，不加 DDL（回执语义本身只是状态词）。

### 批次 2 记录的行为差异（按决策 4「接受领域语义」备案）

- `file.delete`：走回收站标准口径（`recycle_flag='1'` + 回收站台账 + 事件 + 缓存失效），非原直写 `del_flag='1'`。
- `notice.send`：额外触发 WS/SSE 推送与 IM 派发（原直写只落库）。
- `asset.purchase_order.create`：状态由 `'draft'` 改领域口径 `'DRAFT'`；单号由 `"PO"+id` 改 `PO+时间戳+随机码`。
- `studio.project.create`：`status`/`starred` 实库是 `CHAR(1)`，原能力写 `'active'`/`false` **与列类型不兼容**
  （原能力本身就是坏的），领域改 `'0'`/`'0'`。
- `meeting.cancel`：走状态机，已完成/已归档会议不可取消。
- `okr.objective.create`：归档周期拒绝新建；同周期同级权重合计 ≤100；`weight` 越界由静默钳制改为拒绝。
- `okr.delete`：目标下仍有 KR 时拒绝删除（原直写会留孤儿 KR）。
- `task.comment.add`：`type`/`scope` 由 `'comment'`/`'task'` 改为 `'1'`/`'inner'`（对齐表默认值与 PO 字典；
  全仓无按这两个值过滤的读 SQL，前端只把 `scope==='outer'` 当外部）。
- 列宽对齐：`studio_project.project_type` 32 / `description` 1000、`article_info.article_title` 200、
  `collab_task_checklist.title` 255、`fe_okr_plan.title` 200 / `description` 1000——领域按库列宽校验，能力 schema 更宽的部分需同步收紧。



