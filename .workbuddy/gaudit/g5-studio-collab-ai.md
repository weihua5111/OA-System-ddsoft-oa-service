# G5 Studio 协作/AI/持久化审计发现

- 审计对象：oa-service Studio 模块「协作房间 / AI 供应商 / 偏好与视口持久化」
- 审计方式：四维只读代码审计（bug / perf / minimal / enterprise），未修改任何文件
- 审计时间：2026-10-01
- 范围：flowengine-studio-api / application / domain / infrastructure 下指定文件 + db/migration 相关 SQL + application.yml 安全片段
- 结论概览：共 20 条发现（P0×1，P1×5，P2×6，P3×8）。四个维度均有发现。
- 前提说明：协作房间当前遵循「编辑器免登录」产品约定（`/studio/collab` 在两个鉴权排除清单中，见 application.yml:302 / :324），审计仍按企业级安全基线对越权面做了评级；若产品明确将该项目定为纯内网无敏感数据集，G5-1 可降级处理，但 G5-2/G5-4 的越权面不受此影响。

---

## 一、协作房间（WebSocket）

### G5-1【enterprise/bug】`/studio/collab` 无鉴权 + guest 默认放行 + 首进者即 owner，任意未认证者可达任意房间
- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/collab/StudioCollabWebSocketConfig.java:28-29`（`allow-guest` 默认 `true`）、`:49-59`（无 token 时用自拟 `clientId` 造 `guest:<clientId>` 身份）、`:60-61`；`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:96-119`（`ensureRole`：`count==0` 即插 `owner`）、`:125-149`（`openMember` 兜底 editor）；`flowengine-server/src/main/resources/application.yml:302,324`（`/studio/collab` 免登录）。
- 维度：enterprise（bug 副维度：越权）
- 严重级：P0
- 问题描述：握手只要求 `projectId` 非空（`:46-47`），无 token 且 `allow-guest=true` 时放行任意自报身份（`:50-59`）。由此形成四条攻击链：
  1. **读越权**：任意人连任一 `projectId` 房间，`openRoom` 直接返回整项目内存页快照（完整画布内容），无需任何凭证（`StudioCollabApplicationService.java:270-297`）；
  2. **写越权/提权**：首个进入者被 `ensureRole` 授予 `owner`（`:105-111`），后续进入者也默认 `editor`（`openMember` 无分享令牌时兜底 `editor`，`:134-148`），均可提交任意 op 修改他人页面（`allowed()` 对 owner/editor 放行全部 kind，`:412-420`）；
  3. **身份冒认**：`guest:<clientId>` 直接映射 member 表中既有行（含 owner），任何知道/猜中某 clientId 字符串的人即以该成员身份进入（`ensureRole`/`openMember` 用 `userId` 精确匹配，`:96-104 / :125-133`）；
  4. **DoS 面**：成员表异常时按 `editor` 放行（`:115-118 / :145-148`），等于鉴权链路故障时全员可写；且 `baseline`（覆盖空房间页）无角色限制、无大小上限（`StudioCollabWebSocketHandler.java:75-80`），WS 帧无容器级大小限制。
- 修复建议：至少三选一组合实施：
  1. 握手前用 projectId 查成员/项目归属表做真实鉴权（token 有效时校验 LoginHelper 用户是否项目成员/owner），guest 仅在明确的内网演示环境开启；
  2. guest/匿名一律只给 `viewer` 角色，禁止任何写类 op（`allowed()` 只放行 `view`/`presence`），owner 仅能由登录用户首个认领；
  3. `openMember`/`ensureRole` 的成员表异常分支改为拒绝而非降级放行；`baseline` 增加 owner-only 与大小上限；配置容器级 `maxTextMessageBufferSize` 限制帧大小，并给 `clientId` 设置长度上限。

### G5-3【bug】op 广播无房间级总序，跨连接并发时监听端可能反向应用
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:315-358`（`submit`：锁内分配 seq、锁外回帧）、`flowengine-studio-api/src/main/java/org/flowengine/studio/api/collab/StudioCollabWebSocketHandler.java:66-73`（`submit` 返回后各自 I/O 线程立即 `broadcast`）。
- 维度：bug（并发正确性）
- 严重级：P1
- 问题描述：20261001 已将 op 落库改为单线程异步（`:71-75, :346`），消除了「persist 慢导致广播滞后」；但**广播本身仍无总序**：两个连接各自的容器 I/O 线程并发执行 `handleTextMessage → submit → broadcast`，seq 分配虽在锁内有序，广播却发生在锁外且由不同线程发出。监听方（第三个客户端）可能先收到 seq=6 的 op 再收到 seq=5 的 op，按到达顺序应用后与服务器内存终态（后写者赢）发散——例如 A 设置 left=100（seq5）、B 设置 left=200（seq6），客户端反向应用后 left=100。真正按 seq 排序的只有断线重连的 `loadOpsAfter` 路径。
- 修复建议：给每个房间建一条串行广播队列（per-room 单线程 executor 或轻量 FIFO send-queue），`submit` 回帧与所有 fan-out 都经该队列发送；或客户端侧按 `seq` 缓冲乱序帧（需对 op 类帧做排序，presence 类可丢序）。二者必做其一，并在注释中更正「按 seq 回帧控制」的表述（当前并无任何机制保证该顺序）。

