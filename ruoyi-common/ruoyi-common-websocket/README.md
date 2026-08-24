# WebSocket 高稳定性改造文档

## 📋 改造概述

本次改造完成了 WebSocket 的 10 项稳定性和安全性增强，解决了多标签页互踢、心跳不完善、缺乏限流等问题。

---

## ✅ 已完成的 10 项改进

### 后端改进（7 项）

1. **多标签页不互踢（userId + instanceId 多连接）**
   - 从 `Map<userId, session>` 改为 `Map<userId, Map<instanceId, SessionMetadata>>`
   - 同用户多标签页共存，同标签页重连时替换旧连接

2. **心跳机制完善（服务端主动 Ping + 超时清理）**
   - 每 30 秒服务端主动发送 Ping
   - 每 60 秒清理超时连接（默认 180 秒未响应）
   - 自动处理 Ping/Pong 协议

3. **连接限流器（防止恶意连接/DDoS）**
   - 全局最大连接数：10000
   - 单用户最大连接数：10
   - 单 IP 最大连接数：20
   - 连接频率限制：每分钟最多 10 次

4. **集群路由支持（Redis 存储 session 路由信息）**
   - 每个连接注册到 Redis（userId + instanceId + serverId）
   - 跨节点消息通过 Redis 发布订阅路由

5. **消息发送重试机制**
   - 最多重试 3 次，每次间隔 100ms
   - `synchronized (session)` 防止并发发送冲突
   - 失败后自动清理失效会话

6. **异常处理增强**
   - 主动关闭异常连接
   - 清理会话映射、Redis 路由、限流计数
   - 记录详细异常日志

7. **监控和统计**
   - 实时统计：连接数、消息数、失败数、超时数等
   - 每分钟自动打印统计信息
   - 日志包含完整上下文

### 前端改进（3 项）

8. **全局 WebSocket 单例管理**
   - `src/utils/websocket.ts` 维护全局连接
   - 避免同一标签页重复建连

9. **标签页实例 ID（instanceId）**
   - `sessionStorage` 存储，每标签页独立
   - 与后端 `userId + instanceId` 对应

10. **IM 复用全局连接**
    - `useImWebSocket.ts` 不再重复创建连接
    - 统一使用 `/resource/websocket` 端点

---

## 📦 核心文件清单

### 后端核心文件

```
ruoyi-common/ruoyi-common-websocket/src/main/java/org/dromara/common/websocket/
├── config/
│   ├── WebSocketConfig.java                    # 配置类（启用定时任务）
│   └── properties/WebSocketProperties.java     # 配置属性
├── constant/
│   └── WebSocketConstants.java                 # 常量（新增 INSTANCE_ID_KEY）
├── dto/
│   ├── SessionMetadata.java                    # 会话元数据（心跳、serverId）
│   ├── SessionRouteInfo.java                   # 集群路由信息
│   └── WebSocketMessageDto.java                # 消息 DTO
├── handler/
│   └── PlusWebSocketHandler.java               # 连接生命周期管理
├── holder/
│   └── WebSocketSessionHolder.java             # 多连接管理（核心）
├── interceptor/
│   └── PlusWebSocketInterceptor.java           # 握手拦截（instanceId 校验、限流）
├── limiter/
│   └── WebSocketConnectionLimiter.java         # 连接限流器
├── monitor/
│   └── WebSocketMonitor.java                   # 监控统计
├── task/
│   └── WebSocketHeartbeatTask.java             # 心跳和超时清理定时任务
└── utils/
    ├── ServerIdUtils.java                      # 服务器实例 ID
    └── WebSocketUtils.java                     # 消息发送和集群路由
```

### 前端核心文件

```
ruoyi-plus-soybean-master/src/
├── utils/
│   └── websocket.ts                            # 全局 WebSocket 管理（新增 instanceId）
└── views/_business/im/im/composables/
    └── useImWebSocket.ts                       # IM 复用全局连接
```

---

## ⚙️ 配置说明

### application.yml 配置

```yaml
websocket:
  enabled: true                    # 是否启用 WebSocket
  path: /resource/websocket        # WebSocket 路径
  allowedOrigins: '*'              # 允许的跨域来源
  heartbeatInterval: 60            # 心跳间隔（秒），服务端主动发送 Ping
  connectionTimeout: 180           # 超时阈值（秒），超过此时间未响应则清理
  requireInstanceId: false         # 是否强制客户端传 instanceId（false 时服务端自动生成）
```

### 限流器参数（代码中可调整）

`WebSocketConnectionLimiter.java`：

