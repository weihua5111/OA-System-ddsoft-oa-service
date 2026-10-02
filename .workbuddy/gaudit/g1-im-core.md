# G1 IM 消息核心链路审计发现

- 审计对象：oa-service（D:\dev\oa-service）IM 模块「消息核心链路」35 个指定文件（另追加审查 5 个链路相关文件，见文末说明）
- 审计方式：只读代码审计，未修改任何文件
- 审计维度：bug（正确性/健壮性）、perf（性能）、minimal（极简性）、enterprise（企业级）
- 严重级：P0 阻断 / P1 高 / P2 中 / P3 低

## 路径偏差说明

用户指定路径 `flowengine-im-infrastructure/src/main/java/org/flowengine/infrastructure/im/{config,service}/` 下的 3 个文件（ImIdempotencyService、ImIdempotentService、ImMessageConsumer）**在 `flowengine-im-infrastructure` 模块中不存在**；实际位置为：

- `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImIdempotencyService.java`
- `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/service/ImIdempotentService.java`
- `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/service/ImMessageConsumer.java`

本报告所有引用均按真实路径标注；其余文件与用户映射规则一致。

---

## P1（高）

### G1-1 bug | P1 — 审计日志 @Async 自调用失效：审计写库异常反向拖垮发消息主流程

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageAuditLogService.java:37-38, 79, 102, 125, 151`

**问题**：`logMessageOperation` 标注 `@Async("imPushExecutor")`，但 `logMessageSend`（L79）/`logMessageWithdraw`（L102）/`logMessageRead`（L125, L151）在同类内直接 `this.logMessageOperation(...)` 调用。`@Async` 需经 Spring 代理生效，同类自调用跳过代理，异步完全失效。后果有二：
1. 审计日志变成同步 DB 插入，且在 `sendMessage` 事务内执行（`ImMessageApplicationServiceImpl.java:287`）——审计表 insert 异常会冒泡到 `sendMessage` catch（`ImMessageApplicationServiceImpl.java:305-314`）→ **审计日志失败导致消息发送整体回滚**，主业务被附属功能反向阻断；
2. 每次发送多一次同步 DB 往返，放大 HTTP 耗时。

**修复建议**：抽取独立 `AuditLogWriter` Bean（或自注入代理）承载 `@Async` 方法；审计方法内部 catch 全部异常仅 `log.error`，绝不向上抛出；审计写库用 `REQUIRES_NEW` 独立事务并丢到事务提交后（afterCommit）执行，与主事务完全解耦。

---

### G1-2 bug | P1 — 发消息幂等竞态：并发重发在对手事务未提交时被误判为「重复请求」直接抛错

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageApplicationServiceImpl.java:178-193`

**问题**：请求 B 与请求 A 携带同一 `clientMsgId` 并发到达：B 的 `tryAcquire` SETNX 失败（A 已持有键）→ 走幂等返回分支 `findByClientMsgId`（L180）→ **A 的事务尚未提交，DB 查不到** → L193 抛 `IllegalStateException("重复的消息请求")`。有效请求在毫秒级并发窗口内被硬拒绝（客户端看到失败，重试后又因 A 已提交而幂等返回——行为抖动）。同时「L191 幂等补推返回」与「L193 抛错」两条路径对同样的事实给出相反结果，语义不自洽。

**修复建议**：`tryAcquire=false` 时不立即判定，短自旋/重查（如 300-500ms 内多次 `findByClientMsgId`）直到拿到对手事务结果再决策；或彻底交给 DB UNIQUE 兜底——直接插入、捕获 `DuplicateKeyException` 后查已有消息幂等返回（唯一索引已存在，见 G1-11）。

---

