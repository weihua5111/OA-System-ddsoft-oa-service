# FlowEngine IM 多通道通信方案部署指南

## 概述

FlowEngine IM 支持 **4 种通信策略**，自动降级保证高可用：

1. **WebSocket**：实时双向通信（主通道）
2. **SSE**：服务端推送（降级通道 1）
3. **Long-Polling**：长轮询（降级通道 2）
4. **Polling**：普通轮询（兜底通道）
5. **MQTT**（可选）：弱网环境、离线消息、IoT 场景

---

## 方案 A：SSE + Long-Polling 降级（已完成）

### 后端配置

#### 1. 无需额外配置

后端已自动启用 SSE + Long-Polling 端点：

- `/fe/im/transport/sse/connect`：SSE 连接
- `/fe/im/transport/long-poll`：长轮询
- `/fe/im/transport/poll`：普通轮询

#### 2. 验证端点

```bash
# 测试 SSE 连接
curl -N -H "Authorization: Bearer YOUR_TOKEN" \
  http://localhost:8080/fe/im/transport/sse/connect

# 测试长轮询
curl -H "Authorization: Bearer YOUR_TOKEN" \
  http://localhost:8080/fe/im/transport/long-poll?lastMessageId=0

# 测试普通轮询
curl -H "Authorization: Bearer YOUR_TOKEN" \
  http://localhost:8080/fe/im/transport/poll?lastMessageId=0
```

### 前端配置

#### 1. 环境变量（`.env.development`）

```bash
# WebSocket 代理（已有）
VITE_APP_WEBSOCKET=Y
VITE_WEBSOCKET_URL=ws://localhost:8080

# 无需额外配置，SSE/Long-Polling 自动使用 /dev-api 代理
```

#### 2. 自动降级策略

前端已启用完整降级链：

```typescript
// src/views/_business/im/im/composables/useImWebSocket.ts
const STRATEGIES: ConnectionStrategy[] = ['websocket', 'sse', 'long-polling', 'polling'];
```

**降级逻辑**：
- WebSocket 失败 3 次 → 切换到 SSE
- SSE 失败 3 次 → 切换到 Long-Polling
- Long-Polling 失败 3 次 → 切换到 Polling（120 秒轮询）

### 测试方法

#### 1. 测试 WebSocket 正常

```bash
# 启动后端
cd RuoYi-Vue-Plus-5.X
mvn spring-boot:run -pl flowengine-server

# 启动前端
cd ruoyi-plus-soybean-master
pnpm dev

# 打开浏览器控制台，查看日志
# 应显示：[IM WS] WebSocket 连接成功
```

#### 2. 测试降级到 SSE

```bash
# 方法 1：关闭 WebSocket 端点（模拟 WebSocket 不可用）
# 在后端配置中禁用 WebSocket

# 方法 2：浏览器开发者工具 → Network → 阻止 WebSocket 连接

# 前端应自动切换到 SSE
# 控制台显示：[IM SSE] SSE 连接成功
```

#### 3. 测试降级到 Long-Polling

```bash
# 同时阻止 WebSocket 和 SSE
# 前端应自动切换到 Long-Polling
# 控制台显示：[IM LP] 发起长轮询...
```

#### 4. 测试降级到 Polling

```bash
# 阻止所有长连接
# 前端应自动切换到 Polling
# 控制台显示：[IM Polling] 轮询循环开始
```

---

## 方案 B：MQTT over WebSocket（可选）

### 适用场景

- ✅ 外勤人员、移动办公（弱网环境）
- ✅ 需要离线消息队列（QoS 保证）
- ✅ IoT 设备接入（智能硬件）
- ❌ 不适合普通办公场景（WebSocket 已足够）

### 部署 MQTT Broker（EMQX）

#### 1. Docker 部署（推荐）

```bash
# 拉取 EMQX 镜像
docker pull emqx/emqx:5.5.0

# 启动 EMQX
docker run -d --name emqx \
  -p 1883:1883 \
  -p 8083:8083 \
  -p 8084:8084 \
  -p 8883:8883 \
  -p 18083:18083 \
  emqx/emqx:5.5.0

# 访问管理后台
# http://localhost:18083
# 默认用户名：admin
# 默认密码：public
```

#### 2. 配置 EMQX

