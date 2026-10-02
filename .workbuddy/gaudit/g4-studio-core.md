# G4 Studio 核心 CRUD 审计发现

- 审计对象：oa-service（Maven 多模块）Studio 模块「核心业务 CRUD」（页面/项目/组件/组件集/事件/变量/版本/评论/素材/文件夹/画布/令牌/徽章/预览）
- 审计方式：四维只读代码审计（bug / perf / minimal / enterprise），未修改任何文件
- 覆盖范围：api 层 13 个 Controller + StudioIds；application 层 16 个 ApplicationService + StudioPageContentSanitizer；domain 层实体与 Repository 接口（含 DTO）；infrastructure 层 RepositoryImpl 与 Mapper（Mapper 全部为空 BaseMapper，逻辑均由 RepositoryImpl 以 LambdaWrapper 实现）
- 全部实现类均已实际读取后下结论，发现均标注 文件相对路径:行号（相对 D:\dev\oa-service）
- 严重级别：P0 阻断 / P1 高 / P2 中 / P3 低

发现总数：19；其中 P0：0，P1：4，P2：8，P3：7。

---

## P1（高）

### G4-1【bug】preview-bundle 的 ETag 不随页面 content 变化而失效，304 缓存可返回旧内容

- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioProjectController.java:112-135`；`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageApplicationService.java:140-163`
- 维度：bug
- 严重级：P1
- 问题描述：`previewBundle` 的 ETag 仅由 `"proj-{id}-{revision}"` 组成（第 123 行），revision 取 `studio_project.revision`。但预览包内容 `loadPreviewBundle` 含全部页面 content（`StudioPageRepositoryImpl.selectListWithContentByProject`），而页面保存（`StudioPageApplicationService.update` → `StudioPageRepositoryImpl.updateWithRevision`）只递增 `studio_page.revision`，**不联动项目 revision**。因此页面 content 编辑保存后，preview-bundle 的 ETag 不变，浏览器/网关继续命中 `If-None-Match` 返回 304，预览渲染的是旧页面内容——缓存正确性失效。
- 修复建议：ETag 纳入页面侧版本信号（如 `proj-{id}-{projectRevision}-{maxPageRevision}`，或为项目维护一个内容版本号并在页面保存成功时一并递增）。

### G4-2【bug】事件/变量乐观锁更新对 actions / triggerParam / value 无条件 SET，前端缺传即静默清空存量

- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/StudioEventRepositoryImpl.java:95-96`；`StudioVariableRepositoryImpl.java:91`；`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioEventApplicationService.java:165-201`（updateOne 构造 patch，字段直接取 item、可能为 null）
- 维度：bug
- 严重级：P1
- 问题描述：按"对象级增量"语义（类注释「保存走 upserts + deleteIds 增量，改 1 条只写 1 行」，文档 34 §11.4），其余字段（nodeId/scope/trigger/sortNo/enabled/name/valueType）均用 `.set(字段 != null, ...)` 条件写入，唯独 `StudioEvent::getTriggerParam`、`StudioEvent::getActions` 与 `StudioVariable::getValue` 无条件 `.set(...)`。`updateOne` 中这些值直接来自请求 item，前端未传即为 null —— 只要前端某次提交未携带 actions（例如只改 triggerParam），仓储会把库里既有 actions 覆盖为 NULL，**核心动作链数据不可逆丢失**。同模式存在于变量 value 字段。
- 修复建议：与同方法其余字段一致改为条件 set；若要支持"显式清空"语义，需引入哨兵并在文档中明确约定，不能与增量语义混用。

