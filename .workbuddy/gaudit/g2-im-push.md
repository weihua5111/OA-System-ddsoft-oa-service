# G2 IM 推送与实时通道审计发现

- 审计时间：2026-10-01
- 审计范围：IM 模块「推送与实时通道」36 个目标文件（只读，未修改任何文件）
- 模块基线说明（重要）：
  - 用户给的文件映射规则与实际工程不符：`org/flowengine/infrastructure/im/*` 的类**实际位于 `flowengine-im-api` 模块**（`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/...`），而非 `flowengine-im-infrastructure`（该模块下 22 个目标文件全部不存在）。本报告一律以实际存在路径标注。
  - `flowengine-im-infrastructure/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketConfig.java` **实际不存在**（全库 Glob/grep 均无此文件），未发现其替代实现。
  - `ImWebSocketHandler` 位于 application 模块 `web/` 包下（与用户列表一致）；`ImWebSocketSessionRegistry` 位于 `flowengine-im-api`。
- 审计方法：35 个存在文件全部实际读取，关键结论均二次核实行号；调用关系经 grep 验证（如 `ImSseService.syncGroupMembers` 唯一调用点、`ImWebSocketSessionRegistry.setOnDisconnect` 无调用方、`imPushExecutor` 拒绝策略）。
- 四维覆盖：bug / perf / minimal / enterprise 均有发现，无"整维未发现"。

---

## 一、bug（正确性与健壮性）

### G2-1　限流形同虚设：`tryAcquire` 失败仍继续投递
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImRealtimePushService.java:94-101`
- 维度：bug　严重级：P1
- 问题描述：`pushToUser` 先 `rateLimiter.tryAcquire()` 判断限流，但**获取失败时只记日志、不 return，继续执行投递**。限流器成为纯统计，对峰值流量无任何节流作用，与"背压 + 限流"设计目标相悖；在集群多实例叠加时，单实例限流形同虚设。
- 修复建议：获取失败应走降级路径（计入 pending/offline 或明确拒绝并返回结果），或至少返回 `PushResult.rejected`，避免生产者无限注入。

### G2-2　pending 计数泄漏：`onPushComplete` 不在 finally，异常路径不归还
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImRealtimePushService.java:103-123,152-159`
- 维度：bug　严重级：P1
- 问题描述：`incrementPending(userId)` 后进入 `deliverLocalOnly`；`ImWebSocketSessionRegistry.send`（`ImWebSocketSessionRegistry.java:286`）在队列满时抛 `RuntimeException`，被 `:152-159` 的 catch 捕获并继续执行，但 `onPushComplete(userId)` 不在 `finally` 中——一旦该路径抛异常，pending 计数永不复位，`currPending/peakPending` 只涨不跌，背压统计失真并最终误触发全局背压。
- 修复建议：`try { ... } finally { onPushComplete/userPendingDecrement }` 保证计数一定归还；或让 `deliverLocalOnly` 内部自管理计数。

### G2-3　并行群推：成员异常被静默吞掉，消息丢失
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImRealtimePushService.java:236-245`
- 维度：bug　严重级：P1
- 问题描述：并行群推时 `CompletableFuture` lambda 内 `pushToUser` 抛出的异常**未捕获**，该成员既不进入 `offlineQ` 也不计入 `delivered`，而 `allOf` 聚合对异常 future 采用 `handle` 吞掉（或整体异常被外层捕获），导致该成员**静默丢消息**且无任何落库/补偿。串行分支（约 221 行）异常会中断并由外层兜底，两条路径行为不一致。
- 修复建议：并行分支内用 `try/catch(Exception)` 将异常成员并入 `offlineQ` 并计数失败；聚合后对失败成员统一走离线补发，不能放弃。

### G2-4　"每秒"信号量无按秒重置机制，容量计算失真
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImRealtimePushService.java:281-286`
- 维度：bug　严重级：P2
- 问题描述：`Semaphore(perSecondPermits)` 被注释为"每秒 permits"，但代码没有任何按秒归还/重置机制；`:281-286` 的 `oldPermits = availablePermits() + queueLength` 用队列长度拼凑可用量，反映的是瞬时值而非每秒配额，限流语义与实际不符。
- 修复建议：改用 Guava `RateLimiter` 或 `ScheduledExecutor` 每秒 `release()`，容量统计直接读 `availablePermits()`。

