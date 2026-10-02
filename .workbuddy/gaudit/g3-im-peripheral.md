# G3 IM 周边功能审计发现

- 审计对象：oa-service（Maven 多模块，根目录 `D:\dev\oa-service`）IM 模块「周边功能」（搜索/收藏/敏感词/群组/语音/视频/注意力/缓存/限流/安全工具）
- 审计方式：四维只读代码审计（bug / perf / minimal / enterprise），未修改任何文件
- 审计日期：2026-10-01
- 严重级：P0 阻断 / P1 高 / P2 中 / P3 低

## 0. 路径替代与范围说明（清单与实际不符项）

| 清单路径 | 实际位置 | 说明 |
| --- | --- | --- |
| `.../web/ImGroupLegacyController.java` | 不存在 | 由 `flowengine-im-application/.../im/web/ImGroupController.java` 承担 |
| `flowengine-im-infrastructure/.../config/ImRateLimiterConfig.java` | 不存在 | 限流实现在 `flowengine-common/flowengine-common-ratelimit/.../RateLimiterAspect.java`（本审计已纳入） |
| `.../repository/ImSensitiveWordRepository.java` / `Impl` | 不存在 | 敏感词持久化直接用 `ImSensitiveWordMapper`（BaseMapper）+ `selectList` |
| `flowengine-im-infrastructure/src/main/java/org/flowengine/infrastructure/im/*` | 实际位于 **flowengine-im-api** 模块 | `ImSecurityUtil`/`ImGroupMemberCacheService`/`ImReadReceiptCacheService`/`ImAttentionMapper`/`ImCacheWarmUpService`/`ImCacheConfiguration`/`ImRedisKeyScanner` 均在 `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/` |
| 搜索实现 `*Search*ServiceImpl` | 无 Impl 分离 | 搜索实现即 `flowengine-im-application/.../im/service/ImMessageSearchService.java` |
| `domain/model/entity/ImGroup` 等 | 实际位于 `domain/model/aggregate/` | `ImGroup`/`ImGroupMember`/`ImAttention` 在 aggregate 包 |

**表结构基线（重要前提）**：`db/public.fixed.sql:19956-19970` 中 `im_group_member` 表仅有 12 列：
`id, group_id, user_id, user_name, avatar, role, join_time, create_by, create_time, update_by, update_time, del_flag`。
**不存在** `nickname / dept_id / dept_name / position / join_type / last_speak_time / speak_count / mute_end_time / is_in_group / is_read / last_read_message_id / unread_count / ext_data` 等列。下文 G3-3/G3-4 以此为基线。

---

## P0（阻断）

### G3-1　搜索接口跨会话/跨用户越权读取消息（核心越权）
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageSearchService.java:147-161, 167-176`
- 维度：enterprise（越权校验）
- 严重级：**P0**
- 问题描述：`executeKeywordSearch` 构造的 `QueryWrapper` 仅含三个条件：`like("content", keyword)`、`create_time` 区间、`send_time` 排序（L153-160），**没有任何 `session_id`/`from_user_id`/`to_user_id`/成员身份过滤**；`buildSearchConditions`（L167-176）虽然把 `request.sessionId()`/`sessionType()`/`contentTypes()` 放入 `conditions` map，但消费方 `executeKeywordSearch`（L147-161）**只取 keyword/startTime/endTime 三个 key，其余参数被静默丢弃**。`ImSearchController`（L27-28）仅类级 `@SaCheckLogin`，即**任何登录用户可用任意 keyword 全局搜索全部用户的私聊/群聊消息内容**（`im_message.content` 全表 `LIKE %keyword%`），属水平越权数据泄露；会话 ID 枚举/猜测路径同样不受限。
- 修复建议：搜索 SQL 必须强制附加会话归属条件：私聊限定 `(from_user_id=me AND to_user_id=peer) OR (from_user_id=peer AND to_user_id=me)`，群聊限定当前用户是群成员（exists im_group_member）；启用 `sessionId/sessionType/contentTypes` 过滤；改为按 `sessionId+userId` 预取可见会话白名单后再查询，并对 `content` 检索改用 ES/分词索引（pg_trgm）替代全表 `LIKE`。

### G3-2　敏感词管理接口完全无鉴权，匿名可增删改敏感词
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImSensitiveWordController.java:21-24`（类定义与方法，全文无 `@SaCheckLogin`/任何 Sa-Token 注解）
- 维度：enterprise（鉴权/注入面）
- 严重级：**P0**
- 问题描述：类上无类级登录校验，各 mapping 方法（增/删/改/查敏感词）均无鉴权注解 → 匿名请求可直接写入 `/foo/bar/` 正则敏感词（见 G3-19 ReDoS 放大）、清空词库、篡改状态，敏感词服务是消息发送链路的过滤组件，属于可直接改动全局策略的高权限面。
- 修复建议：类级加 `@SaCheckLogin` + `@SaCheckRole("admin")`（或独立管理权限码），并在方法层再校验；操作全部记录审计日志（谁在何时改了什么词）。