### G1-3 bug | P1 — 消息状态机写入非原子：并发 ACK 下状态可乱序，Latest 状态错位

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageStateServiceImpl.java:86-104, 175-190`

**问题**：`recordState` 先 `canTransition`（内部 `getLatestState` → `selectLatestByMsgId`，L86/L180）校验前置状态，再 `mapper.insert`（L104）——**先查后插无锁无版本**。多实例并发下，DELIVERED 与 READ 两个 ACK 同时通过校验并写入 `im_message_state`，最终「最新状态」由 `state_time`/插入顺序决定：若 READ 先落库、DELIVERED 后落库，最新状态回退为 DELIVERED，已读消息显示为「未读/未达」；同一设备多端 SENT 并发同理。`canTransition` 的「最新状态」判断在多写者下不可靠。

**修复建议**：状态机收敛为单行权威状态 + 条件更新（`UPDATE im_message_state SET state=?, state_time=? WHERE msg_id=? AND state=前置状态` 影响行数为 0 即回退），或用 Redis Lua 脚本原子完成「读当前状态 → 校验转换 → 覆写」，状态历史作为旁路追加；设备维度状态（device_id+msg_id 唯一）与全局最新状态（msg_id 单行）分开建模。

---

### G1-4 bug | P1 — 已读回执读改写竞态：群聊多人同时已读同一消息时已读用户互相覆盖丢失

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageReadReceiptServiceImpl.java:61-132, 135-215`

**问题**：已读用户列表以 JSON 数组整体存取（`read_user_ids` 列，L107/L189），更新模式为 `findById → parseReadUserIds → add → formatReadUserIds → update`（L84-112）。分布式锁 key 为 `msgId:userId`（L61）——**每个用户一把独立的锁，群聊中两人同时已读同一消息互不互斥**，各自读-改-写全量覆盖：后提交者覆盖先提交者，`readCount`（L108/L190 取 `readUserIds.size()`）随之偏小。`markAsRead` 与 `batchMarkAsRead`（无锁）均存在。该竞态在群消息 ACK 风暴场景高频发生。

**修复建议**：a) 已读用户集合改存 Redis SET（`SADD` 原子去重）+ 定期/异步把 size 与已读名单回写 DB；或 b) DB 拆独立已读表 `im_message_read(user_id, msg_id)` 唯一键，`INSERT ... ON CONFLICT DO NOTHING` 后 `COUNT`；或 c) 至少对消息级加锁+乐观版本号条件更新。

---

### G1-5 bug | P1 — 离线补发先出队后推送：推送失败即永久丢消息

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageEndpointServiceImpl.java:86-109`（配合 `ImOfflineQueueServiceImpl.java:67`）

**问题**：`replayFromRedisQueue` 先 `offlineMessageService.drainQueue(userId)`（内部 `LPOP` 逐条出队，见 `ImOfflineQueueServiceImpl.java:67`），再逐条 `pushToUser`；推送失败仅 `log.error`（L104-107），**不重新入队**。消息已从 Redis List 弹出、又未被放回 → 补发失败的消息永久丢失。离线补发承诺的是「至少一次投递」，当前实现是「至多一次」。Stream 路径（L112-151）与内存路径（L154-183）同样为 push 成功后删除，是正确语义，唯独主路径（Redis List）错了。

**修复建议**：改为「读快照 + 确认删除」语义：`LRANGE` 读 → 推送成功后 `LREM`/`LPOP` 单条确认；或引入 Redis Stream consumer group（`XREADGROUP` + `XACK`，失败不 ACK 自动重投）；push 失败必须显式重新 `RPUSH`。

---

### G1-6 bug/perf | P1 — 会话序列号取号降级非原子：Redis 故障期间同会话并发会撞唯一索引丢消息

**位置**：`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/ImMessageRepositoryImpl.java:329-391`

**问题**：主路径 Redis `INCR`（L336，原子正确）；但降级 `nextSeqFromDb` = `SELECT MAX(conversation_seq)+1`（L388-391，注释自认「非绝对原子」）。Redis 故障/超时时，同会话两个并发发送都拿到相同 seq → 落库撞 `uk_im_message_session_seq (session_id, conversation_seq)` 唯一索引（`db/migration/add_conversation_sequence.sql:15`）→ 第二个消息 insert 抛异常 → 消息发送失败回滚（可用性下降，且用户重试语义依赖幂等）。`seedConversationSeqIfNeeded`（L348-385）init 路径依赖 10s 分布式锁+轮询（最多 20×25ms），路径复杂且对 Redis 半故障不健壮；`INCR` 所得 key 无 TTL（L336 后未 expire）。

**修复建议**：降级路径同样走 DB 原子取号（如独立 `im_conversation_seq(session_id, seq)` 行 + `UPDATE ... RETURNING seq`，或 PG 序列）；Redis 恢复后以 DB 为准 re-seed；`INCR` key 设长 TTL（如 30 天）防止永久驻留。

---

### G1-7 minimal/enterprise | P1 — 可靠性服务「宣称的重试/ACK 超时/6 级降级」一半未实现、一半未接入

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageReliabilityService.java:155-165, 188-271, 512-527`