### G2-5　per-user 背压在主路径失效：`canPush` 不查用户积压上限
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImPushBackPressureService.java:111-127,136-172`
- 维度：bug　严重级：P1
- 问题描述：`canPush`（主路径调用，见 `ImRealtimePushService.java:86`）只查全局队列水位与总窗口，**不检查 per-user 积压上限**；只有 `canPushAndIncrement`（仅遗留 `ImPushService` 调用）才检查 `userPendingMap`。结果：单个刷屏用户可在主路径无限积压，绕开背压设计。
- 修复建议：`canPush` 增加 per-user pending 校验或并入 `canPushAndIncrement` 语义；主路径与遗留路径统一入口。

### G2-6　"每秒"频率窗口实为 5 秒重置
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImPushBackPressureService.java:180-192,329-331`
- 维度：bug　严重级：P2
- 问题描述：频率窗口按 `(now / 5000)` 分桶，5 秒才重置一次，与"每秒 N 条"的命名/文档不符；窗口前半段的配额会被后半段浪费或共享，突发限流实际放宽 5 倍。
- 修复建议：按 1000ms 分桶，或改用滑动窗口计数（如 `ConcurrentLinkedDeque` + 时间戳裁剪）。

### G2-7　`userPendingMap` 0 值条目残留，5 秒后才清理
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImPushBackPressureService.java:294-309`
- 维度：bug　严重级：P3
- 问题描述：用户 pending 归 0 后 key 不清除，靠每 5 秒一轮的 prune 扫描清理；大量"用过即走"的用户会在 5 秒窗口内驻留 map，峰值时 key 数可放大数倍，且 prune 本身是 O(n) 全表扫描。
- 修复建议：pending 归 0 时同步 remove；或引入带过期时间的有界缓存（Caffeine）。

### G2-8　共享 sendExecutor：队列满直接抛 `RuntimeException`
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketSessionRegistry.java:57-80,286`
- 维度：bug　严重级：P1
- 问题描述：所有连接共用一个 `ThreadPoolExecutor(4-32 线程, 队列 5000, AbortPolicy)`。队列满时 `execute` 抛 `RuntimeException`，直接传导到群推/私推调用方——一边是背压服务声称"拒绝"，一边是 Executor 裸抛异常打乱上层计数（见 G2-2）。单连接慢消费可饿死其他全部连接。
- 修复建议：队列满时走降级（CallerRuns 或按连接独立出队并丢弃最旧/计数），同时保证 push 链路上不向用户线程抛未处理异常；考虑按连接隔离发送队列。

### G2-9　`send`/`sendWithStatus` 重复实现且计数乐观
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketSessionRegistry.java:263-287,300-357,339`
- 维度：bug / minimal　严重级：P2
- 问题描述：两个方法逻辑几乎相同（复制粘贴）；`:339` 的 `deliveredCount` 在**发送前**乐观累加，实际 send 失败/队列拒绝时统计虚高，与 Metrics 口径不一致。
- 修复建议：合并为一个内部方法，仅在 `sendMessage` 成功返回后递增 delivered 计数。

### G2-10　连接数超限踢最旧连接：直接 close，无 kick 通知
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketSessionRegistry.java:124-136`
- 维度：bug / enterprise　严重级：P2
- 问题描述：单用户连接数超限时静默 `close` 最旧会话，客户端侧无任何 `device_kick`/`kicked` 帧，用户端表现为"突然掉线"且无法区分是被踢还是网络断连；也不更新 presence/设备登记。
- 修复建议：踢出前复用 `ImDeviceKickService` 发 kick 帧并更新设备表，关闭原因写入关闭码（如 4008 POLICY_VIOLATION）。

