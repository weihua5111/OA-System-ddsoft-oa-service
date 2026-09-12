# Sprint C - 遗留LayIM/STOMP实现完全移除总结

## 执行时间
2026-09-12

## 移除内容

### 1. 物理删除文件
- `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/config/ImWebSocketConfig.java` - STOMP WebSocket配置
- `flowengine-im-application/src/main/java/org/flowengine/application/im/web/LayimDataController.java` - LayIM兼容接口Controller
- `flowengine-im-api/src/main/java/org/flowengine/im/application/dto/LayimInitDTO.java` - LayIM初始化DTO
- `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/layim/msg/domain/Message.java` - LayIM消息领域对象
- `flowengine-im-api/src/main/java/org/flowengine/infrastructure/im/layim/` - 整个LayIM包目录

### 2. 配置清理
- `application.yml`: 移除 `legacy-pubsub-push-enabled` 配置项
- `application.yml`: 移除 `legacy-layim-enabled` 配置项  
- `application.yml`: 移除 `legacy-stomp-enabled` 配置项
- `ImAutoConfiguration.java`: 移除 `ImWebSocketConfig.class` 导入

### 3. 注释更新
- 更新配置文件注释，明确标注遗留实现已完全移除

## 前端依赖状态
前端已完全迁移到V2 `/fe/im/*` 结构化接口，不再依赖遗留LayIM/STOMP实现

## 编译验证
- ✅ `flowengine-im-api` 编译成功
- ✅ `flowengine-im-application` 编译成功

## 影响范围
- 仅影响使用旧版LayIM/STOMP协议的客户端
- 新版前端使用 `/fe/im/*` 接口和原生WebSocket，不受影响
- 降低了代码复杂度和维护成本
- 减少了潜在的攻击面（移除STOMP over WebSocket）

## 下一步
- 继续Sprint C其他任务：会话读游标、SSE优化、序列缺口检测API
- P2-15 fromid/cid过渡字段清理仍需前端配合完成