---

## P1（高）

### G3-3　群成员领域模型 / XML 与表结构严重漂移，成员写操作与查询 SQL 报错或语义失效
- 文件：`db/public.fixed.sql:19956-19970`（唯一 DDL，仅 12 列）；`flowengine-im-domain/src/main/java/org/flowengine/im/domain/model/aggregate/ImGroupMember.java`（@TableName 全字段映射 20+ 列）；`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/mapper/ImGroupMemberMapper.xml`（resultMap L5-28、selectByGroupId/selectByGroupIdAndUserId/existsInGroup/countByGroupId L36-75 均 `AND is_in_group='1'`、quitGroup L77-84 `SET is_in_group='0'`、updateMuteStatus `mute_end_time`）；对照 `flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/ImGroupRepositoryImpl.java:143-157`（`isMember` 注释自证「当前库表无 is_in_group 列，仅查 del_flag」）
- 维度：bug（数据一致性）+ enterprise（一致性/命名）
- 严重级：**P1**（若线上库已含漂移列则核心功能仍可用，但以仓库内唯一 DDL 为基线断言）
- 问题描述：① MyBatis-Plus 按 PO 全字段生成 `INSERT`（含 `is_in_group/position/join_type/mute_end_time/…`），在真实表上**添加成员必然 SQL 报错**；② XML 中 5 处查询/1 处退群/1 处禁言 SQL 引用不存在的列，**调用即报错**（退群、禁言、成员存在性、成员列表均受影响）；③ 同一逻辑存在两套判定：XML 用 `is_in_group`、`ImGroupRepositoryImpl` 的 QueryWrapper 只用 `del_flag` → 即使列存在，**退群（is_in_group=0）后 QueryWrapper 路径仍判定为成员、仍可见群**（`selectGroupsByUserId` 注解 SQL 也未过滤 is_in_group）。
- 修复建议：以单一真实表结构为准重新对齐 ①PO 字段（增加列或 `@TableField(exist=false)` / 移除幻影字段）②XML 全部 SQL；退群语义统一为 `del_flag='1'`（物理删除或软删二选一），删除两套判定；为 `(group_id, user_id)` 加唯一索引。