### G4-3【enterprise】项目删除级联不完整：版本/评论/素材/组件/组件集/Token 集合全部遗留为孤儿数据

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioProjectApplicationService.java:198-209`（deleteByIds 仅级联 page/canvas/folder）；对应 Repository 接口 `StudioVersionRepository`、`StudioCommentRepository`、`StudioAssetRepository`、`StudioComponentRepository`、`StudioComponentSetRepository`、`StudioTokenCollectionRepository` 均无 `deleteByProjectId`
- 维度：enterprise
- 严重级：P1
- 问题描述：删除项目时只级联清理页面（连带事件/变量）、画布、文件夹。而 `studio_version`（snapshot 单条可达 1.4M 字符）、`studio_comment`、`studio_asset`、`studio_component`、`studio_component_set`、`studio_token_collection` 均带 project_id 且无级联删除路径，成为永久孤儿行。后果：① 大字段快照/素材引用长期积累撑大数据库；② 项目 id（雪花 id 不复用）虽不易复用，但孤儿行仍会被"按项目 ID"的查询口径（如 selectListByProject）扫到产出噪音；③ 与代码注释明确的「删项目不删页面会留下大量孤儿页面数据…显著膨胀数据库」的既定治理目标不一致。同文件 262-271 行 deleteByProjectId 同样只覆盖事件/变量/页面。
- 修复建议：为上述 6 个 Repository 补充 `deleteByProjectId` 并纳入 `StudioProjectApplicationService.deleteByIds` 级联；或对删除项目统一走离线 purge 任务。

### G4-4【enterprise】全模块缺少资源归属校验与数据隔离（水平越权面），各服务校验标准不一致

- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/StudioProjectRepositoryImpl.java:42-53`（selectPage 无 user 过滤）、56-60（selectById）；`StudioProjectController.java:49-58`；各服务 `selectById`/`update`/`deleteByIds`（如 `StudioPageApplicationService.java:67-73,197-221`、`StudioCanvasApplicationService.java:142-156`、`StudioCommentApplicationService.java:89-133`、`StudioVersionApplicationService.java:96-110`、`StudioComponentApplicationService.java:41-47`）均按 id 直接读改删
- 维度：enterprise
- 严重级：P1（若产品面向多用户数据隔离；若是全员共享的单一租户设计则为口头确认项）
- 问题描述：系统已通过 `LoginHelper.getUserIdStr()` 写入 createBy/updateBy（多用户语义），但所有读/改/删路径均不校验「资源属于当前登录用户或当前用户有权限项目」，仅做参数非空与格式校验。对照而言，20260923 才为事件/变量批量接口补了 `assertPageInProject`/`assertEventIdsBelong`（`StudioEventApplicationService.java:103-111,129-140`、`StudioVariableApplicationService.java:118-166`），说明团队已意识到该风险，但页面/画布/文件夹/组件/组件集/素材/Token/版本/评论/项目本体仍未覆盖——校验标准不统一。任何登录用户可通过枚举 id 读取、修改、删除他人项目数据。
- 修复建议：在 Application 层统一资源归属校验（或引入项目成员表），至少覆盖「按 id 读详情 / 更新 / 删除」路径；事件/变量的做法可作为模块内样板推广。

---

## P2（中）

### G4-5【bug】画布软删"至少留一活画布"门禁按首条画布所属项目计数，跨项目混删可清空他项目画布

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCanvasApplicationService.java:142-156`
- 维度：bug
- 严重级：P2
- 问题描述：`softDeleteByIds` 只取 `ids.get(0)` 的画布项目做 `countActiveByProject`，却用 `ids.size()` 与活跃数相减。若一次调用携带跨项目 id（接口无项目参数、无归属校验），门禁结果错误：例如项目 A 有 5 张活画布、项目 B 有 1 张，传入 [A×4, B×1]，`active(A)=5`，`5-5<1` 不成立即放行，项目 B 的唯一活画布被软删，B 变成 0 画布空项目（后续新建页面将无画布可挂）。同时这也是一条「不校验归属即可删任意项目画布」的越权通道（与 G4-4 同源）。
- 修复建议：按 `selectByIds` 结果分组 projectId 逐组计数校验；并补归属校验。

### G4-6【bug】"至少留一"软删门禁为 TOCTOU 非原子校验，并发删除可突破约束

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageApplicationService.java:197-221`（202-217 逐页 selectById + countActiveByCanvas 后 218 行才 softDeleteByIds）；`StudioCanvasApplicationService.java:142-156`（同模式）
- 维度：bug
- 严重级：P2
- 问题描述：画布"至少留一页"与项目"至少留一画布"的约束通过「先 count 再 update」实现，两步之间无锁、无唯一约束兜底。并发删除同一画布下不同页面（或同项目不同画布）的两个请求，各自 count 时都满足 ≥1，随后都执行删除，最终该画布/项目可能只剩 0 条活跃记录，违反业务不变量。页面软删明示「画布内至少留一页」约束（第 195 行），该约束在并发下不可靠。
- 修复建议：将约束并入删除 SQL 的 WHERE 子句（如 `WHERE (SELECT count(...)) - 本次删除数 >= 1`）单条原子语句执行，或对目标画布/项目行加行锁（SELECT … FOR UPDATE）后再校验删除。