**问题**：
- 类注释声明「严格降级链 WebTransport → WebSocket → SSE → MQTT → Long-Polling → 离线推送」（L25），但降级链主入口 `sendReliableMessage`（L189）**全仓库无调用方**——发信主链路实际走 `ImMessageApplicationServiceImpl` 的 `pushService.pushWithFallbackAsync`，L219-307 的降级链、L445 轮询入队等核心逻辑当前全部是死代码；
- `getMaxRetryCount`（L512-518）/`calculateRetryDelay`（L525-527）**无任何调用方**，「按优先级最多重试 10/5/3/1 次 + 指数退避」从未执行；
- `ACK_TIMEOUT_MS=30000`（L165）**无任何超时扫描任务**，`handleAck` 只是立即处理，送达后无人检查 30 秒未回执并重发——「回执超时重试」功能不存在。
- 后果：对外暴露的能力声明（统计接口 `getReliabilityStats` L648-657 还把这些参数当真实能力上报）与实现不符，属于企业级认知/可观测性失真。

**修复建议**：二选一，不要维持现状——要么把 `sendReliableMessage` 接入发信主链路并补齐「ACK 超时扫描重试」（定时任务 + Redis ZSet 到期集合）、要么删除未落地的降级链与重试常量，仅保留真正使用的 `handleAck/getMessageStatus/pushOfflineMessages`。

---

### G1-8 bug | P1 — 离线队列 drain（无锁 LPOP）与 remove（加锁快照重建）并发互踩：重复/乱序投递

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImOfflineQueueServiceImpl.java:58-82`（drain）、`85-141`（remove）

**问题**：`drain()` 不加锁直接循环 `leftPop`（L67）；`remove()` 加锁后 `LRANGE(0,-1)` 快照 → `DELETE key` → 逐条 `RPUSH` 重建（L98-125）。锁只防 remove 之间并发，**防不住 remove vs drain**：drain 弹出消息的间隙，remove 拿到快照（含已被弹出的消息）重建队列 → 已弹出的消息被重新放回 → 客户端再次收到（重复投递）；反向：remove 重建期间 drain 继续 LPOP，可能把重建过程的消息弹出后 remove 又追加 → 顺序错乱。注释称「避免 drain 并发窗口丢入队消息」实际并未消除窗口。

**修复建议**：drain 与 remove 统一持同一把锁；或改用 Lua 脚本原子完成「读+删指定 msgId」；或队列改用 ZSet（`ZRANGEBYSCORE`+`ZREM` 原子单条）。

---

## P2（中）

### G1-9 bug | P2 — 撤回链路：锁删除不校验持有者 + 锁在事务提交前释放 + 权限仅发送者可撤

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageWithdrawServiceImpl.java:56-133`

**问题**：
1. `finally` 无条件 `stringRedisTemplate.delete(lockKey)`（L128），不校验 value 是否本线程持有：锁 TTL 10s 超时被后续请求接管后，前线程 finally 会误删新持有者的锁 → 双重撤回；
2. 锁在方法内 finally 释放，**早于 `@Transactional` 提交**：事务未提交另一请求即可进入，读到撤回前旧状态（`canWithdraw`/`isWithdrawn` 各自再查库 L166/L255）→ 可能并发写入撤回状态覆盖；
3. 撤回权限仅允许发送者（`hasWithdrawPermission` L194-217，含 `// TODO 管理员` L213）：群主/管理员无法撤回违规消息，与常见 IM 能力缺口；
4. `getWithdrawWindow` 用 `message.getRecallDays()`（L240）作为秒数，字段名 recall_days 语义如为「天」则单位错配（窗口放大 86400 倍）。
5. 附带：撤回窗口、权限、是否已撤回共 3 次 `findById`（L91/L166/L200/L255 散布），锁内后可合并为一次取数。