### G5-5【perf/bug】压实过程存在并发竞态（旧快照可能覆盖新快照）且每次都全量重写所有页
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:349-353`（`submit` 内每 200 op 直接 `compact`）、`:387-396`（`compactNow`）、`:402-410`（`releaseRoom`）、`:550-569`（`scheduleCompact`）、`:579-607`（`compact`：锁内只深拷贝，写库全部在锁外）、`:610-670`（`writePageContents`：每页 1 select + 1 update）。
- 维度：perf（bug 副维度：并发竞态）
- 严重级：P1
- 问题描述：四个调用入口（submit 线程 / compactScheduler 线程 / 断连 I/O 线程 / 显式 flush 线程）可在不同线程上并发执行 `compact`。锁只保护「深拷贝+取 seq」，DB 写（快照 `selectById→insert/update` 双语句 + 全页写回）在锁外无序交错，出现两种后果：
  1. **快照回退**：seq=120 的深拷贝快照先落库、seq=100 的后落库（覆盖），此时若进程随后崩溃，重启后 `loadRoom` 从 seq=100 开始 `replayOps`，而 seq 101..120 的 op 还滞留在异步 persist 队列中（未落库）→ 页面内容永久回退到 100 之前；
  2. **写放大**：即使无任何变更（如只读预览触发的 flush），也会全量 select+update 所有页并批量刷新 `studio_page.update_time`，一次压实 2N 次 DB 往返。
- 修复建议：每房间串行化压实（复用/仿照 persist 的单线程模式：压实任务经房间级队列执行，`compactNow` 等待任务完成序号再回 ack）；快照写改用原子 `ON CONFLICT` upsert 单语句并带 `seq` 条件（`WHERE seq <= EXCLUDED.seq` 才覆盖），防止旧 seq 后写；`writePageContents` 按页对比上轮快照只写脏页。

### G5-7【bug/perf】op 落库失败被吞 ⇒ DB 日志空洞、delta 补发永久失效；异步 persist 队列无界
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:346`（`persistExecutor.execute`）、`:533-548`（`persist`：异常仅 `log.warn`，不重试）、`:486-514`（`loadOpsAfter`：`rows.size() != throughSeq - sinceSeq` 即返回 null → 整快照）、`db/migration/20260920_studio_collab.sql:16-19`（`(project_id, seq)` 与 `(project_id, client_op_id)` 两个唯一索引）。
- 维度：bug（perf 副维度：队列）
- 严重级：P2
- 问题描述：`persist` 单条 INSERT 失败（DB 抖动、`client_op_id` 唯一冲突——同房间若复用旧 id 重发即触发）只会 warn，该 seq 在 op 表中永久缺失。后果：`loadOpsAfter` 连续性校验（`:493-500`）对所有断线重连的客户端一律失败并回退整份快照——功能自愈，但「增量补发」形同虚设，重连高峰期反复全量传输；同时快照与日志的差无法精细对账，只能靠下一次压实掩盖。此外 `persistExecutor` 是 `Executors.newSingleThreadExecutor` 的**无界队列**（`:71-75`），DB 长时间不可用时 op 深拷贝不断堆积，最坏（256KB/op×积压）可致 OOM；`@PreDestroy` 只等 5 秒（`:82-94`），积压超时后被 `shutdownNow` 丢弃。
- 修复建议：持久化带重试与告警分级（如连续失败升高日志级别并记录缺口 seq），或在压实时将对账（缺失 seq 列表）暴露到可观测指标；`client_op_id` 冲突按「已存在即幂等跳过」处理而非吞错误；改用有界队列 + 拒绝策略（丢新不丢旧并告警），或按房间批量 INSERT（每批 ≤50 条）降往返。