### G2-11　WS 上线广播链重复：在线用户每人收到 2 条上线通知
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImWebSocketHandler.java:110,113,653-661`
- 维度：bug　严重级：P1
- 问题描述：握手成功后 `broadcastToWebSocket`（:110）与 `pushUserOnlineStatus`（:113）各发布一次上线事件；而 `onUserOnlineStatus` 监听（:653-661）又会把同类事件再广播一次。同一次上线产生两条重复的 `user_online` 帧，前端收到重复通知、群在线列表去重也需额外逻辑。
- 修复建议：统一为单一事件源：握手成功后只发一次上线事件，`onUserOnlineStatus` 仅处理**集群远端**事件（本地不二次广播）。

### G2-12　握手流程 11 步全同步，200 条上线列表串行发送阻塞握手
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImWebSocketHandler.java:82-136`
- 维度：perf / bug　严重级：P1
- 问题描述：握手回调内同步完成：在线列表（最多 200 条 `sendMessage`）、上线广播、SSE 推送、离线消息补发、群组成员 DB 同步。任一成员慢/队列满都会拖长整个握手，Tomcat 握手线程被占用，连接建立延迟被放大；在线用户多时一次握手产生 O(N) 同步发送。
- 修复建议：握手只做鉴权 + 注册 + 回最基本的 ack；在线列表、离线补发、群组缓存改为异步任务（`@Async`/虚拟线程/completableFuture）在连接建立后执行，且对 send 做批量扇出。

### G2-13　SSE 群成员缓存无更新/删除路径：退群用户仍收群消息
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImWebSocketHandler.java:159`；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSseService.java:58`
- 维度：bug / enterprise　严重级：P1
- 问题描述：`ImSseService.groupMembers` 缓存的**唯一写入点**是 WS 握手时的 `syncGroupMembers`；`addUserToGroup/removeUserFromGroup` 在 im 模块内无任何调用方。用户退群/被移除后，SSE 群消息仍按缓存扇出给该用户，造成**越权收信（隐私泄露）**，直到连接重建才恢复。
- 修复建议：增加群成员变更订阅（Redis Pub/Sub 或消息总线）更新缓存；退群时主动清理缓存项并断开/标记；`removeUserFromGroup` 接到真实调用链。

### G2-14　Redis 写失败后永久降级本地，无恢复路径
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImTransportService.java:172-176,179-189`
- 维度：bug　严重级：P1
- 问题描述：一次 Redis 写失败置 `redisOk=false` 后**再无任何恢复探测**，进程存活期间永远走本地内存队列；期间 Redis 中维护的在线状态、离线消息与本地队列脱节，消息既不入 Redis 也不补发。本地队列满时用 `poll()` 丢最旧消息（:179-189），无告警。
- 修复建议：改用带退避的周期性恢复探测（成功一次即复位 `redisOk`）；本地队列满时应持久化到磁盘/拒绝新消息并告警，而不是静默丢最旧。

### G2-15　WebTransport 会话关闭用 `unregister(userId, null)` 清空该用户全部会话
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportServerBootstrap.java:323-332`；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportSessionRegistry.java:65-100`
- 维度：bug / enterprise　严重级：P1
- 问题描述：任一台 WT 会话关闭即调用 `sessionRegistry.unregister(userId, null)`，registry 对 `outbound=null` 的实现是**清空该用户全部 outbound**——多端同时在线时，一端断开会静默注销其他端（与类注释"多端并存扇出"矛盾），且后续 push 因查不到暂存会话而落空。
- 修复建议：关闭回调必须携带具体 session/outbound 引用做单会话注销；`unregister(userId, null)` 仅用于主动全清场景，调用方需显式注明。

### G2-16　WT pending 会话无 TTL 清理：首包鉴权超时泄漏连接
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportServerBootstrap.java:278-280`
- 维度：bug　严重级：P2
- 问题描述：等待首包 auth 的会话放入 `pendingSessions` 后无超时机制；客户端建连不发首包（或挂死），该 QUIC 会话与内存条目永久占留，攻击者可借此批量耗尽内存/连接。
- 修复建议：为 pending 会话登记时间戳，周期任务对超时（如 15s）未鉴权会话执行关闭并移除。

### G2-17　WT register 超限踢旧 Outbound 但不关闭真实会话（幽灵连接）
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportSessionRegistry.java:49-56`
- 维度：bug　严重级：P2
- 问题描述：单用户 WT 会话数超限时，被顶掉的旧 `Outbound` 仅从 map 移除，对应 QUIC 连接不关闭——旧连接仍占用 socket/对端仍认为在线，成为幽灵连接，收发状态不一致。
- 修复建议：移除旧 outbound 时同步调用其 `close()`，并广播 device_kick 让对端主动重连。

### G2-18　`extractJsonField` 手写 JSON 解析无转义处理
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportServerBootstrap.java:501-512`
- 维度：bug / enterprise　严重级：P2
- 问题描述：首包鉴权用 `indexOf("\"field\":")` + 截断的手写解析，字段值含转义引号（`\"`）、嵌套 JSON 时解析错误；恶意构造的 payload 可导致鉴权字段截断为脏值。同一功能在 WS 侧已用标准解析。
- 修复建议：统一用 Jackson 解析首包（本工程已有 `ObjectMapper` 依赖），删除手写解析。