### G3-4　群禁言接口静默降级为"改角色"，muted 状态从未生效
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImGroupController.java:239-244`（`setGroupMute` 传 "muted"/"member" 给角色变更）＋ `flowengine-im-domain/src/main/java/org/flowengine/im/domain/model/entity/GroupPosition.java:25-34`（`fromCode` 的 `default -> MEMBER`）；`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImGroupApplicationServiceImpl.java:346-352`（`muteMember` 已实现但无人调用）
- 维度：bug（正确性）
- 严重级：**P1**
- 问题描述：`setGroupMute` 把 `isMuted` 布尔转成字符串调用角色更新逻辑，`"muted"`/`"member"` 经 `GroupPosition.fromCode` 全部落入 `default -> MEMBER` → 实际是把成员角色改为 `MEMBER`；真正实现禁言的 `muteMember`（含 `updateMuteStatus`，依赖不存在的 `mute_end_time` 列）**没有任何调用方**。叠加 G3-3，禁言功能整体不可用且静默无错误（前端以为成功）。
- 修复建议：禁言走专门接口+状态字段（`is_muted` 或 `mute_end_time` 列落库），与角色彻底分离；`GroupPosition.fromCode` 对未知 code 抛异常（fail-fast）而不是兜底 `MEMBER`，避免静默误操作；controller 增加集成测试断言禁言后 `muteMember` 被调用。

### G3-5　语音/视频附件获取无归属校验，上传目录无租户/用户隔离
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImVideoMessageServiceImpl.java:106-127`（`getVideoUrl` 仅按 msgId 查消息后返回 URL，无归属/群成员校验）、`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImVoiceMessageServiceImpl.java:98-103`（`getVoiceUrl` 同）；上传路径 `VideoMessageServiceImpl:80-82` / `VoiceMessageServiceImpl`（固定 `/im/yyyy-MM` + 消息 ID 文件名，无用户/租户层）
- 维度：enterprise（越权/隔离）
- 严重级：**P1**
- 问题描述：任意登录用户只要拿到消息 ID（或通过搜索接口枚举，见 G3-1），即可获取他人私聊/群聊语音视频的下载 URL；上传目录按月份扁平存放，文件名可预测，无 `userId/groupId` 隔离与目录 ACL，静态资源服务器若直接吐该目录则连 `@SaCheckLogin` 也绕开。
- 修复建议：`getVideoUrl/getVoiceUrl` 增加当前用户校验——私聊必须是收发双方、群聊必须是群成员；URL 下发走一次性签名（预签名 URL + 有效期）；目录改为 `/{tenant}/{userId}/im/yyyy-MM/`，文件名加随机段。

### G3-6　已读回执群聊 senderId 算法错误、未读数口径错位
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImReadReceiptCacheService.java:111-119`（`markSessionAsRead` 对群聊 `senderId = msgId.split(":")[0]`）；`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImReadReceiptService.java:272-298`（`fixUnreadCount` 把 **全用户** 未读计数 `countUnread` 写入单个会话）、`ImReadReceiptService.java:237-262`（`updateSessionUnreadCount` 先查后改，非原子）
- 维度：bug（数据一致性/并发）
- 严重级：**P1**
- 问题描述：群聊场景按 `msgId.split(":")[0]` 截取 senderId，与 DB 中 `im_message` 的 `from_user_id` 语义/格式不一致 → 已读记录写错发送者，群聊已读回执（红点/未读）错乱；`fixUnreadCount` 统计口径是全用户未读总数却落到单一会话，重启后各会话未读数被单一会话污染；先查后更的非原子更新在并发下丢更新。
- 修复建议：群聊已读状态按 `(sessionId, groupId, userId, lastReadMsgId)` 维度建模，`senderId` 从消息实体读取而非拆分 msgId；未读数过户改为 Redis 原子 `hincrby`/`INCRBY` + 定期补偿对账；会话未读数更新用单条 SQL 原子 `unread_count = unread_count + n`。

---

## P2（中）

### G3-7　搜索高亮为空串、参数弃用 + 启用高亮后存在 XSS
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageSearchService.java:178-198`（`convertToSearchResult` 调 `highlightKeyword(content, "")`）、`L200-204`（`content.replace(keyword, "<em>" + keyword + "</em>")`）、`L167-176`（参数弃用见 G3-1）
- 维度：bug + enterprise（XSS）
- 严重级：**P2**
- 问题描述：高亮以**空字符串**调用 → `keyword.isEmpty()` 直接返回原文 → 高亮功能从未生效（死代码）；而一旦修复为传入真实 keyword，`content.replace(keyword, "<em>…</em>")` 会把用户输入原样拼入 HTML，前端若 `v-html` 渲染结果即反射型 XSS（`keyword = <script>…`）。
- 修复建议：删除高亮死代码或改为在 DTO 中携带 `keyword` 由前端安全高亮；若后端必须高亮，先对 keyword/content 做 HTML 转义再拼接，且前端禁用 v-html。