### G5-10【bug/perf】flush/压实路径阻塞 WS I/O 线程且无频控
- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/collab/StudioCollabWebSocketHandler.java:81-95`（`flush` 同步 `compactNow` 后等完整 DB 写返回才回 ack）；`StudioCollabApplicationService.java:349-353`（每 200 op 在调用线程同步压实）、`:550-569`（定时压实同样派给 I/O 调用路径）。
- 维度：bug（健壮性/可用性）
- 严重级：P2
- 问题描述：一次 flush 同步执行「快照 upsert + 全项目页 select+update」整串 DB IO（G5-5 已量化为 2N 往返），期间该连接的后续消息全部排队；若 DB 慢或项目页多，房间内该客户端体验直接劣化。且 flush 帧不校验角色、不限制频率，配合 G5-1 的匿名可连接，可周期性触发全项目 DB 写放大形成慢速 DoS。
- 修复建议：压实/写库统一进入房间级串行任务队列执行，`flush` 只提交任务并等待其完成（避免占用容器 WS 线程）；flush 限频（如每客户端 1qps）并与角色绑定（viewer 不允许 flush）。

### G5-14【perf/bug】`loadRoom` 三次查询冗余且 `replayOps` 无界重放
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:430-462`（快照 + `replayOps` + `recent 500` 三查 op 表）、`:465-480`（`replayOps`：`gt(seq)` 全量拉取无 limit）。
- 维度：perf
- 严重级：P3
- 问题描述：`loadRoom` 对 `studio_collab_op` 做了两次重叠查询（`replayOps` 全量区间 + `recent` 倒序 500），后者只用于给 `room.seen` 播种防重；而 `replayOps` 在快照落后较多（压实长期失败、或 G5-5 快照回退后）时会一次性重放数万条 op，每次进房都全量 apply，房间加载时间无上界。
- 修复建议：`seen` 播种直接复用 `replayOps` 已加载的 op，删除第二次查询；`replayOps` 加 limit（超出即直接以快照为准重建房间）；把「快照落后阈值」纳入压实告警。