### G2-19　群推 envelope 用 `Map.of`（null value 直接 NPE）+ targets 逗号拼接传输
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImClusterPushBridge.java:183-188,209-222`
- 维度：bug　严重级：P1
- 问题描述：`Map.of` 不允许 null value，消息体任何字段为 null（如 `extra`、`groupId`）即抛 NPE 使群推整体失败；同时 `targets` 用逗号拼接的字符串传输（:188），接收端 `split(",")`（:209-222）解析——userId 本身含逗号时（本项目 userId 为纯数字、风险低，但设计上是错误建模），边界情况下 member 丢失或串线。
- 修复建议：改用 `HashMap`/Jackson 序列化整个 envelope 对象；targets 传输 JSON 数组而非拼接字符串。

### G2-20　WebTransport 用户 token 只存不清
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImWebTransportAppBridgeImpl.java:33,39`
- 维度：bug　严重级：P2
- 问题描述：`userTokens` 仅 put 不清理：会话断开、token 过期都不移除，长期运行后 map 持有一切历史 token（内存增长 + 过期 token 可被重复用于离线校验成功判断）。
- 修复建议：会话关闭时移除对应 token；加并发 LRU/有界缓存并校验 token 时效。

### G2-21　降级链 WebTransport 分支与 WebSocket 分支重复 add
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImSmartChannelSelector.java:403-405,408-410`
- 维度：bug / minimal　严重级：P2
- 问题描述：严格降级链构造时，WebTransport 分支 `add(WEBSOCKET)` 后 WebSocket 分支又 `add` 一次，结果 `[..., WEBSOCKET, WEBSOCKET, ...]` 重复元素；客户端按序降级会无意义重复尝试同通道。且枚举中无 WebTransport，降级链无法表达 WT 路径。
- 修复建议：分支互斥（`else if`）或用 Set 去重后保序；若 WT 未被 `ChannelType` 覆盖，明确降级链与推送优先级（`WebTransport > WebSocket > SSE > Polling`）的一致性。

### G2-22　认证 token 经 URL query 传递
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/config/ImWebSocketServerConfig.java:136-140`
- 维度：enterprise / bug　严重级：P2
- 问题描述：token 支持从 query 参数（`Authorization`/`token`/`satoken`）读取，token 会随 URL 进入网关/代理/浏览器历史的访问日志，存在凭据泄露风险；且 `:189,191` 的 `URLDecoder.decode` 无 try/catch，畸形百分号编码会让握手线程抛 `IllegalArgumentException`。
- 修复建议：生产环境禁用 query 传 token（仅 Header/Cookie），或至少对 URLDecoder 包 try/catch；查询串解析复用 `getParameter`（:148-156 已用，消除重复手写解析）。

### G2-23　Redis 写失败后仅 debug 级日志，无告警
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImUserStatusService.java:49-51,61-63`；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImTransportService.java`（同 G2-14）
- 维度：enterprise　严重级：P3
- 问题描述：状态读写失败只记 debug/error 且调用方吞掉继续，无指标计数（metrics）与告警；Redis 故障期间系统表现为"状态不更新"但监控无感。
- 修复建议：失败计数进 `ImPushMetricsService` / Micrometer，绑定健康检查与告警。

### G2-24　typing 索引写入非原子（set + sadd + expire 三段）
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImTypingServiceImpl.java:46-49,67-68`
- 维度：bug　严重级：P3
- 问题描述：startTyping 中 `set key` / `sadd idx` / `expire idx` 三条 Redis 命令非原子：中间失败会留下"索引在、value 缺"（getTypingUsers 已补救性清除，:97）；stopTyping 的 `delete` + `sremove` 亦非原子，并发下可能残留脏索引。
- 修复建议：用 Lua 脚本或 `multi` 原子执行；索引 TTL 覆盖 value TTL。

### G2-25　`pushToUser` 返回值被忽略仍返回 success
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImDeviceKickService.java:41,47-53`
- 维度：bug　严重级：P3
- 问题描述：kick 帧通过 `realtimePushService.pushToUser` 发送，**返回值被丢弃**；即使推送失败（限流/队列满/离线）也返回 `success=true`，通知方与前端都可能误判踢出成功。
- 修复建议：检查返回值；推送失败时返回 degraded 状态或将失败原因带入响应。