### G3-8　搜索分页总数硬编码 100，时间窗条件与排序字段不一致
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageSearchService.java:163-165`（`countSearchResults` 直接 `return 100`）、`L153-160`（`create_time >=/<=` 过滤 + `orderByDesc("send_time")`）
- 维度：bug（正确性）+ perf（分页）
- 严重级：**P2**
- 问题描述：总数恒为 100：超过 100 条的结果分页无法翻页、不足 100 条时前端分页器显示错位；时间窗过滤用 `create_time` 而排序用 `send_time`，两条时间线混用导致边界结果漂移/漏条（如批量导入消息 create_time 与 send_time 相差大时）。
- 修复建议：`count` 用与查询完全一致的 where 条件真实 `COUNT(*)`（配合 `SQL_CALC_FOUND_ROWS` 或 CTE）；统一时间列（建议全部 `send_time`）。

### G3-9　收藏重复点击并发竞态，唯一键冲突抛 500 而非幂等
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImFavoriteApplicationServiceImpl.java:48-50`（先 `countByUserIdAndMsgId` 再 L85 `insert`，非原子）；`db/migration/20260913_im_message_favorite.sql`（`uk_im_fav_user_msg UNIQUE(user_id, msg_id)`）
- 维度：bug（并发）
- 严重级：**P2**
- 问题描述：表已有唯一索引，但代码先查后插的 check-then-act 在并发双击/双端同时收藏时，两个事务都通过 count=0 检查，后 insert 的抛 `DuplicateKeyException` → 用户看到 500；且未捕获该异常做幂等返回。
- 修复建议：去掉预检查，直接 insert 并捕获 `DuplicateKeyException` 返回幂等 true；或改用 `INSERT … ON CONFLICT (user_id, msg_id) DO NOTHING`。

### G3-10　群成员缓存命中后仍回源全量查询，成员变更循环内逐条失效缓存
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImGroupApplicationServiceImpl.java:123-150`（`getGroupMembers` 缓存命中后仍查库并回写，缓存仅省了 ID 查询）、`L198-247`（`appendGroupUser` 循环内逐成员调缓存失效）
- 维度：perf
- 严重级：**P2**
- 问题描述：热点群成员列表接口每次请求都触达 DB（群聊常用路径）；批量拉人场景 N 个成员产生 N 次 cache evict（每次 TTL 重建风暴），且 evict 失败无告警。
- 修复建议：缓存命中直接返回（cache-aside 正确姿势），回源更新仅在 miss 时；批量成员写入合并为**一次 bulk insert + 一次 cache evict**；evict 用 Redis pipeline/`unlink` 并统计失败率。

### G3-11　消息计数统计 GET+DEL 非原子，多实例丢计数
- 文件：`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/cache/ImCachePreheatScheduler.java:190-208`（`getAndResetMessageCount`：先 `get` 后 `delete`，两跳非原子）
- 维度：perf（正确性）
- 严重级：**P2**
- 问题描述：多实例部署下两个实例同时 get→del，一个实例取到 0 → 消息量统计/预热桶分配中断；应使用 Lua `GETDEL`（Redis 6.2+）原子取删。
- 修复建议：`redisTemplate.execute(new DefaultRedisScript<>(GETDEL))` 或 Lua 原子脚本；统计精度按「至少一次不丢」设计（取删后失败重放）。

### G3-12　会话删除接口 type 参数被丢弃，群聊会话删除静默无效
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImSessionController.java:82-92`（`deleteSession` 调 `sessionService.removeSession(toUserId)` 单参）；`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImSessionApplicationService.java:20-23`（单参 default 固定委托 `removeSession(toUserId, "friend")`）
- 维度：bug（正确性）
- 严重级：**P2**
- 问题描述：接口签名支持 `type`（friend/group），Controller 却丢弃 `type` 调用单参默认方法 → **永远按 friend 处理**：删除群会话时找不到 friend 键则静默 no-op，前端误以为删除成功；单参 default 方法本身是「隐藏分支」反模式。
- 修复建议：Controller 显式传 `type` 给双参方法；删除单参 default（或在接口层废弃并加编译期提示）。