**修复建议**：锁删除走 Lua「GET 校验 token → DELETE」；释放动作移到 `TransactionSynchronization.afterCompletion`；补充管理员/群主权限分支；统一 `recall_days` 单位约定并在 DTO 层换算；锁内单次取数复用。

---

### G1-10 bug | P2 — deliver 去重非原子：并发 deliver 同一 msgId 双推送

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageDeliveryServiceImpl.java:26-31`

**问题**：`deliver` 先 `isProcessed`（Redis GET，L26）再 `markProcessed`（SET，L30）— 两步分离。两个线程对同一 msgId 同时通过判空检查 → 双次 `dispatch`（重复实时推送）。该服务是 Endpoint 补发/投递路径（`ImMessageEndpointServiceImpl.sendAndDeliver` L59-63），重复推送直接到客户端。

**修复建议**：改为 `SETNX` 原子占用（`setIfAbsent`），失败即返回；多实例语义一致。

---

### G1-11 minimal | P2 — 幂等 fail-open 依赖 DB UNIQUE 兜底成立，但并发窗口反馈失真（报「发送失败」而非「重复」）

**位置**：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImIdempotencyService.java:41-63` + `ImMessageApplicationServiceImpl.java:178-193`

**问题**：Redis 异常时 `tryAcquire` fail-open 返回 true（L58-62），注解声称依赖 DB UNIQUE 兜底——该索引真实存在（`db/migration/20260912_im_seq_and_unique.sql:38-41`，`uk_im_message_client_msg_id` 部分唯一索引），**兜底成立**；但兜底的副作用未处理：并发第二个请求 `findByClientMsgId`（L180/L197）查不到未提交数据 → insert 撞唯一索引抛 `DuplicateKeyException` → 用户收到 500/「发送失败」而非幂等「已发送」响应，且发送失败前 `release`（L309-310）已把 key 删掉，第三方重试需重新走全流程。

**修复建议**：catch `DuplicateKeyException`/`DataIntegrityViolationException` 后走「查已有消息 → 幂等返回」分支；建议幂等键 TTL 与 DB 记录生命周期对齐（如 24h），避免 5min 后客户端重放产生新消息。

---

### G1-12 perf | P2 — 已读回执清理：一次性全表装载 + 逐条 UPDATE

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageReadReceiptServiceImpl.java:324-355`

**问题**：`cleanupOldReadReceipts` 调 `findBeforeTime`（无 limit）拉取 cutoff 前全部消息 → for 循环逐条 `update`（L337-344）。数据量大时一次性把海量 `ImMessage` 装载进内存（并解析 `read_user_ids`），再 N 条单行 UPDATE，每轮全量扫描，DB 长时间高负载；无分批、无低峰调度约定。

**修复建议**：单条 SQL 条件更新（`UPDATE im_message SET read_user_ids=NULL, read_count=0, last_read_time=NULL WHERE create_time < ?`，分批 LIMIT 循环至影响行=0）；或分页游标批量；与 `ImMessageStateServiceImpl.cleanupOldStates`（L245-261）的统一清理调度合并（两处「旧数据清理」重复实现）。

---

### G1-13 bug/perf | P2 — 聊天记录缓存命中不按 limit 截断、不按游标过滤

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageApplicationServiceImpl.java:659-698`

**问题**：缓存存的是「最近 N 条快照」（`cacheChatHistory` L695，默认 50 条）。缓存命中分支（L659-684）对「无游标请求」直接返回 `filtered`，**不按本次 limit 截断**：客户端请求 20 条返回 50 条（超量数据、接口语义违约）；且 300s TTL 快照在窗口内收到新消息时依赖发送路径双向失效（L279）保一致，撤回/群成员变更等路径若遗漏则返回陈旧快照。`after` 方向绕过缓存（L637-646，注释正确），但 `before` 方向语义不完整。

**修复建议**：命中缓存后按 `l` 截断；或缓存键粒度包含 limit 与游标；或在缓存存「最近页」之外对游标请求直接查库并合并补录。

---

### G1-14 enterprise | P2 — 历史消息查询每次调用打 INFO 级日志（生产噪音）

**位置**：`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/ImMessageRepositoryImpl.java:113, 125`