### G2-26　WebTransport `sendData` 用 UTF-8 String 承载二进制 datagram
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImWebTransportService.java:88`
- 维度：bug　严重级：P2
- 问题描述：`sendData(byte[])` 将二进制转 `new String(data, UTF_8)` 再走文本通道，非 UTF-8 字节被替换/损坏，二进制帧（文件、加密内容）不可达；datagram 语义也丢失（API 暴露 `StreamType.DATAGRAM` 但底层一律走 unidirectional stream）。
- 修复建议：registry 增加 byte[] 发送接口；或明确该方法仅承载文本，二进制走独立方法。

### G2-27　退出条件 `path.split("/")` 反向扫描可能取到非 userId 段
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/config/ImWebSocketServerConfig.java:165-175`
- 维度：bug　严重级：P3
- 问题描述：`resolveClaimedUserId` 从路径末段反向找第一个非 RESERVED 段作为 userId：若用户 ID 恰为 "im"、"fe" 等保留字被拒；若路径含 `/ws-im-native/websocket/abc/xyz` 这类多段，会取到非预期段。依赖保留字黑名单而非白名单（纯数字正则）判定。
- 修复建议：userId 用 `^[0-9]+$` 白名单校验，与 token 绑定一致（`ImSaTokenBinder.authenticate` 已有校验，握手层可先过滤）。

---

## 二、perf（性能）

### G2-28　SSE asyncSend 线程池为无界队列，无背压
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSseService.java:117-124,519-531`
- 维度：perf　严重级：P2
- 问题描述：`asyncSendExecutor` 为 `newScheduledThreadPool`（ScheduledThreadPoolExecutor 默认**无界阻塞队列**）；消费者（浏览器）慢或网络差时，任务无限制堆积，内存上涨且单连接积压会拖垮全部推送。
- 修复建议：改固定有界线程池 + 有界队列 + 拒绝策略（丢最旧/断连），SSE 连接写入超时/失败即关闭连接。

### G2-29　`broadcastGroupMessage` 同步发送阻塞调用者线程
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSseService.java:623-664`
- 维度：perf　严重级：P2
- 问题描述：群消息广播在调用线程内逐个 `send` SSE 帧（含同步 `SseEmitter.send`/`onNext`），群成员数 × 网络延迟直接累计到业务线程；与 WS 群推的并行扇出不一致。
- 修复建议：改用 `asyncSendExecutor` 异步扇出，或为每个连接维护独立发送队列。

### G2-30　在线状态广播全量无过滤（仅 200 截断）
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSseService.java:343-379`
- 维度：perf / enterprise　严重级：P2
- 问题描述：`broadcastUserOnlineStatus` 向**所有** SSE 连接推送每个用户的上下线事件，仅靠 `MAX_ONLINE_LIST_PUSH=200` 截断列表大小；无好友/群维度的过滤，N 个在线用户 × M 个连接收到 O(N×M) 无用帧，带宽与客户端处理量随在线数平方增长。`ImUserStatusService.java:46-47` 的状态变更广播同样是全量。
- 修复建议：按订阅（好友/群关系）路由上线事件；状态变更只推相关会话；必要时用 Redis Pub/Sub 做集群级扇出（当前是全量直连）。

### G2-31　typing 查询 N+1 次 Redis GET
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImTypingServiceImpl.java:86-95`
- 维度：perf　严重级：P2
- 问题描述：`getTypingUsers` 先取索引集合，再对每个成员单独 `GET im:typing:*`，群聊场景（如 500 人同时输入）产生 500 次串行 Redis 往返。
- 修复建议：改用 hash 结构 + `HGETALL` 一次取回，或用 MGET 批量。