```java
MAX_GLOBAL_CONNECTIONS = 10000      // 全局最大连接数
MAX_USER_CONNECTIONS = 10           // 单用户最大连接数
MAX_IP_CONNECTIONS = 20             // 单 IP 最大连接数
MAX_CONNECTIONS_PER_MINUTE = 10     // 每分钟最多连接次数
```

### 重试参数（代码中可调整）

`WebSocketUtils.java`：

```java
int maxRetries = 3;                 // 最多重试次数
int retryDelay = 100;               // 重试间隔（毫秒）
```

---

## 🔌 前端接入方式

### 1. 全局 WebSocket（推荐）

```typescript
import { initWebSocket, closeWebSocket } from '@/utils/websocket';

// 初始化（自动带上 instanceId）
const { status, data, send, close } = initWebSocket('/resource/websocket');

// 监听消息
watch(data, (message) => {
  console.log('收到消息:', message);
});

// 发送消息
send('Hello Server');

// 关闭连接
close();
```

### 2. IM 模块（复用全局连接）

```typescript
import { useImWebSocket } from './composables/useImWebSocket';

const { status, data, send } = useImWebSocket();

// 自动复用全局连接，不会重复建连
```

### 3. instanceId 说明

- **自动生成**：前端 `sessionStorage` 存储，每标签页独立
- **URL 参数**：`/resource/websocket?Authorization=Bearer xxx&clientid=xxx&instanceId=xxx`
- **服务端校验**：非法或缺失时服务端自动生成 UUID

---

## 📊 监控和日志

### 日志示例

**连接建立：**
```
[connect] sessionId: abc123, userId: 1, userType: sys_user, instanceId: uuid-xxx, serverId: 192.168.1.100_12345678, 
limiter: global=5/10000, users=3, ips=2, 
monitor: current=5, total=120, sent=1500, received=800, sendFail=2, transportErr=1, heartbeatTimeout=3, rateLimitReject=0
```

**连接断开：**
```
[disconnect] sessionId: abc123, userId: 1, userType: sys_user, instanceId: uuid-xxx, status: NORMAL, 
limiter: global=4/10000, users=2, ips=2, 
monitor: current=4, total=120, sent=1500, received=800, ...
```

**限流拒绝：**
```
[Limiter] 用户连接数已达上限: userId=1, count=10
WebSocket 连接被限流拒绝: userId=1, ip=192.168.1.200
```

**心跳超时：**
```
清理超时会话: userId=1, instanceId=uuid-xxx
WebSocket 超时清理完成，清理连接数: 3
```

**统计信息（每分钟打印）：**
```
WebSocket 统计信息: current=10, total=500, sent=5000, received=3000, sendFail=5, transportErr=2, heartbeatTimeout=8, rateLimitReject=3
```

### 监控 API（可扩展）

```java
// 获取统计数据
WebSocketMonitor.WebSocketStats stats = WebSocketMonitor.getStats();
System.out.println("当前连接数: " + stats.getCurrentConnections().get());
System.out.println("累计连接数: " + stats.getTotalConnections().get());

// 重置统计（不重置当前连接数）
WebSocketMonitor.resetStats();

// 打印统计
WebSocketMonitor.printStats();
```

---

## 🧪 测试场景

### 1. 多标签页测试

**步骤：**
1. 打开浏览器标签页 A，登录并建立 WebSocket 连接
2. 打开浏览器标签页 B，登录同一账号
3. 观察两个标签页是否都能正常收发消息

**预期结果：**
- ✅ 两个标签页都在线，不互踢
- ✅ 服务端日志显示同一 userId 有两个不同的 instanceId
- ✅ 向该用户推送消息时，两个标签页都能收到

### 2. 刷新页面测试

**步骤：**
1. 建立 WebSocket 连接
2. 刷新页面（F5）
3. 观察连接是否正常恢复

**预期结果：**
- ✅ 刷新后自动重连
- ✅ 同一 instanceId 的旧连接被替换
- ✅ 不会出现两条连接

### 3. 心跳超时测试

**步骤：**
1. 建立连接后，断开客户端网络（不关闭浏览器）
2. 等待 3 分钟（超过 connectionTimeout=180 秒）
3. 观察服务端是否清理该连接

**预期结果：**
- ✅ 服务端日志显示"清理超时会话"
- ✅ 监控统计中 heartbeatTimeout 计数增加
- ✅ 当前连接数减少

### 4. 限流测试

**步骤：**
1. 使用脚本快速建立 11 个连接（超过 MAX_USER_CONNECTIONS=10）
2. 观察第 11 个连接是否被拒绝

**预期结果：**
- ✅ 前 10 个连接成功
- ✅ 第 11 个连接握手失败
- ✅ 日志显示"用户连接数已达上限"
- ✅ 监控统计中 rateLimitReject 计数增加

### 5. 消息发送重试测试