### G4-7【bug】sortOrder 由服务端 max+1 分配声明与实际不符：前端可传值，且并发下服务端自身也撞号

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageApplicationService.java:75-101`（注释宣称「sortOrder 由服务端统一分配…不接受前端传入」，实现 `if (entity.getSortOrder() == null)` 才分配，前端传值则直接使用）；`StudioCanvasApplicationService.java:59-82`、`StudioFolderApplicationService.java:49-71`（同模式）
- 维度：bug
- 严重级：P2
- 问题描述：① 注释与行为矛盾：前端只要求传一个非 null sortOrder 即可绕过"服务端统一分配"（而该服务的背景正是 20260916 修复"并发新建时前端各自算出的序号会撞车，导致排序不稳定"）。② 即使走服务端分配，`selectMaxSortOrder` 取 max 值 +1 与插入不是原子的：并发新建两个同项目页面会读到相同 max，得到相同 sortOrder，重复序号导致列表排序不稳定（同上问题在服务端重现）。③ 排序接口 `updateSortOrders` 允许任意传入 sortOrder 值（含重复），无校验也无归一化（`StudioPageApplicationService.java:171-193`）。
- 修复建议：insert 路径强制忽略/覆盖前端 sortOrder；用 (project_id, sort_order) 唯一索引或在事务内对项目行加锁后取 max+1；排序接口可考虑归一化重排。

### G4-8【bug】"页面数"统计口径与回收站不一致：countPages / badge_pages 把回收站页计入

- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/StudioProjectRepositoryImpl.java:133-141`（countPages 仅 eq delFlag，无 `isNull(deletedAt)`）；`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioBadgeDatasetApplicationService.java:54-56`（badge_pages 同口径）
- 维度：bug
- 严重级：P2
- 问题描述：`StudioPageRepositoryImpl.selectListByProject` / `selectTrashByProject` 均显式用 `deletedAt` 区分活跃与回收站，唯独 `countPages` 与 `badge_pages` 未过滤 `deletedAt`。项目列表页展示的"N 个页面"与徽章"页"数会把已进回收站的页面算进去，造成列表与计数两套口径、数字虚高，用户无法自解释。
- 修复建议：countPages 与 badge_pages 查询补 `isNull(deletedAt)` 条件，与列表口径对齐。

### G4-9【enterprise/minimal】Application 层直连 Infrastructure Mapper：BadgeDataset 服务破坏 DDD 分层且 SQL 口径游离

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioBadgeDatasetApplicationService.java:27-28`（注入 `org.flowengine.infrastructure.studio.mapper.StudioCommentMapper`/`StudioPageMapper`）；44-56（SQL 直写）
- 维度：enterprise / minimal
- 严重级：P2
- 问题描述：应用服务直接依赖 infrastructure 层 Mapper 并编写 LambdaWrapper 查询，违反本模块 DDD 分层（该模块当前目标恰是消除 application→infrastructure 反向依赖，属已知违规模式新增实例）。同时该处手写查询与 `StudioProjectRepositoryImpl.countPages` 存在两套重复口径（并各自带 G4-8 的相同缺陷），后续修复需改两处，维护成本高、易漂移。
- 修复建议：将两个计数下沉为 domain Repository 接口方法（如 `StudioProjectRepository.countPagesActive`），由 BadgeDataset 服务经接口调用，删除对 Mapper 的直接依赖。

### G4-10【bug】评论允许"回复的回复"，超出两层会话模型，删除回复时子回复成为孤儿

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCommentApplicationService.java:157-168`（checkParent 仅校验父评论存在且同页，不限制 parent 必须是顶层）；`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/StudioCommentRepositoryImpl.java:65-79`（deleteByIds 仅覆盖 `id IN ids OR parentId IN ids`）
- 维度：bug
- 严重级：P2
- 问题描述：数据模型与前端按「顶层评论 + 一层回复」组装会话（类注释 19-20 行）。但服务端允许 parentId 指向另一条回复，产生三层嵌套：① 前端按两层组装时该评论成为"回复的回复"，渲染成孤儿或异常；② 当删除对象是一条中间回复时，其下子回复的 parentId 不在 ids 中，也未被递归级联，形成失联孤儿评论。另外 `checkParent` 未校验父评论与子评论 projectId 一致（仅校验同 pageId），若父评论跨项目伪造 pageId 可绕过归属（与 G4-4 同源）。
- 修复建议：insert 时限定 parentId 必须指向顶层评论（parent.parentId == null）；deleteByIds 对命中"回复"的 id 递归收集其子回复一并删除；至少补 projectId 一致性校验。