### G5-15【minimal】`Room.recent` 是只写不读的死代码
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:336-341`（入队+裁剪）、`:690-697`（字段声明、`REPLAY_LIMIT=500`）。
- 维度：minimal（死代码）
- 严重级：P3
- 问题描述：`room.recent`（ArrayDeque）在全仓库只有 `addLast/removeFirst`，没有任何读取方——断线补发走的是 DB `loadOpsAfter`，快照走 `room.pages`。这 500 条深拷贝的 op 常驻内存且仅作为「防呆痕迹」。
- 修复建议：删除 `recent` 队列与相关裁剪逻辑；若计划做「内存补发」，按 G5-3 的串行广播队列配套实现后再说。

### G5-19【minimal/bug】`shareLocks` 与 `room.seen` 无界增长
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:59-60`（两个 Map 字段）、`:173`（`shareLocks.computeIfAbsent` 永不 remove）、`:322-335`（`room.seen.put` 无淘汰）、`:695`（`seen` 声明）。
- 维度：minimal
- 严重级：P3
- 问题描述：`shareLocks` 每项目一个锁对象永久驻留（数量级=项目数，尚可）；`room.seen` 以 clientOpId 为键只增不删，一个长期不释放的房间（长效协作项目常驻内存）其 op 数无限增长，每次 op 还带一条 256KB 上限的深拷贝引用，长期运行内存线性膨胀。
- 修复建议：`room.seen` 改为有界 LRU（或复用 recent 容量淘汰），超过 500 条后允许旧 clientOpId 重新入房时以 DB 连续性为准；`shareLocks` 在房间释放（`releaseRoom`）时一并清理。

### G5-12【bug】`document.patch` 只放行不落库：flush ack「已持久化」的实际语义被削弱
- 位置：`flowengine-studio-domain/src/main/java/org/flowengine/studio/domain/collab/CollabApplier.java:90-96`（`document.patch` 返回 `ok` 但不改内存页）；配合 `StudioCollabApplicationService.java:579-607`（压实只写页对象，快照/`writePageContents` 均不含文档级字段）。
- 维度：bug（持久化一致性）
- 严重级：P3
- 问题描述：`document.patch`（文档级字段，如画布背景）在房间内是「受理即广播」语义，注释（`:87-89`）声明真正落库由发起端 HTTP 保存负责。但若某设备以协作 flush 作为唯一保存路径（flush ack 表达「服务器已持久化」，`StudioCollabWebSocketHandler.java:86-93`），该 op 既不会进入快照压实，也不会被只读的预览路径看见——换端/重开后文档级修改丢失。ack 语义与实际持久化内容不一致，属文档级字段与页级字段持久化口径差异。
- 修复建议：在文档协议层明确「文档级字段不走协作持久化」并在客户端保存流程强制 HTTP 保存兜底；或在快照模型中加入轻量 doc 段（如 `doc` 字段随快照压实），消除两个保存路径的隐藏依赖。

### G5-17【bug】并发首进双 owner、软删成员仍返回角色、guest 冒认成员
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioCollabApplicationService.java:96-119`（`ensureRole` 的 `selectOne`→`selectCount`→`insert` 非原子）、`:125-149`（`openMember` 同）、`:229-248`（`listMembers` 过滤 delFlag 而读取路径不过滤）；`db/migration/20260920_studio_collab.sql:38-39`（唯一索引 `(project_id, user_id)` 不含 del_flag 谓词）。
- 维度：bug（并发/数据一致性）
- 严重级：P3
- 问题描述：两个不同 userId 同时在「空房间首进」窗口读 `count==0` → 各自插入 `owner`（唯一索引不冲突，因为 userId 不同）→ 出现两个 owner。member 行软删后 `openMember`/`ensureRole` 的 `selectOne` 不带 `delFlag` 条件，被删成员仍能拿原角色（当前无删除成员的调用方，属潜在面）。叠加 G5-1，guest 自拟 `clientId` 可精确冒认既有成员（含 owner）身份。
- 修复建议：owner 认领改为原子条件插入（`INSERT ... ON CONFLICT DO NOTHING` 后再查）；读取路径统一带 `del_flag=0`；guest 身份与成员表匹配需在握手阶段做（见 G5-1）。

---

## 二、AI 供应商（密钥/SSE/SSRF/配额）

### G5-6【enterprise/bug】密钥默认硬编码 + 解密失败无故障隔离，单行脏数据可使全租户 AI 接口瘫痪
- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/infrastructure/ai/StudioAiSecretEncryptor.java:33`（`@Value("${studio.ai.encrypt.key:StudioAi@2026Key}")` 内置默认密钥）、`:58-77`（解密失败抛 `IllegalStateException`）；`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/AiProviderConfigRepositoryImpl.java:265-278`（`toConfig` 中 `secretEncryptor.decrypt`，无 try/catch 降级）、`:99-119`（`findAll` 遍历 `toConfig`，任一行抛错整体失败）。
- 维度：enterprise（bug 副维度：健壮性）
- 严重级：P1
- 问题描述：两点：
  1. 默认密钥写在源码里，未覆盖环境变量时所有租户密文都用同一静态密钥——拿到代码/配置即等于拿到全部 API Key 的「准明文」（虽为 AES-GCM，但密钥已知时密文可解）；注释（`:18-20`）虽要求生产注入，但不 fail-fast，静默以默认值运行的风险真实存在；
  2. `toConfig` 对每一行无差异地解密；一旦某行密文损坏或密钥轮换后残留下旧密文（GCM 也解不开），`findAll` 遍历即抛异常 → `/models`、`/providers`、`/generate`、`/test` 全部 500，且 `listManageable` 被 `updateProvider` 复用（`StudioAiController.java:111-114`），连「改配置」都做不了；错误无行级上下文（`StudioAiProvider.java` 的 id 未入日志）。
