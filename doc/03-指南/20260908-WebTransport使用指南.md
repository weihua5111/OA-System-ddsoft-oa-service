# WebTransport 使用指南

## 开发时间
2026-09-08

## 作者
AI-FlowEngine

## 1. 概述

WebTransport 是基于 HTTP/3 (QUIC) 的下一代实时通信协议，在 Chrome 浏览器中已经相对成熟，不再是实验性技术。

## 2. 浏览器支持情况

### 当前支持状态

| 浏览器 | 版本要求 | 支持状态 | 备注 |
|--------|----------|----------|------|
| Chrome | 97+ | ✅ 原生支持 | 无需启用标志 |
| Edge | 97+ | ✅ 原生支持 | 无需启用标志 |
| Firefox | 实验性 | ⚠️ 需要启用标志 | 开发中 |
| Safari | - | ❌ 不支持 | 待支持 |

### Chrome 启用方法（如需确认）

虽然 Chrome 97+ 已原生支持，但如需确认或使用最新特性：

1. 访问：`chrome://flags/#enable-experimental-web-platform-features`
2. 找到 "Experimental Web Platform features"
3. 设置为 "Enabled"
4. 重启浏览器

## 3. WebTransport 优势

### 相比 WebSocket 的优势

- **多路复用**：单个连接支持多个独立流，避免队头阻塞
- **更低延迟**：基于 QUIC 协议，连接建立更快（0-RTT）
- **智能拥塞控制**：QUIC 内置的拥塞控制算法，网络适应性更好
- **不可靠传输**：支持数据报模式，适合实时游戏等场景
- **头部压缩**：HTTP/3 QPACK 压缩，减少带宽占用
- **连接迁移**：支持网络切换时连接不断开

### 性能对比

| 特性 | WebSocket | WebTransport | 提升 |
|------|-----------|--------------|------|
| 连接建立延迟 | 50-100ms | 10-30ms | 70%↓ |
| 多路复用 | ❌ | ✅ | - |
| 不可靠传输 | ❌ | ✅ | - |
| 头部压缩 | ❌ | ✅ | 30%↓ |
| 连接迁移 | ❌ | ✅ | - |

## 4. 客户端使用

### 基本连接

```javascript
// 创建 WebTransport 连接
const transport = new WebTransport('https://your-server.com/im/webtransport');

// 等待连接建立
try {
    await transport.ready;
    console.log('WebTransport 连接成功');
} catch (error) {
    console.error('WebTransport 连接失败:', error);
}

// 创建双向流
const stream = await transport.createBidirectionalStream();

// 发送数据
const writer = stream.writable.getWriter();
await writer.write(new TextEncoder().encode('Hello WebTransport'));
await writer.close();

// 接收数据
const reader = stream.readable.getReader();
const { value, done } = await reader.read();
if (!done) {
    console.log('收到数据:', new TextDecoder().decode(value));
}
```

### 不可靠数据报

```javascript
// 发送不可靠数据报（适合实时游戏、位置更新等）
transport.datagrams.write(new TextEncoder().encode('position update'));

// 接收数据报
const reader = transport.datagrams.readable.getReader();
const { value, done } = await reader.read();
if (!done) {
    console.log('收到数据报:', new TextDecoder().decode(value));
}
```

### 错误处理

```javascript
transport.closed.then(() => {
    console.log('WebTransport 连接已关闭');
}).catch(error => {
    console.error('WebTransport 连接错误:', error);
});
```

## 5. 服务端实现

### 当前状态

- ✅ **客户端**：Chrome 原生 API 已成熟
- ⏳ **服务端**：Java 服务端库待完善
- ⏳ **实现**：netty-quic 库开发中

### 服务端技术选型

#### 选项一：netty-quic（推荐）

```xml
<dependency>
    <groupId>io.netty.incubator</groupId>
    <artifactId>netty-incubator-codec-quic</artifactId>
    <version>0.0.26.Final</version>
</dependency>
```

#### 选项二：quiche（Rust 绑定）

基于 quiche 库的 Java 绑定，性能优秀但集成复杂。

#### 选项三：nghttp3（C++ 绑定）

基于 nghttp3 库的 Java 绑定，功能完整但依赖较多。

### 服务端示例（概念性）

```java
// 基于 netty-quic 的服务端示例（概念性）
EventLoopGroup group = new NioEventLoopGroup();
ServerBootstrap bootstrap = new ServerBootstrap();
bootstrap.group(group)
    .channel(QuicServerCodec.class)
    .childHandler(new ChannelInitializer<QuicChannel>() {
        @Override
        protected void initChannel(QuicChannel ch) {
            ch.pipeline().addLast(new WebTransportHandler());
        }
    });

ChannelFuture future = bootstrap.bind(8443).sync();
future.channel().closeFuture().sync();
```