### G4-11【perf】事件/变量批量保存逐行单条 SQL、批量大小无上限，最大可构成写放大与内存 DoS

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioEventApplicationService.java:89-97`（循环内逐条 insert / updateWithRevision，各一次 DB 往返）；`StudioVariableApplicationService.java:107-114`（同模式）；`StudioEventApplicationService.java:38`（单事件 actions 上限 512KB，但 upserts 条数无上限）
- 维度：perf
- 严重级：P2
- 问题描述：单次请求可携带任意数量 upserts/deleteIds，服务端逐行执行 SQL：1000+ 事件/变量的页面一次保存即千级往返（事务内串行，持锁时间随条数线性增长，拖长并发提交窗口）。单条 actions 允许 512KB，如果前端异常或恶意提交 N 条，请求体先构造超大字串内存，再逐行写入 DB，构成写放大与 DoS 面（无总大小/条数上限）。
- 修复建议：对 upserts/deleteIds 设置条数上限（如单次 ≤500）并返回明确错误；循环内改批量插入（MyBatis-Plus 批量或分批 100 条）；提示前端对大页面按草图分批提交。

### G4-12【bug】版本保留上限 trimOverflow：并发保存可突破 30 条上限、同秒排序不稳定可能误删新版本

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioVersionApplicationService.java:120-128`；`StudioVersionRepositoryImpl.java:38-47`（selectListByProject 仅 `orderByDesc(createTime)`，无 id 次级排序）
- 维度：bug
- 严重级：P3
- 问题描述：trimOverflow 先 `selectListByProject`（内存列表）再 `subList(30, size)` 逐条 `deleteById`。问题：① 两个并发保存版本（低频但存在，如双会话）各自都读到 ≤30 条列表，均判定不需要清理，最终版本数可冲到 60，突破 VERSION_KEEP_COUNT；② createTime 为秒级精度且无次级排序键，同秒插入多个版本时 subList 截掉的是"列表尾部"，可能误删刚插入的新版本；③ 逐条 delete 产生 N 条 SQL。
- 修复建议：删除改为单条 SQL（`WHERE id NOT IN (SELECT id … ORDER BY createTime DESC LIMIT 30)` 或按 id 排序的窗口），并把"仅当条数 ≥ 上限"条件并入语句，保证并发下的收敛。

---

## P3（低）