### G3-13　getUsersInfo 循环 N+1 查询
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImSessionController.java:243-249`
- 维度：perf
- 严重级：**P2**
- 问题描述：for 循环内逐 userId 调用户信息服务查库（或分别走一次缓存 RTT），会话列表页典型 20-50 个用户 → 20-50 次 RTT。
- 修复建议：批量 `selectBatchIds` / `mget` 一次取回并本地兜底缓存。

### G3-14　限流注释称滑动窗口，实现为固定窗口；waitSeconds 被忽略
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSecurityUtil.java:313-354`（`isRateLimited`：`INCR + EXPIRE` 固定窗口；L3xx `waitSeconds` 参数未参与计算）
- 维度：bug（正确性/降级）
- 严重级：**P2**
- 问题描述：固定窗口在窗口边界允许 2 倍突发（如 60s 内前 59s 用满+后 1s 再满），与注释宣称的滑动窗口行为不符；`waitSeconds` 参数形同虚设 → 依赖方（429 重试策略）拿不到真实等待时间。
- 修复建议：实现真滑动窗口（zset 或 Redis 漏斗/令牌桶，如 `RedisRateLimiter`/Lua 脚本），或在注释与契约中明确固定窗口语义；`waitSeconds` 按窗口剩余时间真实计算并随 429 返回 `Retry-After`。

### G3-15　分布式锁解锁不可靠：锁映射 Hash 1 小时过期导致 unlock 失效，且未按 value 校验释放
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImSecurityUtil.java:139-201`（`tryLock/unlock(lockValue)`：锁记录于 1 小时过期的 Hash，锁持有未到期即被 TTL 清掉；unlock 仅比对 value 后删——需确认）
- 维度：bug（并发/资源）
- 严重级：**P2**
- 问题描述：长时间业务（>1h）持锁期间锁映射被 TTL 清理，随后的 `unlock` 删除空键失败 → 锁永远无法正确释放/续约；并发下若锁管理器未校验 value（属于另持有者），可能误删他人锁，破坏互斥。
- 修复建议：锁 value=UUID，unlock 用 Lua `if redis.call("get",k)==ARGV[1] then return redis.call("del",k) end` 原子校验删除；持锁超过阈值的任务实现看门狗续约；锁 TTL 独立于业务时长。

### G3-16　RateLimiterAspect 在非 Web 上下文 NPE
- 文件：`flowengine-common/flowengine-common-ratelimit/src/main/java/org/flowengine/common/ratelimit/aspect/RateLimiterAspect.java:82-111`（`getCombineKey` 用 `ServletUtils.getRequest()`）
- 维度：bug（健壮性）+ enterprise（职责）
- 严重级：**P2**
- 问题描述：切面限流注解被非 HTTP 入口（定时任务/内部调用）触发时 `getRequest()` 返回 null → NPE 且掩盖业务异常；且该切面属于 common 模块却被 IM 安全工具间接复用，耦合面失控。
- 修复建议：`getRequest()` 判空降级（无 Web 上下文时跳过限流或按调用方 key）；限流 key 抽象 `KeyResolver` 策略。

### G3-17　注意力主键用 System.currentTimeMillis()，高并发碰撞覆盖
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImAttentionApplicationService.java:58-66`（`addAttentionWithId` 主键 `System.currentTimeMillis()`）；`flowengine-im-infrastructure/src/main/java/org/flowengine/im/infrastructure/repository/ImAttentionRepositoryImpl.java:29-43`（`save` 先 `selectById` 判存在 → 同主键走更新覆盖）
- 维度：bug（并发/数据一致性）
- 严重级：**P2**
- 问题描述：同一毫秒两次关注/两用户同时关注 → 主键碰撞：后者 `selectById` 命中前者记录，走 update **覆盖**前者（把 A 的关注改成 B），数据丢失且无唯一约束兜底（`im_attention` 需确认唯一键，若仅主键即放大）；另无「重复关注校验」的幂等语义。
- 修复建议：主键改用 DB 自增/Snowflake/UUID；关注关系表加 `UNIQUE(from_user_id, to_user_id)`，业务用 `INSERT … ON CONFLICT DO NOTHING` 实现幂等。