### G2-32　typing 群推送逐个成员串行 push
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImTypingServiceImpl.java:135-141`
- 维度：perf　严重级：P3
- 问题描述：群 typing 事件对每个成员串行调用 `pushTypingEvent`（每次含扇出到多端）；大群下整条链路耗时 = 成员数 × 单次推送延迟，且重复触达网络层。
- 修复建议：复用群推的批量/并行扇出能力（`ImRealtimePushService` 群推路径），typing 声明 `fromUserId` 排除即可。

### G2-33　SSE 心跳单线程顺序扫描全部连接
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSseService.java:825-862`
- 维度：perf　严重级：P3
- 问题描述：心跳任务单线程按连接顺序逐个 `send`，任一连接阻塞/慢写拖慢全部连接的心跳，导致健康连接误判掉线。
- 修复建议：心跳并行分片（每线程一批），或基于每个连接独立调度（cron 单发）；发送前校验 `SseEmitter` 存活并处理超时。

### G2-34　虚拟线程 + 池化语义不匹配
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImThreadPoolConfig.java:37-125`
- 维度：perf / minimal　严重级：P2
- 问题描述：线程工厂已是**虚拟线程工厂**（`:37` 附近），却仍配置 core/max 池大小 + 有界队列 + `AbortPolicy`：虚拟线程按需创建、不应受池大小限制，AbortPolicy 在队列满时直接抛异常；该池语义等于"伪虚拟线程 + 线程池限流"，与设计意图矛盾。另有 `ImAsyncConfig`（`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/config/ImAsyncConfig.java:51-62`）使用 CallerRuns 风格，与这里的 Abort 策略不一致，两处池对同一类推送任务行为割裂。
- 修复建议：虚拟线程场景直接用 `Executors.newVirtualThreadPerTaskExecutor`（无池无队列），或放弃虚拟线程回到有界线程池 + 明确拒绝策略；统一推送异步池语义。

### G2-35　WS 共享 sendExecutor 与 per-connection 无隔离（同 G2-8，性能视角）
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketSessionRegistry.java:57-80`
- 维度：perf　严重级：P2
- 问题描述：单共享发送线程池承载全部连接扇出：一个慢连接占满队列即拖累全站 WS 推送；4 核心起跳在短突发下放大排队延迟。
- 修复建议：发送任务按连接分组、每组独立队列（或虚拟线程 per-connection writer），并设单连接写超时断连。

---

## 三、minimal（极简性 / 重复实现 / 死代码）

### G2-36　WS 与会话注册表 `send`/`sendWithStatus` 复制粘贴
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketSessionRegistry.java:263-287,300-357`
- 维度：minimal　严重级：P2
- 问题描述：两方法几乎全同，仅返回结构不同；后续维护需同步改两处（本报告 G2-9 计数问题即由此引入）。
- 修复建议：抽取公共 `sendInternal(session, message, boolean needStatus)`。

### G2-37　STOMP 遗留链（ImAsyncMessageService + ImBroadcastService + infra ImPushService）与主路径三套并存
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImAsyncMessageService.java:22-27`；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImBroadcastService.java:25-29`；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/service/ImPushService.java:38-45`
- 维度：minimal　严重级：P3
- 问题描述：三套推送实现并存：STOMP（SimpMessagingTemplate）、Redis Pub/Sub + Stream（`@Deprecated(forRemoval=true)` 但仍在包内）、主路径 WS/SSE/Polling + 集群桥。遗留代码仅需 `legacy-*` 开关即可复活，容易误导后续开发者继续依赖。
- 修复建议：删除遗留代码（或移入 `legacy` 独立包并注明退役计划）；在 git 历史中保留即可。

### G2-38　`ImBroadcastService.getSubscriberCount` 用 Key SCAN 统计 Pub/Sub 订阅数
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImBroadcastService.java:157-166,168-177`
- 维度：minimal / bug　严重级：P3
- 问题描述：`PUBSUB` 频道是**运行时订阅关系不是 Redis key**，用 `ImRedisKeyScanner.scan(pattern)` 扫描 `im:channel:*` key 永远返回 0（除非另有同名 key），"订阅者数量/活跃频道数"接口恒为 0，属于无效方法。
- 修复建议：用 `PUBSUB NUMSUB/NUMPAT` 命令（或 `RedisTemplate.execute` 原生命令），否则删除这两个方法。

### G2-39　`ImBroadcastService.notifyGroupMemberChange` 双重花括号初始化持有外围引用
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImBroadcastService.java:97-103`
- 维度：minimal / bug　严重级：P3
- 问题描述：`new HashMap<>() {{ ... }}` 匿名子类隐式持有 `ImBroadcastService` 外围实例引用，短暂对象生命周期内阻碍 GC，且引入序列化陷阱；同时属于遗留链（同 G2-37）。
- 修复建议：改为 `Map.of`/普通 HashMap。