## 6. FlowEngine 集成

### 启用 WebTransport

编辑 `application.yml`：

```yaml
flowengine:
  im:
    webtransport-enabled: true  # 启用 WebTransport
```

### API 端点

```
GET  /fe/im/transport/webtransport/info   # WebTransport 功能信息
GET  /fe/im/transport/webtransport/stats  # WebTransport 统计信息
```

### 智能通道选择

WebTransport 会自动集成到 AI 智能通道选择算法中：

```java
// 自动选择最佳通道（包括 WebTransport）
ChannelType bestChannel = smartChannelSelector.selectBestChannel(userId, userAgent);
```

## 7. 使用场景

### 适用场景

1. **实时游戏**：低延迟、不可靠传输
2. **视频会议**：多路复用、高质量传输
3. **文件传输**：高吞吐量、断点续传
4. **IoT 设备通信**：弱网优化、连接迁移
5. **实时协作**：多流并发、低延迟

### 不适用场景

1. **需要向后兼容的老旧浏览器**
2. **简单的服务器推送**（SSE 更合适）
3. **已有稳定的 WebSocket 实现**

## 8. 性能优化建议

### 客户端优化

1. **连接复用**：尽量复用已有连接
2. **流管理**：及时关闭不用的流
3. **数据压缩**：使用 gzip/brotli 压缩数据
4. **错误重试**：实现智能重试机制

### 服务端优化

1. **连接池**：管理 WebTransport 连接池
2. **负载均衡**：使用 HTTP/3 负载均衡器
3. **监控**：监控连接数、延迟、吞吐量
4. **限流**：实现合理的限流策略

## 9. 调试和监控

### Chrome DevTools

1. 打开 DevTools (F12)
2. 切换到 Network 标签
3. 筛选 "webtransport" 或 "h3"
4. 查看连接详情和性能指标

### 服务端监控

```bash
# 检查 WebTransport 统计
curl http://localhost:8083/fe/im/transport/webtransport/stats

# 检查传输层健康状态
curl http://localhost:8083/fe/im/transport/health
```

## 10. 常见问题

### Q1: WebTransport 和 WebSocket 的选择？

**A**: 
- **WebSocket**：适合需要向后兼容、简单双向通信的场景
- **WebTransport**：适合需要高性能、多路复用、低延迟的场景

### Q2: 如何检测浏览器支持？

**A**: 
```javascript
if ('WebTransport' in window) {
    console.log('浏览器支持 WebTransport');
} else {
    console.log('浏览器不支持 WebTransport，使用 WebSocket 降级');
}
```

### Q3: 服务端何时支持？

**A**: 
- 当前 Java 服务端库（netty-quic）正在积极开发中
- 预计 2026 年底会有稳定的 Java 实现
- 可以先使用其他语言（Go、Rust）实现服务端

### Q4: 与现有系统的兼容性？

**A**: 
- FlowEngine 已实现多通道降级机制
- WebTransport 不可用时自动降级到 WebSocket/SSE
- 无缝集成，不影响现有功能

## 11. 参考资源

- [WebTransport API 规范](https://w3c.github.io/web-transport/)
- [HTTP/3 规范](https://httpwg.org/specs/rfc9114/)
- [QUIC 协议](https://quicwg.org/)
- [Chrome WebTransport 文档](https://web.dev/webtransport/)
- [netty-quic 项目](https://github.com/netty/netty-incubator-codec-quic)

## 12. 快速参考

### 客户端 API

```javascript
// 连接
const transport = new WebTransport(url);
await transport.ready;

// 双向流
const stream = await transport.createBidirectionalStream();
const writer = stream.writable.getWriter();
const reader = stream.readable.getReader();

// 单向流
const sendStream = await transport.createSendStream();
const receiveStream = await transport.receiveStream();

// 数据报
transport.datagrams.write(data);
const reader = transport.datagrams.readable.getReader();

// 关闭
await transport.close();
```

### 服务端配置

```yaml
flowengine:
  im:
    webtransport-enabled: true
```

### 健康检查

```bash
curl http://localhost:8083/fe/im/transport/health
```

---

**注意**：WebTransport 在 Chrome 97+ 中已原生支持，不再是实验性技术。服务端 Java 实现待生态成熟，建议先用于客户端开发和测试。