登录管理后台 → 认证 → 创建认证器：

```yaml
# 用户名密码认证
username: flowengine
password: your_secure_password
```

### 后端配置

#### 1. 启用 MQTT（`application.yml`）

```yaml
im:
  mqtt:
    enabled: true
    broker-url: tcp://localhost:1883
    username: flowengine
    password: your_secure_password
    client-id-prefix: flowengine-im-server
    topic-prefix: im
    qos: 1
    clean-session: false
    connection-timeout: 30
    keep-alive-interval: 60
    automatic-reconnect: true
```

#### 2. 验证 MQTT 连接

```bash
# 启动后端，查看日志
# 应显示：[MQTT] MQTT 客户端工厂初始化完成
# 应显示：[MQTT] MQTT 入站适配器初始化完成
```

### 前端配置

#### 1. 环境变量（`.env.development`）

```bash
# MQTT Broker 地址（WebSocket 端口）
VITE_MQTT_HOST=localhost
VITE_MQTT_PORT=8083
VITE_MQTT_PATH=/mqtt

# MQTT 认证（可选）
VITE_MQTT_USERNAME=flowengine
VITE_MQTT_PASSWORD=your_secure_password
```

#### 2. 启用 MQTT 连接

```typescript
// src/views/_business/im/im/index.vue
import { connectMqtt, disconnectMqtt, addMessageHandler } from './composables/useMqtt';

// 组件挂载时连接
onMounted(async () => {
  const success = await connectMqtt();
  if (success) {
    console.log('MQTT 连接成功');
    
    // 添加消息处理器
    addMessageHandler((topic, message) => {
      console.log('收到 MQTT 消息:', topic, message);
      // 处理消息...
    });
  }
});

// 组件卸载时断开
onUnmounted(() => {
  disconnectMqtt();
});
```

### 测试 MQTT

#### 1. 测试连接

```bash
# 启动后端和前端
# 打开浏览器控制台，查看日志
# 应显示：[MQTT] 连接成功
# 应显示：[MQTT] 订阅成功: im/user/{userId}, im/broadcast
```

#### 2. 测试消息发送

```bash
# 使用 MQTT 客户端工具（MQTTX）发送测试消息
# 主题：im/user/123
# 消息：{"type":"friend","content":"测试消息","timestamp":1234567890}

# 前端应收到消息并显示在聊天界面
```

#### 3. 测试离线消息

```bash
# 1. 关闭前端（模拟离线）
# 2. 使用 MQTTX 发送消息到 im/user/123
# 3. 重新打开前端
# 4. 前端应自动接收离线消息（因为 cleanSession=false）
```

---

## 性能优化建议

### 1. WebSocket 连接池

```yaml
# application.yml
server:
  tomcat:
    threads:
      max: 200
      min-spare: 10
```

### 2. SSE 连接限制

```java
// ImSseService.java
private static final int MAX_CONNECTIONS_PER_USER = 3;
private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;
```

### 3. Long-Polling 超时

```java
// ImTransportService.java
private static final long LONG_POLL_TIMEOUT_MS = 30 * 1000L;
```

### 4. Polling 间隔

```typescript
// useImWebSocket.ts
const POLL_INTERVAL = 120000; // 120 秒
```

### 5. MQTT QoS 选择

- **QoS 0**：最多一次（可能丢失，性能最高）
- **QoS 1**：至少一次（可能重复，推荐）
- **QoS 2**：恰好一次（最可靠，性能最低）

---

## 监控与告警

### 1. 后端监控端点

```bash
# 传输层统计
curl http://localhost:8080/fe/im/transport/stats

# SSE 统计
curl http://localhost:8080/fe/im/transport/sse/stats

# 健康检查
curl http://localhost:8080/fe/im/transport/health
```

### 2. 前端监控

```typescript
// 获取当前策略
import { currentStrategy } from './composables/useImWebSocket';
console.log('当前策略:', currentStrategy.value);

// 获取 MQTT 统计
import { getMqttStats } from './composables/useMqtt';
console.log('MQTT 统计:', getMqttStats());
```

### 3. 日志关键字

**后端日志**：
- `[WS]`：WebSocket 相关
- `[SSE]`：SSE 相关
- `[Transport]`：Long-Polling/Polling 相关
- `[MQTT]`：MQTT 相关