### G2-40　`ImWebTransportServerBootstrap.onDatagramReceived` 直接丢弃数据报
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportServerBootstrap.java:244`
- 维度：minimal　严重级：P3
- 问题描述：数据报回调体为空（丢包无日志无处理），而 `ImWebTransportService.StreamType.DATAGRAM` API 宣称支持 datagram —— 属未实现的半成品接口。
- 修复建议：要么实现 datagram 上行（字节帧 → `ImWebTransportAppBridge.handleInbound`），要么删除 DATAGRAM 声明并在文档注明不支持。

### G2-41　`ImWebTransportAppBridge` 接口方法被 `ImWebTransportService` 门面闲置
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebTransportAppBridge.java:17-29` 与 `flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImWebTransportService.java:69-94`
- 维度：minimal　严重级：P3
- 问题描述：`connect/receiveData` 恒返回固定值/空数组（:69-81, :92-94），门面 API 形同虚设，仅 `sendData` 有真实作用；桥接口的 `onSessionAuthenticated/handleInbound` 是否正确接线未在本模块验证，存在 DEAD API 风险。
- 修复建议：收敛门面 API（只保留真实方法），未实现的连接管理能力删除或标注 `@Deprecated`。

---

## 四、enterprise（鉴权/越权、连接安全、可观测性、可维护性、集群一致性）

### G2-42　SSE 群成员缓存越权（与 G2-13 同源，enterprise 视角）
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImWebSocketHandler.java:159`；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSseService.java:58`
- 维度：enterprise　严重级：P1
- 问题描述：见 G2-13。核心企业级影响：退群/被踢用户继续通过 SSE 接收群消息，属于**越权数据流**（隐私合规风险），且无成员变更订阅链路。
- 修复建议：群成员变更走集群事件同步缓存；退群时清理缓存 + 踢连接；为 SSE 群推送加成员校验兜底。

### G2-43　集群推送一致性：`ImClusterPushBridge` 订阅者状态无心跳/去重保障
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImClusterPushBridge.java`（整体，全文 251 行）
- 维度：enterprise　严重级：P2
- 问题描述：集群桥依赖 Redis Pub/Sub 事件转发（本模块未见订阅超时/心跳/去重机制）；结合 G2-19 的 targets 拼接与 G2-13 的本地缓存不一致，多实例下线/上线瞬间存在重复投递与漏投递窗口（at-least-once 无幂等键）。
- 修复建议：envelope 携带全局 `msgId` 并在接收端去重（Redis set 幂等窗口）；订阅者变更使用分布式锁/一致性协议；增加桥健康度指标。

### G2-44　握手明文 userId 通道（require-token=false）无生产护栏
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/config/ImWebSocketServerConfig.java:95-107`
- 维度：enterprise　严重级：P2
- 问题描述：`require-token=false` 时任意客户端可声明任意 userId 直连（`:100-107`），虽有 `assertTokenPolicy`（:64-67）+ 日志警告，但无强制的环境限制（如生产 profile 直接拒绝）；一次配置错误即造成全量越权连接。
- 修复建议：`spring.profiles.active` 含 `prod` 时强制 `requireToken=true` 并拒绝启动；明文 userId 通道仅限 `local`/`dev` profile。

### G2-45　健康检查恒 UP：`wsComponentUp/sseComponentUp` 恒 true
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImTransportController.java:102-103,139`
- 维度：enterprise　严重级：P2
- 问题描述：`healthCheck()` 中两个组件状态被**硬编码为 true**，最终 `status` 恒为 "UP"；与文件头注释"健康检查改为本机真实状态，不再恒 true"（:27）自相矛盾。集群桥 `getStats()` 也直接放入而未见故障判定。
- 修复建议：WS 检查注册表可用性/最近心跳，SSE 检查线程池拒绝率/在线数，任一故障置 DOWN；健康探针纳入 K8s/网关存活判定。

### G2-46　`@ConditionalOnProperty` 放在 handler 方法上无效
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImTransportController.java:86-96`
- 维度：enterprise / minimal　严重级：P3
- 问题描述：`:87,93` 的 `@ConditionalOnProperty` 注解在 `@GetMapping` 方法上——该注解只对 `@Configuration`/`@Bean`/`@Component` 生效，对普通 handler 方法**不生效**，`webtransport-enabled=false` 时接口仍可达（仅返回 mock 状态），开关语义落空。
- 修复建议：改用方法内 `if (!webTransportEnabled) return 403/404` 判断，或拆分为独立 `@ConditionalOnProperty` 配置的 Controller Bean。