### G3-18　禁用（status=0）敏感词仍被加载并生效
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImSensitiveWordManagementService.java:28-50`（`loadSensitiveWordsFromDatabase` 调 `selectList(null)` 全量加载，未过滤 `status=0`）
- 维度：bug（正确性）+ enterprise（敏感词正确性）
- 严重级：**P2**
- 问题描述：DDL（`sql/im_sensitive_word.sql`）明确 `status: 0-禁用 1-启用`，初始化的 `ImSensitiveWordConfigInitializer` 启动时全量加载 → 被管理员禁用的词（如误加/临时关停）仍然拦截/替换用户消息，禁用作废；热刷新同样不过滤。
- 修复建议：`selectList(Wrappers.lambdaQuery(ImSensitiveWord.class).eq(ImSensitiveWord::getStatus, 1))`；加载后与缓存中的启用集合并支持按词状态热更新。

### G3-19　敏感词正则表达式 ReDoS 风险，且管理入口匿名可投毒（放大 G3-2）
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImSensitiveWordService.java:173-185`（`isSensitiveWord` 对 `/.../ ` 包裹词直接 `Pattern.matcher(text).find()`，无复杂性约束）；`L210-233`（`addSensitiveWord` 编译缓存，编译失败仅 warn）
- 维度：enterprise（注入防护/可用性）
- 严重级：**P2**
- 问题描述：isRegex=true 的词如 `/(a+)+$/`、`/^(a|aa)+$/ ` 在长文本上可导致指数级回溯 CPU 打满；配合 G3-2 匿名写接口，攻击者可注入恶意正则使整条消息发送链（每消息逐词匹配）卡死/拒绝服务。
- 修复建议：正则词限白名单/限长度，编译后做 ReDoS 静态检测（如 safe-regex）或改用非回溯引擎（RE2J/Google re2j）；拒绝含嵌套量词/回溯量词组合的正则；管理接口加鉴权（G3-2）。

### G3-20　敏感词子串匹配误杀（"广告牌"命中"广告"）
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImSensitiveWordService.java:180-183`（`text.contains(word)`）、`L197-200`（`text.replace(word, …)`）
- 维度：enterprise（敏感词正确性）
- 严重级：**P2**
- 问题描述：无词边界/分词，纯子串匹配：词"广告"会命中"广告牌/广告位"，词"公安"命中"公关安全"等，正常业务文本被误替换为 `***`；替换后长度变化导致词表中更短词错位，影响内容正确性。
- 修复建议：引入分词（如 IK/jieba）或正则词边界（`(?<![\u4e00-\u9fa5\w])word(?![\u4e00-\u9fa5\w])`）；同义词/变体统一归一化后匹配；替换用等长掩码防上下文错位。

---

## P3（低）

### G3-21　敏感词过滤每请求全量遍历词表并反复全文替换，词库大时 O(W×N) 热点路径劣化
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImSensitiveWordService.java:124-141`（`filterSensitiveWord` 每次全量排序 + 逐词 `text.replace`）
- 维度：perf
- 严重级：P3
- 问题描述：消息发送高频路径上，每词一次全文本 replace（字符串重建），W 个词 × N 长度 → 词库数百条时单条消息过滤成本显著；排序每次重做。
- 修复建议：预排序一次存缓存原子引用；用 Aho-Corasick 多模式匹配一遍扫描替换（或 DFA 敏感词树）；过滤结果做可命中缓存（仅词表变更时失效）。

### G3-22　敏感词表无唯一约束、无数量上限，管理接口可重复/无限插入
- 文件：`sql/im_sensitive_word.sql`（`im_sensitive_word` 无 UNIQUE(word)，仅 category/status 索引）；`ImSensitiveWordManagementService`（直接 insert）
- 维度：enterprise（数据质量）+ minimal
- 严重级：P3
- 问题描述：重复词条反复插入使 filter 重复匹配；词表无上限配合 G3-21 指数放大内存与 CPU。
- 修复建议：`UNIQUE(category, word)`；入库前去重，词库总量加阈值告警（如 >5k 条告警）。