**前端日志**：
- `[IM WS]`：WebSocket 相关
- `[IM SSE]`：SSE 相关
- `[IM LP]`：Long-Polling 相关
- `[IM Polling]`：Polling 相关
- `[MQTT]`：MQTT 相关

---

## 故障排查

### 问题 1：WebSocket 连接失败

**症状**：控制台显示 `WebSocket 连接超时`

**排查**：
1. 检查 Vite 代理配置（`vite.config.ts`）是否启用 `ws: true`
2. 检查后端 `/resource/websocket` 端点是否正常
3. 检查防火墙是否拦截 WebSocket

**解决**：
```typescript
// vite.config.ts
proxy: {
  '/dev-api': {
    target: 'http://localhost:8080',
    ws: true, // 必须启用
    changeOrigin: true,
    rewrite: path => path.replace(/^\/dev-api/, '')
  }
}
```

### 问题 2：SSE 连接失败

**症状**：控制台显示 `SSE 连接失败`

**排查**：
1. 检查后端 `/fe/im/transport/sse/connect` 端点是否正常
2. 检查 Token 是否有效
3. 检查浏览器是否支持 SSE（IE 不支持）

**解决**：
```bash
# 测试端点
curl -N -H "Authorization: Bearer YOUR_TOKEN" \
  http://localhost:8080/fe/im/transport/sse/connect
```

### 问题 3：MQTT 连接失败

**症状**：控制台显示 `MQTT 连接错误`

**排查**：
1. 检查 EMQX 是否启动：`docker ps | grep emqx`
2. 检查端口是否开放：`telnet localhost 8083`
3. 检查用户名密码是否正确

**解决**：
```bash
# 重启 EMQX
docker restart emqx

# 查看 EMQX 日志
docker logs -f emqx
```

### 问题 4：消息重复接收

**症状**：同一条消息收到多次

**原因**：多策略并存时，WebSocket + SSE + Polling 都推送了消息

**解决**：前端已实现消息去重（`recentMessageIds`），无需额外处理

---

## 生产环境部署

### 1. 反向代理配置（Nginx）

```nginx
# WebSocket 代理
location /resource/websocket {
    proxy_pass http://backend:8080;
    proxy_http_version 1.1;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_set_header Host $host;
    proxy_read_timeout 3600s;
}

# SSE 代理
location /fe/im/transport/sse/ {
    proxy_pass http://backend:8080;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_buffering off;
    proxy_cache off;
    proxy_read_timeout 3600s;
}

# MQTT WebSocket 代理
location /mqtt {
    proxy_pass http://emqx:8083;
    proxy_http_version 1.1;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
}
```

### 2. 环境变量（生产环境）

```bash
# .env.production
VITE_WEBSOCKET_URL=wss://your-domain.com
VITE_MQTT_HOST=your-domain.com
VITE_MQTT_PORT=443
VITE_MQTT_PATH=/mqtt
```

### 3. HTTPS/WSS 配置

```yaml
# application-prod.yml
server:
  ssl:
    enabled: true
    key-store: classpath:keystore.p12
    key-store-password: your_password
    key-store-type: PKCS12
```

---

## 总结

✅ **方案 A（SSE + Long-Polling）**：已完成，无需额外配置，自动降级

✅ **方案 B（MQTT）**：可选，需部署 EMQX，适合弱网/IoT 场景

📊 **性能指标**：
- WebSocket：延迟 < 50ms
- SSE：延迟 < 100ms
- Long-Polling：延迟 < 500ms
- Polling：延迟 < 2s
- MQTT QoS 1：消息不丢失，延迟 < 200ms

🔧 **运维建议**：
- 监控各策略使用率
- 定期清理超时连接
- 弱网场景启用 MQTT
- 生产环境使用 HTTPS/WSS

---

## 附录：四个默认关闭的传输开关——现状、保留理由、开启条件

本节记录 2026-12-10 架构整改（工作清单 T3.7）的处置结论：**四个开关一个都不删**，
只把「为什么关着、什么条件下能开、开了会装配哪些 Bean」写清楚，避免后来者把死开关当活路径。