- 修复建议：生产环境（或允许匿名访问时）检测到仍在使用默认密钥则启动告警/拒绝启动（`--spring.profiles` 区分）；`toConfig` 捕获解密异常，按行降级（跳过该行或标记 `apiKeyConfigured=false` 并告警），保证单行损坏不影响其余配置；密钥轮换提供带旧密钥重加密的迁移脚本。

### G5-8【enterprise】SSRF 防护存在 DNS rebinding 与网段覆盖缺口
- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/infrastructure/ai/AiHttpSupport.java:76-128`（`assertPublicEndpoint`）；调用点 `OpenAiCompatibleAiProvider.java:72-83`、`AnthropicAiProvider.java:76`。
- 维度：enterprise
- 严重级：P2
- 问题描述：`assertPublicEndpoint` 在 `normalizeBaseUrl`（请求发起前）用 `InetAddress.getAllByName` 做一次校验，但实际连接（`HttpClient.send`）会再次解析域名——存在 TOCTOU/DNS rebinding 窗口：攻击者先让域名解析到公网 IP 通过校验，随后切换为内网 IP，服务端即访问内网并可能把响应带回（虽然 `testConnection` 已不回显内容，但 `generate` 的文本结果会流回客户端）。此外校验覆盖面不全：未阻断 IPv6 ULA（`fc00::/7`，`isSiteLocalAddress()` 在 IPv6 上不识别 ULA）与 100.64.0.0/10 CGNAT 段；域名解析失败时直接放行（`:101-110`），依赖「解析不了就访问不到内网」的假设在 DNS 服务器可控的内网环境不成立；`STUDIO_AI_ALLOW_PRIVATE_HOSTS` 开关打开后为全局放行（`:111`），无法按域名白名单细化。
- 修复建议：出站统一走受限 HttpClient（系统属性/JVM 代理限制或自定义 `SocketFactory` 在 connect 前对已解析 IP 复核）；补 `fc00::/7`、`100.64.0.0/10` 判断；解析失败改为拒绝；白名单环境改为「域名前缀白名单」而非全放。

### G5-9【bug/perf】SSE 客户端断开/超时后上游调用不取消，线程与 token 空耗最多 320 秒
- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioAiController.java:61-86`（`new SseEmitter(320_000L)`、`onTimeout(emitter::complete)` 只收尾 emitter）、`:150-156`（`send` 失败转异常，但上游流不会因此中断）；`OpenAiCompatibleAiProvider.java:83`（同步阻塞 `CLIENT.send` + 逐行读流）。
- 维度：perf（bug 副维度：资源泄漏）
- 严重级：P2
- 问题描述：客户端断开或 320s 超时时只 `complete` emitter，`AI_EXECUTOR` 线程上的 `provider.stream` 没有任何取消信号，仍会同步跑完上游调用（最长 `timeoutSeconds`=300s）——每次空转占用 1 个线程 + 上游 token 配额；并发断开多个连接即批量空耗。`SseEmitter` 也没有注册 `onCompletion/onError` 来联动取消。
- 修复建议：为 stream 引入取消令牌（`HttpRequest` 无法中途 abort 时，可注册 `emitter.onError/onCompletion` 置标志、在逐行读流循环里检查并抛出中断异常；`InterruptedException` 路径 provider 已正确处理，`OpenAiCompatibleAiProvider.java:126-128`）；并将 emitter 超时与 provider 超时设置对齐。