### G4-13【bug】页面在回收站时恢复历史版本报误导性错误，且恢复写回的乐观锁语义错位

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioVersionApplicationService.java:95-110`；`StudioPageRepositoryImpl.java:120-138`（updateWithRevision 含 `isNull(deletedAt)` 条件）
- 维度：bug
- 严重级：P3
- 问题描述：`restore` 通过 `studioPageApplicationService.selectById`（不校验 deletedAt）取当前页，再调用 `update`；若目标页已在回收站，`updateWithRevision` 的 `isNull(deletedAt)` 使 UPDATE 影响 0 行，对外报"该页面已被其他会话修改，请刷新后重试"——实际与并发无关，用户得到错误归因。虽不造成数据损坏，但排查成本高。
- 修复建议：restore 前显式校验页面活跃状态（deletedAt == null 且 delFlag=0），不活跃则报"页面已被删除，无法恢复版本"。

### G4-14【perf】排序批量更新逐行 SQL 且无条数上限；画布排序不过滤回收站

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageApplicationService.java:171-193`；`StudioCanvasApplicationService.java:116-138`；`StudioCanvasRepositoryImpl.java:84-91`（updateSortOrder 仅 `eq(delFlag)`，缺失 `isNull(deletedAt)`，与页面版本 141-149 行不一致——回收站画布也可被排序接口改写）
- 维度：perf
- 严重级：P3
- 问题描述：拖动排序一次性提交 N 项时逐条 UPDATE（1 次/项）；`orders` 无大小上限，异常请求可一次提交数千条 ID。画布 updateSortOrder 的条件集与页面不一致，回收站画布会被排序接口静默修改，属边界一致性瑕疵。
- 修复建议：排序接口限制单次条数；画布 updateSortOrder 补 `isNull(deletedAt)` 与页面对齐；低频路径可不追求批量，但要加上限防护。

### G4-15【bug】无画布归属的旧页面（canvasId 为 null）无法软删进回收站

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageApplicationService.java:202-209`
- 维度：bug
- 严重级：P3
- 问题描述：`softDeleteByIds` 对 `canvasId == null` 的页面直接抛"页面缺少归属画布"。画布是 20260918 才引入的概念（注释 34-35 行），此前创建的历史页面可能没有 canvasId，这些页面永远无法走"软删→回收站→恢复"流程，只能硬删（deleteByIds）且不会真正进回收站，用户视角表现为"删除按钮报错"。
- 修复建议：对 canvasId 为 null 的页面单独归入"未分配画布"桶（跳过画布门禁直接允许软删），或数据迁移时补挂默认画布。

### G4-16【minimal】死代码与未使用接口方法若干；一处注释与实际 SQL 不符

- 位置：
  - `flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/StudioVersionRepositoryImpl.java:85-107`（deleteOldestExceed：未在 Repository 接口声明、application 层无调用，实现还存在 `OFFSET keepCount` 无 LIMIT 的 PostgreSQL 特有写法与逐条删除的旧思路，与现行 trimOverflow 重复）及 71-79（countByProject 无调用方，trim 用的是 `selectList(...).size()`）；
  - Repository 接口虚置方法：`StudioCommentRepository.selectReplies`（Impl 82-88）、`StudioEventRepository.selectByPageAndNode`（Impl 43-52）、`StudioComponentRepository.selectListBySet`（Impl 42-48）——grep 确认 application 层无任何调用方；
  - `StudioPageRepository.updateById` / `StudioCanvasRepository.updateById` / `StudioProjectRepository.updateById` 在 application 层无调用方（仅 Mapper 层被 Collab/AI 服务使用）；
  - `StudioProjectRepositoryImpl.java:45-46`：注释写「列表页排除 description 等长文本」，但 wrapper 实际未调用 `.select(...)` 排除任何字段（下一句又补"本表无大字段"，自相矛盾）。
- 维度：minimal
- 严重级：P3
- 问题描述：上述接口/方法为无消费者的重复实现，属于死代码，占用维护注意力且有两个实现会漂移（版本清理逻辑两套、计数逻辑两套）；注释与实现不符会误导后续维护。
- 修复建议：删除无调用方的接口方法与实现；若保留为未来扩展，加注释说明消费方；修正 selectPage 注释。

### G4-17【perf】评论列表全量返回无分页无上限

- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/StudioCommentRepositoryImpl.java:33-40`；`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCommentApplicationService.java:39-44`
- 维度：perf
- 严重级：P3
- 问题描述：`selectListByProject` 一次性返回项目（或页面）全部未删评论，无 LIMIT/游标。评论是协作高频产物，长期项目评论数无界，列表接口会随数据增长退化；虽然单条评论有限长（2000 字符），但条数无约束。
- 修复建议：服务端加近期/分页（如按 createTime 倒序 LIMIT 200 + 客户端增量加载），或在数据层统计阈值告警。