**问题**：`findHistory`（L113）/`findHistoryAfter`（L125）每条查询都打 `log.info`，携带完整参数（userId/sessionId/beforeMsgId/limit/count）。聊天历史是高频读接口（翻页、缺口补拉），每页一次 INFO 日志，生产环境日志量随消息流线性膨胀，且含会话维度信息，属于应降级为 debug 的明细追踪。

**修复建议**：降为 `log.debug`，或按比例采样（如 1%）；保留慢查询单独告警。

---

### G1-15 bug | P2 — Stream 消费链路（当前未激活）：fromUserId 强转无兜底 / contentType 默认成图片 / 失败已 ACK 再入重试队列

**位置**：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/service/ImMessageConsumer.java:457-484, 489-510`

**前置说明**：`ImMessageConsumer` 与 `ImMessageRetryService` 均受 `@ConditionalOnProperty(flowengine.im.stream-enabled=true)` 控制（`ImMessageConsumer.java:73`、`ImMessageRetryService.java:34`），而项目当前 Redis 为 3.2.10 不支持 Stream（`ImMessageRetryService.java:31-32` 注释自述保持 `stream-enabled=false`）→ **本链路当前未激活**，以下问题在启用后生效，宜在启用前修正：
1. `Long.parseLong(fromUserId)`（L468）无兜底：header 非数字 → 抛 `NumberFormatException` → 整条消息走失败处理 → 重试 5 次进 DLQ（可接受但可避免），应解析失败时占位/跳过而非整体失败；
2. `headers.getOrDefault("contentType", "1")`（L462）默认值为 `1`（IMAGE）：producer 漏写 header 时文本消息被当图片推送渲染；
3. 失败处理（L502-510）：`addToRetryQueue` 后**无条件 `acknowledgeMessages`**（L510）——若重试队列写入失败（L506）且 `moveToDeadLetterQueue` 自带 catch 吞错（L335-338），Stream 消息已 ACK 而两条兜底路径都未落 → 消息实际丢失（至少一次投递语义破缺）；应先确认重试/DLQ 落盘再 ACK。

**修复建议**：parseLong 加 try/catch；默认 contentType 改 `"0"`(TEXT) 或强制 producer 必填；「重试入队失败」时不 ACK，留给 PEL 未确认重投（`XACK` 语义后置）。

---

### G1-16 bug | P2 — 可靠性降级链（死代码路径）自身缺陷：userAgent 硬编码 + pollOnly 双写

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageReliabilityService.java:222-224, 245-256, 271`

**问题**（当前随 G1-7 处于未接入状态，接入即生效）：
1. `String userAgent = "default"`（L222，注释自认「实际应该从请求头获取」）→ `browserDetector.detectProtocolSupport("default")` 恒返回默认能力集，浏览器探测与降级链路由（WebTransport/WebSocket/SSE）形同虚设，所有用户走同一能力分支；
2. `pollOnly` 逻辑（L245-256）：LONG_POLLING 通道成功入队后 `delivered` 仍为 false（L245-249）→ 循环结束进入 `if (!delivered) handleOfflineMessage(message)`（L271）→ **同一消息同时进入 polling 待拉队列与离线 List**，双份投递（客户端需自行去重）。

**修复建议**：userAgent/能力探测参数从请求上下文（`RequestContextHolder`）或调用方传入；pollOnly 成功分支将 `delivered` 置 true 并跳过离线落队；补充该路径单测（现有 `ImTransportPollOwnershipTest` 未覆盖此分支）。

---

### G1-17 perf | P2 — 可靠性消息缓存无上限无 TTL，长期运行内存膨胀

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageReliabilityService.java:180, 496-502`

**问题**：`messageCache = new ConcurrentHashMap<>()`（L180），`persistMessage` 恒 `messageCache.put(messageId, message)`（L502），无 remove/过期清理。`ReliableMessage` 携带 content、attemptedChannels 等字段驻留堆内存。当前因 `sendReliableMessage` 未接入（G1-7）暂不增长，一旦接入降级链，长期运行必然无限膨胀（stats 接口 L650 只上报 size 无治理）。

**修复建议**：换 Caffeine（`expireAfterWrite(1h)`/最大容量 + 淘汰监听）；Redis 为权威存储，内存仅做热点短缓存。

---

### G1-18 enterprise | P2 — 幂等命中分支无条件「补推」，客户端超时重发会收到重复实时推送

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageApplicationServiceImpl.java:184-191, 206-213`