### G2-47　BrowserSupport 缓存 key 用 `hashCode`（int 碰撞串 UA）且无上限
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImBrowserSupportDetector.java:131,264`
- 维度：enterprise / bug　严重级：P2
- 问题描述：缓存键为 `userAgent.hashCode() + ""`：不同 UA 的 int hashCode 可碰撞，后续请求拿到错误的协议支持判定（**推荐错误通道**）；且缓存为无上限无淘汰的 HashMap，恶意海量 UA 可撑爆内存。
- 修复建议：缓存键直接用 userAgent 字符串（或用 `SHA-256` 截断做定长键）；缓存用 Caffeine 有界 + 过期淘汰。

### G2-48　`onUserOnlineStatus` 本地/远端事件同源广播重复（集群一致性视角）
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImWebSocketHandler.java:653-661`
- 维度：enterprise　严重级：P2
- 问题描述：事件订阅回调未区分"本机发出的事件"与"集群远端转发的事件"，本机广播链重复（G2-11）在集群下会放大为每实例重复扇出；无事件幂等标识，跨实例重复计数难防治。
- 修复建议：事件携带 `instanceId` + 单调序号，回调端按 `(instanceId, seq)` 去重；本机事件不再回调本机。

### G2-49　运维统计接口缺少鉴权分级与阈值配置化
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImPushStatsController.java:189-213`
- 维度：enterprise　严重级：P3
- 问题描述：`/health` 判定阈值（usagePercent>95、blockedUsers>100）硬编码；`/fe/im/push/stats/*` 依赖 `@SaCheckPermission`（:35）但 `/fe/im/transport/stats`、`/health`、`/diagnostics`（`ImTransportController.java:75-84,98-146,154-157`）仅 `@SaCheckLogin`，信息口径不一致（连接数、集群统计对普通登录用户可见）。
- 修复建议：统一统计类接口的权限（运维权限），阈值移入配置，健康判定与 G2-45 共用。

### G2-50　可观测性缺口：背压拒绝/队列满/踢出均无指标与告警
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImPushBackPressureService.java`（拒绝路径）；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketSessionRegistry.java:124-136`（超限踢出）；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImTransportService.java:179-189`（丢最旧）
- 维度：enterprise　严重级：P2
- 问题描述：G2-1/G2-2/G2-10/G2-14 多处降级动作（限流跳过、pending 泄漏、静默踢出、丢最旧）只有 debug/warn 日志，无 Micrometer 计数、无 traceId 关联、无告警触发点；线上故障只能靠人工翻日志。
- 修复建议：为限流拒绝、踢出、丢消息、Redis 降级四类事件加指标（counter + histogram）并接入告警；push 链路透传 traceId。

---

## 五、未发现问题维度说明

- 四个维度（bug / perf / minimal / enterprise）均有发现，无整维缺失。
- 未发现明显 P0（阻断上线/直接崩溃级）问题；最严重条目为 P1，集中在**消息可靠性**（G2-2/G2-3/G2-14）与**越权/重复投递**（G2-13/G2-42、G2-12、G2-15）。

---

## 六、统计

- 发现总数：50（编号 G2-1 ~ G2-50）
- P0：0
- P1：12（G2-1、G2-2、G2-3、G2-5、G2-8、G2-11、G2-12、G2-13、G2-14、G2-15、G2-19、G2-42）——其中 G2-13/G2-42 为同一根因两维视角、G2-8/G2-35 为同一根因两维视角，独立 P1 根因 10 个
- P2：24　P3：14
- 维度分布（含跨维度双标条目）：bug 29、perf 9、minimal 10、enterprise 16

> 计数口径说明：多标条目按主维度归属统计，跨维度副标只在"维度分布"计数中体现。