### G4-18【enterprise】insert/update 校验缺口：项目存在性、canvasId 归属、pageId∈projectId 未校验（与事件/变量已补齐的校验不一致）

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageApplicationService.java:82-101`（insert 不校验 project 存在、canvasId 是否属于该 project）；`StudioVersionApplicationService.java:63-86`（insert 不校验 pageId 存在性与 pageId∈projectId，版本可挂在不存在/他人页面）；`StudioComponentApplicationService.java:60-70,79-99`（update 时前端可传任意 projectId 覆盖，组件可被"搬"去其他项目，validate 不校验）；`StudioComponentSetApplicationService.java:50-70`、`StudioTokenCollectionApplicationService.java:48-67`、`StudioAssetApplicationService.java:43-71`（insert 仅要求 projectId 非空，不校验项目存在）
- 维度：enterprise
- 严重级：P3
- 问题描述：事件/变量批量接口 20260923 已补 `assertPageInProject`/`assertProjectExists`，但其余实体的写路径仍停留在"非空校验"水平：页面可挂到不存在/他人的 canvasId 下、版本快照可指向任意 pageId、组件可跨项目移动、所有 insert 可在不存在的 projectId 下造数据。这些不是高频利用路径，但会污染数据完整性，并使后续归属校验（G4-4）落地时埋雷。
- 修复建议：以事件/变量服务为样板，为各实体 insert/update 补 project 存在性 + 父子归属（page↔canvas↔project）校验；组件 update 忽略前端 projectId，统一用存量值。

### G4-19【bug】content strip 失败静默放行（catch 返回原串），极端 JSON 嵌套可绕过去双写保护；递归 strip 无深度护栏

- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPageContentSanitizer.java:39-67`（catch Exception 返回原 content，strip 语义静默失效）；71-86（stripNodeEvents 随 children 递归，无深度上限）
- 维度：bug
- 严重级：P3
- 问题描述：Jackson readTree 对 JSON 嵌套深度有上限（默认有限值），一旦 content 嵌套超过上限，解析抛异常被 catch 吞掉并原样返回 —— 服务端本应剔除 events/variables（独立表为权威源、防双写漂移，注释 10-14 行），此时会带着内嵌 events 落库，出现双写漂移，且无任何日志告警级别提示（仅 warn 一条）。递归 stripNodeEvents 的深度等于节点树深度，在极端嵌套下也会先耗尽栈，同样落入 catch 静默路径。
- 修复建议：strip 失败时改为拒绝保存（宁可让用户看到明确错误，也不静默污染权威数据），或至少用 error 级日志 + 指标暴露；对 stripNodeEvents 增加深度计数护栏（如 64 层截断并记 warn）。

---

## 四维覆盖汇总

| 维度 | 发现数 | 条目 |
| --- | --- | --- |
| bug（正确性/健壮性） | 11 | G4-1, G4-2, G4-5, G4-6, G4-7, G4-8, G4-10, G4-12, G4-13, G4-15, G4-19 |
| perf（性能） | 3 | G4-11, G4-14, G4-17 |
| minimal（极简性） | 2 | G4-9, G4-16（另 G4-9 兼具 enterprise） |
| enterprise（企业级） | 4 | G4-3, G4-4, G4-9, G4-18 |

说明：G4-9 同时计入 enterprise 与 minimal（应用层直连 Mapper 既是分层违规也是职责混淆）。四个维度均有发现，无"未发现"维度。

## 修复优先级建议（合并去重后的执行顺序）

1. G4-2（数据丢失风险，改动最小：两个仓储条件 set）
2. G4-1（缓存正确性：ETag 纳入页面 revision）
3. G4-3（级联删除补全，随 DDD 整改批次走）
4. G4-4 + G4-5 + G4-18（归属与校验体系化，可一次设计落地）
5. G4-6 / G4-7（并发边界，与排序/回收站流程改造同批）
6. 其余 P3 随重构顺手清理（G4-16 死代码可与 G4-9 同批）。