### G5-4【enterprise】AI 供应商 CRUD 无任何权限/角色控制（租户级管理操作对普通用户开放）
- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioAiController.java:96-148`（create/update/delete/enable/test 全部仅凭登录态）；`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/AiProviderConfigRepositoryImpl.java:141-234`（落库/删除/启停）。
- 维度：enterprise
- 严重级：P1
- 问题描述：整个控制器没有任何 `@SaCheckPermission`/角色注解（已 grep 确认 studio-api 全模块无方法级权限注解），任一同租户登录用户可：增删改租户级 AI 配置、更换 baseUrl、启停模型、`/test` 触发真实出站调用（消耗租户额度）；接口也没有 owner 校验——`updateProvider` 的 `toConfig` 中 `baseUrl` 为空时置空串（`AiProviderConfig` 构造不校验 baseUrl，`AiProviderConfig.java:24-39`），停用后 `findEnabled` 会整体过滤，动作影响租户全量用户。
- 修复建议：AI 配置管理收敛为管理员/项目 owner 权限（复用 `StudioMember` 或路由到系统管理角色），普通用户只允许 `/models` 与 `/generate`；`/test` 加频控（见 G5-18）。

### G5-11【enterprise】上游错误体未脱敏透传，密钥可能进入日志与 SSE 消息
- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/infrastructure/ai/OpenAiCompatibleAiProvider.java:84-87`（`errBody` 仅 `truncate(180)`，未过 `sanitizeMessage`）；`StudioAiController.java:210-216`（`safeMessage` 仅 240 字符截断，不再脱敏）。
- 维度：enterprise
- 严重级：P2
- 问题描述：代码库其它位置对错误消息统一走 `sanitizeMessage`（`AiHttpSupport.java:33-43` 会抹掉 Authorization/x-api-key/sk- 形式密钥），唯独上游错误体拼接时只截断不脱敏（`:86`）。若网关/兼容服务在错误响应中回显请求头（部分 Ollama、代理类网关会 echo Authorization），密钥将随 `AiProviderException` 进入 warn 日志、以及 SSE `error` 事件返回给客户端。属于「有脱敏工具而未用」的遗漏。
- 修复建议：`:86` 改用 `AiHttpSupport.sanitizeMessage(errBody)` 后再拼接；`StudioAiController.safeMessage` 同样统一先 `sanitizeMessage` 再截断。