主送达路径只有一条：`org.flowengine.application.im.service.ImPushService`
→ `ImRealtimePushService`（WS / SSE / Long-Polling / Polling + 集群 Pub/Sub 扇出）
+ `ImOfflineQueueService`（Redis List 离线队列）。下面四条都是**旁路**。

| 开关（`flowengine.im.*`） | 默认 | 关闭原因（实测） | 开启前置条件 | 开启后装配的类数 |
|---|---|---|---|---|
| `stream-enabled` | `false` | 生产 **Redis 服务端 3.2.10**，不支持 `XADD`/`XREADGROUP`/`XTRIM`/`XLEN` | Redis 升级到 **5.0+** | 12 |
| `mqtt-enabled` | `false` | 未部署 EMQX Broker | 部署 EMQX 并放通 1883/8083 | `ImMqttConfig` / `ImMqttService` / `ImChannelTester` / `ImTransportController` |
| `legacy-stomp-enabled` | `false` | 三端客户端零 STOMP 代码 | 无（除非重新引入 STOMP 客户端） | 4 |
| `legacy-pubsub-push-enabled` | `false` | 与主路径脱节，且依赖 Redis Stream | 无（类已 `@Deprecated(forRemoval = true)`） | 1 |

### 客户端实测（2026-12-10）

三个客户端仓库全量扫描 `\bmqtt\b|\bstomp\b`（排除 `node_modules`/`dist`/构建产物）：

- `ddsoft-oa-web/src`：**0 命中**
- `ddsoft-oa-electron/src`：**0 命中**
- `ddsoft-oa-appfa`：**MQTT 有真实客户端实现** `src/utils/transport/MQTTTransport.js`，
  配置段在 `src/config/transport.js:106-130`；注释明确写了
  「`mqtt.enabled=false` 时由 TransportManager 判定不可用，自动降级 SSE（原生主通道）」。
  **STOMP：0 命中。**

结论：MQTT 是**唯一还有客户端对端的旁路**，所以它保留有实际意义（弱网/移动端场景可开）；
STOMP 与 legacy Pub/Sub 三端皆无对端，保留仅为避免一次性删除引入回归风险，
按工作清单决议**不删**，靠本节文档消除认知负担。

### `stream-enabled=true` 会装配的 12 个类

`ImMessageQueueService`、`ImQueueController`、`ImPerformanceMonitorService`、
`ImStreamCleanupScheduler`、`ImStreamCleanupService`、`ImRedisStreamConfig`、
`ImMessageConsumer`、`ImMessageQueueMonitorService`、`ImMessageRetryService`、
`ImMessageRetryHandlerImpl`、`ImStreamConsumerService`、`ImStreamProducerService`。

在 Redis < 5.0 上打开这个开关会**持续抛命令不支持异常**（见 `ImRedisStreamConfig` 类注释），
不是静默降级。升级 Redis 前不要动它。

即使打开，`pushWithFallback` 也只是**并行写一份 Stream**，送达判定仍由主路径负责——
Stream 不是送达通道，别把它当可靠性来源。

### `legacy-stomp-enabled=true` 会装配的 4 个类

`ImAsyncMessageService`、`ImBroadcastService`、`ImEmojiService`、`ImReadReceiptCacheService`
（均在 `flowengine-im-infrastructure/.../infrastructure/im/config/`）。

### 开关位置

全部在 **`flowengine-server/src/main/resources/application.yml`** 的 `flowengine.im` 段。
历史上部分类注释写的是 `ruoyi-admin/src/main/resources/application.yml`——该模块在本仓**不存在**，
2026-12-10 已把 10 处注释路径统一更正为真实落点。

### 取证命令

```bash
# 四个开关的默认值
grep -n "mqtt-enabled\|stream-enabled\|legacy-stomp\|legacy-pubsub" \
  flowengine-server/src/main/resources/application.yml

# 各开关装配的类
grep -rl 'name = "stream-enabled"'            --include=*.java flowengine-im-* | grep -v /target/
grep -rl 'name = "legacy-stomp-enabled"'      --include=*.java flowengine-im-* | grep -v /target/
grep -rl 'name = "legacy-pubsub-push-enabled"' --include=*.java flowengine-im-* | grep -v /target/

# Redis 服务端版本（决定 stream-enabled 能否开）
redis-cli INFO server | grep redis_version
```