**步骤：**
1. 建立连接
2. 在发送消息过程中模拟网络抖动（短暂断网）
3. 观察是否自动重试

**预期结果：**
- ✅ 日志显示"第 1 次重试"、"第 2 次重试"
- ✅ 重试成功后消息正常发送
- ✅ 重试 3 次失败后清理会话

### 6. 集群路由测试

**步骤：**
1. 启动两个服务节点（Node A、Node B）
2. 用户在 Node A 建立连接
3. 从 Node B 向该用户推送消息
4. 观察用户是否能收到消息

**预期结果：**
- ✅ Node B 查询 Redis 路由信息
- ✅ 通过 Redis 发布消息到 Node A
- ✅ Node A 推送给用户
- ✅ 用户正常收到消息

---

## 🔧 故障排查

### 问题 1：多标签页仍然互踢

**可能原因：**
- 前端未传 instanceId，且后端配置 `requireInstanceId=true`
- 前端 instanceId 生成逻辑错误

**排查方法：**
```bash
# 查看日志中的 instanceId
grep "instanceId" logs/sys-console.log

# 检查是否为同一个 instanceId
```

**解决方案：**
- 设置 `requireInstanceId=false`（服务端自动生成）
- 或检查前端 `sessionStorage.getItem('im_client_instance_id')`

### 问题 2：心跳超时未清理

**可能原因：**
- 定时任务未启动
- `connectionTimeout` 配置过大

**排查方法：**
```bash
# 检查定时任务日志
grep "WebSocket 心跳发送完成" logs/sys-console.log
grep "WebSocket 超时清理完成" logs/sys-console.log
```

**解决方案：**
- 确认 `@EnableScheduling` 已启用
- 调整 `connectionTimeout` 参数

### 问题 3：限流不生效

**可能原因：**
- 握手拦截器未调用限流器
- 连接建立/关闭时未更新计数

**排查方法：**
```bash
# 查看限流日志
grep "Limiter" logs/sys-console.log
```

**解决方案：**
- 检查 `PlusWebSocketInterceptor.beforeHandshake()` 是否调用 `allowConnection()`
- 检查 `PlusWebSocketHandler` 是否调用 `onConnectionEstablished()` 和 `onConnectionClosed()`

### 问题 4：监控统计不准确

**可能原因：**
- 某些关键点未调用监控方法
- 并发场景下计数器更新丢失

**排查方法：**
```bash
# 查看监控日志
grep "monitor:" logs/sys-console.log
```

**解决方案：**
- 使用 `AtomicLong` 保证线程安全（已实现）
- 检查所有关键点是否都调用了 `WebSocketMonitor.recordXxx()`

---

## 📈 性能优化建议

### 1. 调整限流参数

根据实际业务场景调整：

```java
// 高并发场景
MAX_GLOBAL_CONNECTIONS = 50000
MAX_USER_CONNECTIONS = 20
MAX_IP_CONNECTIONS = 50

// 低并发场景
MAX_GLOBAL_CONNECTIONS = 5000
MAX_USER_CONNECTIONS = 5
MAX_IP_CONNECTIONS = 10
```

### 2. 调整心跳间隔

```yaml
# 高频心跳（更快检测断线，但增加网络开销）
heartbeatInterval: 30
connectionTimeout: 90

# 低频心跳（减少网络开销，但检测延迟）
heartbeatInterval: 120
connectionTimeout: 360
```

### 3. Redis 路由 TTL

```java
// WebSocketUtils.registerSessionRoute()
RedisUtils.setCacheObject(key, route, Duration.ofMinutes(5));  // 默认 5 分钟

// 可根据心跳间隔调整
Duration.ofSeconds(connectionTimeout + 60)  // 超时时间 + 缓冲
```

### 4. 监控数据持久化（可扩展）

```java
// 定期将监控数据写入数据库或时序数据库
@Scheduled(fixedRate = 300000)  // 每 5 分钟
public void persistStats() {
    WebSocketMonitor.WebSocketStats stats = WebSocketMonitor.getStats();
    // 写入数据库...
}
```

---

## 🚀 后续扩展方向

1. **监控面板**：开发 Web 界面实时展示监控数据
2. **告警机制**：连接数/失败率超过阈值时发送告警
3. **消息队列**：大量消息时使用 MQ 削峰
4. **分布式 Session**：支持更复杂的集群拓扑
5. **压测报告**：提供性能基准测试数据

---

## 📞 技术支持

如有问题，请查看：
- 日志文件：`logs/sys-console.log`
- 监控统计：每分钟自动打印
- 本文档：故障排查章节

---

**改造完成时间：** 2025-05-15  
**改造人员：** 陈伟华  
**版本：** v1.0