### G5-18【perf/enterprise】AI 执行线程无界、测试连接不占并发槽、并发计数仅单实例有效
- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioAiController.java:48-52`（`Executors.newCachedThreadPool` 无界）、`:145-148`（`testProvider` 不做槽位检查）；`flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/StudioAiApplicationService.java:80-102`（`testConnection` 直接 `provider.stream`，绕过 `acquireSlot`）、`:359-379`（`concurrentByUser` 为进程内 ConcurrentHashMap）。
- 维度：perf（enterprise 副维度：配额真实性）
- 严重级：P3
- 问题描述：每次 SSE 生成占用一个线程持续到上游流结束（最长 300s），线程池无界 → 高并发或恶意刷请求时线程数无上限；`testConnection` 不占并发槽，同一用户可无限并发发起真实出站探测（除消耗租户额度外还放大 SSRF 探测面）；`maxConcurrent` 槽位只在单实例内存中计数，多实例部署时为各实例分别计，租户额度约束失效。
- 修复建议：线程池改有界（任务多时拒绝并回 429）；`testConnection` 复用 `acquireSlot`（额外限频）；`maxConcurrent` 计数迁 Redis 或文档明确为单实例约束。

### G5-16【minimal】`AiProvider.generate` + `AiTextResult` 为无调用方的死抽象
- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/infrastructure/ai/OpenAiCompatibleAiProvider.java:49-58`（`generate` 实现，返回 `AiTextResult(text, null, null)`）；`AnthropicAiProvider.java`（同构实现）；`studio-application` 侧全部走 `provider.stream`（`StudioAiApplicationService.java:90,123`），`AiTextResult` 的 token 统计字段恒为 null。
- 维度：minimal（死代码/多余抽象）
- 严重级：P3
- 问题描述：`AiProvider.generate` 在应用层没有任何调用方（grep 确认仅 `testConnection` 与 `generateStreaming` 使用 `stream` 并在各自侧聚合文本），`AiTextResult` 的 `inputTokens/outputTokens` 两个字段无人填充也无人消费——接口与实体为「未来用」预留，但既增大领域模型表面积，也容易让后续开发者误接入非流式路径。
- 修复建议：删除 `generate` 与 `AiTextResult`（或保留但标注 @Deprecated + 单测兜底）；如需 token 统计，在 `stream` 的解析循环里补齐字段比再造同步接口更直接。

### G5-20【enterprise/minimal】AI 配置乐观锁失效（revision 只写不判）
- 位置：`flowengine-studio-infrastructure/src/main/java/org/flowengine/studio/domain/repository/impl/AiProviderConfigRepositoryImpl.java:178-199`（`save` 更新：`.set(revision, existing.revision+1)`，但 WHERE 只有 id/tenant/del_flag，无 `eq(revision)`）；`flowengine-studio-domain/src/main/java/org/flowengine/studio/domain/model/entity/StudioAiProvider.java:60`（`revision` 无 `@Version` 注解）；已确认 studio-domain 全模块无任何 `@Version`（全局 `OptimisticLockerInnerInterceptor` 存在，`flowengine-common-mybatis/.../MybatisPlusConfig.java:259-260`，但对无 `@Version` 实体与手工 `LambdaUpdateWrapper` 不生效）。
- 维度：enterprise（minimal 副维度：误导性实现）
- 严重级：P3
- 问题描述：revision 每次更新 +1 但 WHERE 不带版本条件，两个并发编辑各自基于旧值合并后再写，last-write-wins，字段级互相覆盖；revision 列因此只具备「审计痕迹」语义，却被注释与命名包装成乐观锁，属误导性设计。
- 修复建议：给 `revision` 加 `@Version` 并改用实体级 `updateById`（让拦截器生成带版本的 SQL）；或显式在 WHERE 加 `eq(revision, existing.revision)` 并处理 `rows==0` 为版本冲突 409。

---

## 三、偏好与视口持久化