**问题**：两条「消息已存在 → 幂等返回」路径都无条件执行 `doAsyncPushAfterCommit(...)`（L184-191 与 L206-213，后者含 forgot 释放 L202）。客户端因推送超时重发同一 `clientMsgId`（高频场景）→ 服务端不重复落库（正确），但**每次重发都再次触发实时推送** → 接收方收到同一消息多条推送。推送侧无幂等键。

**修复建议**：幂等命中分支只返回已有 DTO，不补推；若确需补推（对端断线补偿），补推动作加推送幂等键（msgId+推送通道唯一）并在推送服务去重。

---

### G1-19 enterprise | P2 — ACK 双入口状态语义不一致：`ack()` 吃 "delivered/read"，`processAck()` 吃枚举，传错静默丢弃

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageStateServiceImpl.java:282-306, 309-350`

**问题**：两个对外入口并存且状态格式不同：
- `ImMessageStateController.ack`（`ImMessageStateController.java:38`）→ `ack()`：匹配 `"delivered"`/`"read"`（L293-296），**其他值（如 "SENT"）静默忽略**（L297-299）无任何反馈指标；
- `ImMessageOperationController`（L45）→ `processAck()`：`MessageState.valueOf(status)` 要求 `"SENT"/"DELIVERED"/"READ"` 大写枚举（L325），非法值 return false（L327-328）。
同一「消息状态协议」两种文法，客户端换端/换协议格式传错即漏记状态（送达率/已读率数据静默缺失），且没有任何告警可观测。

**修复建议**：统一为单一解析函数（枚举 + "delivered"/"read" 别名归一），非法值返回明确错误码并打 warn+计数器；对外只暴露一个 ACK 端点。

---

## P3（低）

### G1-20 bug | P3 — 读游标首写并发：UPDATE 0 行后双 insert 撞唯一键

**位置**：`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/ImConversationReadCursorRepositoryImpl.java:34-46`（配合 `ImConversationReadCursorMapper.java:26`）

**问题**：`updateCursor` 先 UPDATE（影响 0 行）→ `create` 兜底 insert。同会话首次标记已读并发时，两个请求都 UPDATE 0 行 → 双 insert；`im_conversation_read_cursor` 若为用户粒度唯一约束则第二个 insert 抛异常（失败），若无唯一约束则产生重复行（后续读游标错乱）。另 `countUnreadMessages`（`ImConversationReadCursorMapper.java:33`）用相关子查询，无游标用户退化为对全会话消息范围计数。

**修复建议**：改用 PG `INSERT ... ON CONFLICT (user_id, session_id) DO UPDATE SET ...` 一条语句完成；并确认/补充该表 `(user_id, session_id)` 唯一索引。

---

### G1-21 minimal | P3 — 状态/查询一批「无人调用」的胶囊 API：死代码积累

**位置**：`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/ImMessageStateRepositoryImpl.java:83-113, 125-146`；`flowengine-im-application/.../service/impl/ImMessageStateServiceImpl.java:121-126, 144-172, 210-226`

**问题**：全仓库检索确认无调用方的成员：`findRecentByUserId`/`findRecentByDeviceId`/`findRecentByInstanceId`、`recordStateAsync`（接口 `ImMessageStateService.java:53` 与实现 L121，仅在测试中构造）、`getStateHistory`/`getStateByType`（仅接口声明，无 Web/调用入口）、`batchRecordStates`→`saveAll`（`saveAll` 循环单条 insert，且无调用入口）。这些「可查不可用」的 API 既无调用方也无测试（除 mock），属于未完成功能的残骸，增大了模块认知负担。

**修复建议**：删除无调用方方法（git 历史可回溯），或将状态历史查询接入真实入口（如消息状态详情端点）后再保留。

---

### G1-22 enterprise | P3 — Stream ACK 失败仅记日志，无 PEL 监控与告警

**位置**：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/service/ImMessageConsumer.java:516-528`