### G3-23　缓存预热组件死代码与失效统计占位符
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/cache/ImCacheWarmUpService.java:218-231`（`adjustWarmBucket`/`WARM_MASK` 无调用方）、`L202-204`（`log.info("…{:.2f}…")` SLF4J 不识别 `{:.2f}`，统计值永不渲染）
- 维度：minimal（死代码）
- 严重级：P3
- 问题描述：预热桶调节逻辑从未被调度器触发（死代码 + 掩码魔法值）；WarmUp 完成率日志因占位符写错永远不显示数值，可观测性失效。
- 修复建议：删除未使用分支或接入真实调度；占位符改 `{}` 并格式化入参。

### G3-24　ImSessionController.sessionTag() 死代码
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImSessionController.java:269`（`private static long sessionTag()`）
- 维度：minimal（死代码）
- 严重级：P3
- 问题描述：方法定义后全文件无调用（grep 仅 1 处出现），残留无用私有方法。
- 修复建议：删除。

### G3-25　上传校验顺序冗余 + 视频大小上限与兜底校验冲突、语音无显式大小上限
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImVideoMessageServiceImpl.java:42,49`（先 `FileSecurityValidator.validate(file)` 再判 `file == null`，validate 内部 L527 已判空；随后 100MB 体积校验）与 `flowengine-im-application/src/main/java/org/flowengine/application/im/service/impl/ImVoiceMessageServiceImpl.java:40`（仅兜底校验，无显式大小上限）
- 维度：minimal（冗余/死代码）+ bug（边界）
- 严重级：P3
- 问题描述：外层判空是 validate 内部判空后的冗余分支（死代码/防御顺序反直觉）；视频的 100MB 上限依赖 `FileSecurityValidator.DEFAULT_MAX_FILE_SIZE`（单参重载）在先——若默认上限 < 100MB 则视频 100MB 分支不可达（注释与实际矛盾）；语音完全没有独立大小上限，行为随全局默认值漂移。
- 修复建议：删外层判空，显式传视频/语音各自 `MAX_BYTES` 给 validate 双参重载，删除矛盾的 100MB 后置校验；统一在配置集中管理。

### G3-26　群成员缓存依赖全局 @Primary RedisTemplate 的隐式序列化契约
- 文件：`flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImGroupMemberCacheService.java:32`（注入 `RedisTemplate<String, Object>` 无 `@Qualifier`）；对照 `flowengine-common/flowengine-common-redis/.../RedisConfig.java:118-141`（@Primary JSON 模板，注释自述 2026-09-04 曾因与 HttpClientConfig 同名覆盖引发序列化强转 bug）
- 维度：enterprise（可维护性）+ minimal
- 严重级：P3
- 问题描述：注入依赖全局 @Primary 而非本模块 `@Qualifier("imRedisTemplate")`，序列化契约隐式；历史已发生一次同名 bean 覆盖事故（注释自证），此类问题无编译器/测试防线。
- 修复建议：统一 `@Qualifier("imRedisTemplate")` + 模块内 `@Bean` 隔离；对缓存 key/value 序列化加集成测试断言 JSON 可读。

### G3-27　搜索结果 sessionType 硬编码 "private"，群消息展示错位
- 文件：`flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImMessageSearchService.java:184`（`convertToSearchResult` 恒置 `"private"`）
- 维度：bug（正确性）
- 严重级：P3
- 问题描述：群聊消息搜索结果前端按 private 渲染（缺群名/群头像回退逻辑），展示层错位；同时 L193 时间换算用 `Instant.from` 依赖固定 +8 时区硬编码。
- 修复建议：从消息 `chat_type/session_id` 映射真实类型并带出群信息；时间转换用系统时区或统一 UTC 毫秒。

---

## 未发现问题的维度

- 四维（bug / perf / minimal / enterprise）均有发现，无「未发现」维度。
- 相对健康项（对照）：`ImFavoriteApplicationServiceImpl.assertCanAccess`（L155-166）正确执行了群成员/私聊双方校验（正面案例，修复 G3-1 时可直接复用该模式）；`ImSecurityUtil` 的加密/脱敏工具函数无明显越权路径。

## 统计

- 发现总数：**27**（P0×2、P1×4、P2×14、P3×7）
- Top 风险集群：①搜索越权（G3-1）与敏感词匿名管理（G3-2）构成两个可直接利用的 P0 入口；②`im_group_member` 表结构漂移（G3-3）使群成员/退群/禁言链路大面积 SQL 报错或语义失效，并连带 G3-4 禁言静默坏；③已读回执计数口径错乱（G3-6）影响核心体验数据。