### G5-2【enterprise/bug】项目偏好与视口接口无项目归属校验（水平越权 + 任意项目写入）
- 位置：`flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioPreferenceController.java:49-70`（`/studio/preference/project/{projectId}` GET/POST 只验登录）；`flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioViewSessionController.java:32-66`（`/studio/view-session/{projectId}/{pageId}` GET/PUT 同）；service 层无成员校验：`StudioPreferenceApplicationService.java:112-151`、`StudioViewSessionApplicationService.java:40-86`（两处都只取 `LoginHelper.getUserId()`）。
- 维度：enterprise（数据隔离）
- 严重级：P1
- 问题描述：项目偏好是「该项目所有协作者共享」的配置（SQL 注释即声明，`20260930_studio_preference_and_view_session.sql:42`），登录用户可对任意项目 ID 读写：读=获取该项目工作区设置（网格、断点、主题等），写=污染/破坏任意项目协作配置；视口越权影响相对小（读侧按当前 userId 隔离，写侧可向不属于自己的项目写入视口行），但同样缺失归属校验。此两接口不在鉴权排除清单（走全局登录），故最小修复面 = Service 层补成员校验即可；与 G5-1 的匿名面是两条独立问题。
- 修复建议：在 `StudioPreferenceApplicationService`/`StudioViewSessionApplicationService` 的项目读写路径注入「项目归属校验」（复用 collab 的 member 表或项目 owner 表：非 owner/成员拒绝）；若项目为组织内共享产品，最低限度也应校验项目存在性与租户归属（项目 → 租户映射），阻断跨租户 ID 遍历。

### G5-13【bug】缓存失效修复彻底性复核：主时序已修复，残余标准 cache-aside 竞态与多实例缺口仍在
- 位置：`flowengine-studio-application/src/main/java/org/flowengine/studio/application/StudioPreferenceApplicationService.java:98-99,108,150`（调用点）、`:246-264`（`evictCacheAfterCommit` afterCommit 回调，20261001 修复已落地且正确注册在事务监听器中）、`:34-38`（注释明确多实例 TTL 权衡）。
- 维度：bug（缓存一致性）
- 严重级：P2
- 问题描述：本次「事务后失效」修复是彻底的——`batchSaveUserPreferences`/`batchSaveProjectPreferences` 都在 `@Transactional` 方法内注册 afterCommit，`deleteUserPreference` 非事务时同步失效，行为正确，主竞态（T1 提交前删缓存 → T2 miss 回填旧值 → T1 提交后长期脏读）已消除。残余两个缺口：**(a)** 标准 cache-aside 竞态：T2 在 T1 提交前读库旧值、T1 afterCommit 失效后 T2 才写回缓存（TTL 1h）——窗口小于 (a) 原问题但仍存在，需双删（提交前失效 + afterCommit 再失效）或写穿短 TTL；**(b)** 多实例部署时只清本实例缓存，其它实例靠 TTL 过期（注释已声明为已知取舍，但 1h 的脏读窗口对「多人协作共享项目偏好」场景是可见缺陷）。
- 修复建议：保留现有 afterCommit 修复不动，追加「提交前先失效一次」的双删；或把失效事件改为 Redis 广播（Pub/Sub 删除键）；文档 35 的「多实例升级路径」建议提前到项目有第二个实例之前落地。

---

## 四、维度汇总与统计

| 维度 | 发现编号（按主维度） | 数量 |
|---|---|---|
| bug | G5-3,G5-7,G5-9,G5-10,G5-12,G5-13,G5-17 | 7 |
| perf | G5-5,G5-14,G5-18 | 3 |
| minimal | G5-15,G5-16,G5-19 | 3 |
| enterprise | G5-1,G5-2,G5-4,G5-6,G5-8,G5-11,G5-20 | 7 |

（单条发现可多维度标注，上表按主维度计数，合计 20。）

- 严重级分布：P0 ×1（G5-1）、P1 ×5（G5-2、G5-3、G5-4、G5-5、G5-6）、P2 ×6（G5-7、G5-8、G5-9、G5-10、G5-11、G5-13）、P3 ×8（G5-12、G5-14、G5-15、G5-16、G5-17、G5-18、G5-19、G5-20）。
- 明确未发现问题维度：无（四个维度均有发现）。
- 特别说明：偏好缓存「事务后失效」修复（`StudioPreferenceApplicationService.java:246-264`）经复核为彻底修复且无回归，主路径无需再动；残余问题仅为上述 G5-13 的标准竞态与多实例取舍。