**问题**：`acknowledgeMessages` 失败只 `log.error`（L526-528）。XACK 失败的消息会在下次 `XREADGROUP` 被重新投递 → 重复推送；且无 PEL（pending entries list）长度上报/告警，消费积压与重复投递不可观测。失败消息先入重试队列再 ACK 的语义（G1-15.3）依赖「ACK 必须成功」才能闭环，而它失败时无人知晓。

**修复建议**：ACK 失败计数 + 阈值告警；暴露 PEL 长度与平均消费延迟到监控指标；「重试入队成功」与「ACK」间加确认时序。

---

### G1-23 perf | P3 — 离线队列单条删除 O(N) 重建整个 List

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImOfflineQueueServiceImpl.java:98-126`

**问题**：`remove()` 对每个待删 msgId 执行 `LRANGE(0,-1)` + DELETE + 逐条 RPUSH 重建，且重建后以固定 7 天 TTL 续期（L126，原剩余 TTL 丢失）。离线消息多时每删一条都是 O(N) Redis 往返（RTT×N），补发高峰期放大延迟。

**修复建议**：Redis 版本允许时用 `LREM key 1 msgId` 精确删除（元素为扁平 String Map，LREM 按相等性可删）；或队列值只存 msgId、消息体入 Hash，删除即 `LREM`，避免全量重建。

---

### G1-24 minimal | P3 — 手写 getter/setter 的贫血实体 + 遗留「迁移期」代码常驻

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageReliabilityService.java:67-115, 610-630`

**问题**：
1. `ReliableMessage` 是普通 class + 手写 30 个 getter/setter（L84-114），未用 Lombok，与同目录/同项目 PO（`@Data/@Getter/@Setter`）风格割裂，徒增 30 行样板；
2. `pushOfflineMessages`（L610-630）是「迁移期排空旧 Reliability 离线键」的临时迁移代码（注释 L608 自述，LEGACY_OFFLINE_PREFIX L177 标注），websocket 每次连接都触发迁移扫描（`ImWebSocketHandler.java:120`），迁移期结束后应删除却常驻。

**修复建议**：改用 Lombok `@Data`；迁移代码加配置开关并设置删除日期，溢出即清除。

---

### G1-25 enterprise | P3 — 时区硬编码 UTC+8 出现在两处时间换算

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImOfflineMessageServiceImpl.java:95`；`flowengine-im-application/.../service/impl/ImMessageEndpointServiceImpl.java:172-174`

**问题**：离线消息时间戳换算硬编码 `ZoneOffset.ofHours(8)`；当服务容器时区（`ZoneId.systemDefault()`，`ImMessageApplicationServiceImpl.java:1165` 已按系统时区）与部署环境不一致时，两条链路换算结果错位。

**修复建议**：统一收敛到配置化时区（如 `spring.jackson.time-zone`）或统一 `ZoneId.systemDefault()`。

---

### G1-26 bug | P3 — 已读锁释放不校验持有者，且 Redis 异常时「已读」静默降级为成功未记录

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageReadReceiptServiceImpl.java:63-75, 125-132`

**问题**：
1. finally 无条件 `delete(lockKey)`（L128）无 token 校验：锁 TTL 5s，`markAsRead` 的 DB 操作超 5s 锁被接管后，前线程误删新持有者锁（与 G1-9.1 同型）；
2. `setIfAbsent` 返回 null（Redis 异常，L72）时直接 return true（L73-75）——**接口成功但已读状态未记录**，且无日志告警、无 DB 兜底（与幂等键不同，这里没有唯一索引补救），用户已读状态静默丢失。

**修复建议**：锁删除用 Lua 校验-token-删除；Redis 异常时降级为纯 DB 条件更新（`UPDATE im_message_read` upsert），并打 error 告警。

---

### G1-27 perf | P3 — 未读计数相关子查询，无游标用户退化为全会话扫描

**位置**：`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/mapper/ImConversationReadCursorMapper.java:33`

**问题**：`countUnreadMessages` 用相关子查询（`conversation_seq > (SELECT COALESCE(...))`），每条消息行都执行一次子查询；无游标用户 `COALESCE(NULL,0)` 恒真 → 全表范围 COUNT，会话消息量大时慢；且该 SQL 未利用 `idx_im_message_session_seq` 的最左前缀做 range 下推（每条消息的行级过滤）。

**修复建议**：拆两条 SQL（先取游标 seq → 再 `COUNT WHERE session_id=? AND seq > ?`）；或会话级物化未读数，写入路径维护。

---

### G1-28 minimal | P3 — 审计/转换层贫血与透传样板

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/converter/MessageStateConverter.java:22-75`；`flowengine-im-domain/src/main/java/org/flowengine/im/domain/model/entity/ImMessageAuditLog.java:16-109`

**问题**：
1. `MessageStateConverter` 四个方法全部是字段一对一透传（`ImMessageStatePO` ↔ `MessageStateDTO` 字段名逐一对应），MyBatis-Plus PO 与 DTO 双份定义 + 转换样板，属可合并为 record/单实体的重复实现；
2. domain 审计实体 `ImMessageAuditLog` 是纯 `@Data` 贫血 PO 复刻（operation/status/extraData 无任何不变量与行为），领域层无意义。

**修复建议**：PO/DTO 合并（或引入 MapStruct 单点映射）；审计实体降级为 infrastructure PO，领域层不承载无行为实体。

---

### G1-29 minimal | P3 — 状态统计 5 次 COUNT 循环查询

**位置**：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImMessageStateServiceImpl.java:264-279`

**问题**：`getStateStatistics` 对 `MessageState.values()` 逐个 `countByState`（L268-271，4-5 次独立 COUNT 查询）。调用频率低（监控视图），但单条 `SELECT state, COUNT(*) ... GROUP BY state` 即可替代，且避免状态枚举扩展时自动变成 6 次。

**修复建议**：Mapper 增加 `GROUP BY state` 一条 SQL 返回 Map。

---

### G1-30 minimal/perf | P3 — 追加审查文件的整体观察

**位置**：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/service/ImIdempotentService.java:20-106`；`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/config/ImAsyncConfig.java:42-62`

**问题**：
1. `ImIdempotentService`（屏门级包装）与 `ImIdempotencyService` 职责高度重叠：本地 TTL Set 兜底 + Redis 双写两套键（L43 与 L49-53），「Redis fail-open 后本地再挡一层」导致同一业务键在 Redis 恢复/切换实例时本地状态不同步（本地锁 60s 内新实例放行重复请求）；调用方需自行区分两个类，增加歧义。当前 `ImMessageApplicationServiceImpl` 直接用 `ImIdempotencyService`，`ImIdempotentService` 只剩 Aspect 场景，属半完成抽象；
2. `ImAsyncConfig` 拒绝策略（L51-62）：队列满（core=10/max=50/queue=1000）时**在调用线程（HTTP 线程）执行推送**——主线程阻塞会拖垮发消息接口吞吐，且 `log.warn` 未带队列积压值之外的环境标识，难以定位。

**修复建议**：合并两个幂等类为一个（本地兜底逻辑并入主类，用单一键存储）；异步拒绝策略改为丢弃+告警+离线兜底（消息可靠性本有离线队列承接），避免调用线程逆压。

---

## 各维度覆盖说明

- bug：G1-1/2/3/4/5/6/8/9/10/13/15/16/20/26
- perf：G1-6/12/13/17/23/27/29
- minimal：G1-7/11/21/24/28/29/30
- enterprise：G1-7/14/18/19/22/25/30
- 四个维度均有发现，无「整维未发现」项。
- P0：0 条；P1：8 条（G1-1..G1-8）；P2：11 条（G1-9..G1-19）；P3：11 条（G1-20..G1-30）；**合计 30 条**。

## 追加审查范围说明

除用户指定 35 个文件外，为闭环以下交叉调用链追加只读审查（未修改）：`ImMessageReliabilityService.java`（可靠性服务，被 WebSocket/AckController 引用）、`ImMessageRetryService.java`（重试队列实现）、`ImAsyncConfig.java`（imPushExecutor 线程池）、`ImMessageMapper/ImaMessageRetryHandlerImpl`（Consumer 依赖）、`db/migration/*.sql`（唯一索引与 DDL 证据，仅用于佐证 G1-6/G1-11/G1-27 结论）。