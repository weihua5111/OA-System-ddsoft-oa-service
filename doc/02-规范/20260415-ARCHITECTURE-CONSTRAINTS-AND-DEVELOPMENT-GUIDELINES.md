# FlowEngine 架构约束与开发规范

> **版本**：v1.0
> **日期**：2026-04-14
> **状态**：已发布
> **适用范围**：所有 FlowEngine 业务模块开发人员
> **强制等级**：🟢 建议遵守 | 🟡 重要 | 🔴 必须遵守

---

## 一、架构分层约束

### 1.1 分层定义

FlowEngine 采用 DDD + Clean Architecture + Hexagonal 混合架构，分层定义如下：

```
┌─────────────────────────────────────────────────────────────┐
│                      API 层 (Interface)                      │
│  Controllers / DTOs / OpenAPI / Knife4j                    │
├─────────────────────────────────────────────────────────────┤
│                    Application 层                           │
│  ApplicationService / UseCase / CQRS Handler               │
├─────────────────────────────────────────────────────────────┤
│                      Domain 层                              │
│  聚合根 / 实体 / 值对象 / 领域服务 / 领域事件 / 仓储接口     │
├─────────────────────────────────────────────────────────────┤
│                   Infrastructure 层                         │
│  仓储实现 / Mapper / PO / 缓存实现 / 外部系统集成           │
├─────────────────────────────────────────────────────────────┤
│                     Common 层                               │
│  flowengine-common-* / ruoyi-common-*                      │
└─────────────────────────────────────────────────────────────┘
```

### 1.2 依赖方向规则（弗确单向）

```
✅ 允许的依赖方向：
  API 层    → Application 层
  API 层    → Domain 层（仅通过 Application 层间接访问）
  Application 层 → Domain 层
  Domain 层 → Common 层
  Infrastructure 层 → Domain 层（实现仓储接口）
  Infrastructure 层 → Common 层
  Application 层 → Common 层

🔴 禁止的依赖方向：
  Domain 层 → Application 层
  Domain 层 → Infrastructure 层
  Domain 层 → API 层
  Application 层 → Infrastructure 层（必须通过仓储接口）
  API 层 → Application 层（禁止反向依赖）
  API 层 → Infrastructure 层
```

### 1.3 跨层访问约束

| 调用方 | 被调用方 | 访问方式 |
|--------|----------|----------|
| API → Application | ApplicationService 接口 | 直接注入 |
| Application → Domain | 聚合根/领域服务 | 直接操作 |
| Application → Domain | 仓储接口 | 依赖注入 |
| Infrastructure → Domain | 仓储接口 | 实现接口 |
| Application → Infrastructure | 禁止直接访问 | 必须通过仓储接口 |

---

## 二、模块边界约束

### 2.1 Bounded Context 定义

| 业务域 | 模块命名 | Domain | Application | Infrastructure | API |
|--------|----------|--------|-------------|----------------|-----|
| 核心领域 | `flowengine-domain` | ✅ | - | - | - |
| 监控领域 | `flowengine-monitor-domain` | ✅ | - | - | - |
| 通知公告 | `flowengine-notice-api` | ✅ | ✅ | ✅ | ✅ |
| 即时通讯 | `flowengine-im-*` | ✅ | ✅ | ✅ | ✅ |
| OA 项目 | `flowengine-oapproject-*` | ✅ | ✅ | ✅ | ✅ |
| 工作流 | `flowengine-workflow-*` | ✅ | ✅ | ✅ | ✅ |
| 社区 | `flowengine-community-*` | ✅ | ✅ | ✅ | ✅ |

### 2.2 模块依赖矩阵（白名单）

```
允许的跨模块依赖：
  flowengine-*-api     → flowengine-*-application
  flowengine-*-api     → flowengine-*-domain
  flowengine-*-api     → flowengine-domain
  flowengine-*-application → flowengine-*-domain
  flowengine-*-application → flowengine-domain
  flowengine-*-application → flowengine-monitor-domain
  flowengine-*-infrastructure → flowengine-domain

禁止的跨模块依赖：
  flowengine-*-api     → flowengine-*-infrastructure
  flowengine-*-application → flowengine-*-infrastructure
  flowengine-*-domain  → flowengine-*-application
  flowengine-*-domain  → flowengine-*-api
  flowengine-domain    → flowengine-*-domain（禁止循环）
```

### 2.3 新模块创建要求

引入新业务模块时，必须满足以下结构：

```
flowengine-{module}
├── flowengine-{module}-domain          # 领域层
│   ├── src/main/java/.../domain/
│   │   ├── model/                      # 聚合根、实体、值对象
│   │   ├── service/                    # 领域服务
│   │   ├── event/                      # 领域事件
│   │   └── repository/                 # 仓储接口
│   └── pom.xml
│
├── flowengine-{module}-application     # 应用层
│   ├── src/main/java/.../application/
│   │   ├── service/                   # ApplicationService 接口
│   │   ├── service/impl/              # ApplicationService 实现
│   │   └── dto/                        # DTO
│   ├── src/main/resources/
│   │   └── META-INF/spring/
│   │       └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│   └── pom.xml
│
├── flowengine-{module}-infrastructure  # 基础设施层
│   ├── src/main/java/.../infrastructure/
│   │   ├── persistence/
│   │   │   ├── po/                     # 持久化对象
│   │   │   ├── mapper/                 # MyBatis Mapper
│   │   │   └── repository/             # 仓储实现
│   │   └── converter/                  # PO ↔ Domain 转换器
│   └── pom.xml
│
└── flowengine-{module}-api             # API 层
    ├── src/main/java/.../api/
    │   ├── controller/                 # Controllers
    │   └── dto/                        # API DTO
    └── pom.xml
```

---

## 三、自动装配约束

### 3.1 强制使用 @AutoConfiguration

所有 FlowEngine 模块必须使用 Spring Boot 4 的自动配置机制：

```
✅ 正确：使用 META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
🔴 错误：使用 META-INF/spring.factories
```

### 3.2 配置类注解模板

```java
package org.flowengine.module.xxx.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.slf4j.Slf4j;

/**
 * {模块名}自动配置
 *
 * @author chenweihua
 */
@Slf4j
@AutoConfiguration
@ConditionalOnProperty(
    prefix = "flowengine.{module}",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class XxxAutoConfiguration {

    @Bean
    public XxxService xxxService() {
        log.info("【XxxAutoConfiguration】初始化 XxxService");
        return new XxxServiceImpl();
    }
}
```

### 3.3 AutoConfiguration.imports 文件模板

```
# META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
# 格式：每行一个全限定类名

org.flowengine.module.xxx.config.XxxAutoConfiguration
org.flowengine.module.xxx.config.XxxPropertiesAutoConfiguration
```

---

## 四、配置命名规范

### 4.1 模块开关配置

```
flowengine.{module}.enabled = true/false
```

### 4.2 子功能配置

```
flowengine.{module}.{feature}.enabled      # 功能开关
flowengine.{module}.cache.ttl             # 缓存 TTL
flowengine.{module}.executor.core-pool-size # 核心线程数
flowengine.{module}.ratelimiter.{name}.limit-for-period # 限流阈值
```

### 4.3 注解写法规范

```java
@ConditionalOnProperty(
    prefix = "flowengine.{module}",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true  // 未配置时默认启用
)
```

---

## 五、DDD 建模约束

### 5.1 Domain 层约束

🟡 **重要**：Domain 层必须保持纯净

```
✅ Domain 层可以依赖：
  - Java 标准库
  - flowengine-common-core
  - flowengine-common-result
  - ruoyi-common-mybatis (IPage 等)
  - ruoyi-system-domain (ISysUserService 等系统接口)

🔴 Domain 层禁止依赖：
  - Spring Framework (@Service/@Repository 等)
  - MyBatis (@Mapper/@Select 等)
  - Redis/Caffeine 等缓存
  - 任何 Infrastructure 层组件
```

### 5.2 聚合根约束

```java
/**
 * 聚合根示例
 *
 * 约束：
 * 1. 聚合根 ID 作为唯一标识
 * 2. 聚合根负责维护内部一致性
 * 3. 聚合根之间通过 ID 引用，不直接持有对方引用
 * 4. 聚合根内使用工厂方法创建子对象
 * 5. 聚合根暴露领域行为方法
 */
public class OrderAggregate {
    
    private OrderId id;
    private OrderStatus status;
    private List<OrderItem> items;
    
    // 工厂方法
    public static OrderAggregate create(OrderId id, CustomerId customerId) {
        // 内部一致性校验
        return new OrderAggregate(id, customerId, OrderStatus.PENDING, new ArrayList<>());
    }
    
    // 领域行为
    public void addItem(Product product, int quantity) {
        // 业务规则校验
        this.items.add(new OrderItem(product, quantity));
    }
    
    public void submit() {
        // 状态转换校验
        this.status = OrderStatus.SUBMITTED;
        // 发布领域事件
        DomainEventPublisher.publish(new OrderSubmittedEvent(this.id));
    }
}
```

### 5.3 仓储接口约束

```java
/**
 * 仓储接口定义在 Domain 层
 * 
 * 约束：
 * 1. 仓储接口定义在 Domain 层
 * 2. 仓储实现定义在 Infrastructure 层
 * 3. 仓储接口方法应与聚合根生命周期匹配
 * 4. 不暴露持久化细节（如分页、排序应作为参数传入）
 */
public interface OrderRepository {
    
    // 保存聚合根
    void save(OrderAggregate order);
    
    // 按 ID 查询
    Optional<OrderAggregate> findById(OrderId id);
    
    // 按条件查询（分页）
    Page<OrderAggregate> findByCustomerId(CustomerId customerId, PageRequest pageRequest);
    
    // 批量查询
    List<OrderAggregate> findByIdIn(List<OrderId> ids);
}
```

---

## 六、安全约束

### 6.1 SQL 注入防护

🔴 **必须**：使用 MyBatis-Plus 参数化查询

```java
// ✅ 正确：参数化查询
@Select("SELECT * FROM orders WHERE id = #{id}")
OrderPO findById(Long id);

// 🔴 错误：字符串拼接（SQL 注入风险）
@Select("SELECT * FROM orders WHERE id = " + id)
OrderPO findByIdUnsafe(Long id);
```

### 6.2 XSS 防护

🟡 **重要**：用户输入必须经过 XSS 过滤

```java
// 启用 XSS 过滤
xss:
  enabled: true
  mode: normal  # strict | normal | rich
```

### 6.3 认证授权

🔴 **必须**：所有业务接口必须通过 Sa-Token 认证

```java
// 登录认证
@SaCheckLogin

// 角色认证
@SaCheckRole("admin")

// 权限认证
@SaCheckPermission("system:user:list")
```

---

## 七、代码质量约束

### 7.1 方法长度限制

🟡 **重要**：单个方法不超过 50 行

```java
// ✅ 推荐：方法职责单一，逻辑清晰
public void processOrder(Order order) {
    validateOrder(order);
    calculateTotal(order);
    saveOrder(order);
    sendNotification(order);
}

// 🔴 不推荐：方法过长，职责混杂
public void processOrder(Order order) {
    // 50+ 行代码，包含校验、计算、保存、通知...
}
```

### 7.2 异常处理规范

🟡 **重要**：捕获具体异常，不使用 `catch(Exception e)`

```java
// ✅ 推荐：捕获具体异常
try {
    orderRepository.save(order);
} catch (DataAccessException e) {
    log.error("保存订单失败", e);
    throw new OrderSaveException("保存订单失败", e);
}

// 🔴 不推荐：捕获所有异常
try {
    orderRepository.save(order);
} catch (Exception e) {
    log.error("保存订单失败", e);
}
```

### 7.3 日志规范

🟡 **重要**：使用 Slf4j，敏感信息脱敏

```java
@Slf4j
public class OrderService {
    
    public void createOrder(OrderCreateDTO dto) {
        // ✅ 正确：日志包含上下文信息
        log.info("创建订单: userId={}, amount={}", dto.getUserId(), dto.getAmount());
        
        // 🔴 错误：日志包含敏感信息
        log.info("创建订单: userId={}, password={}", dto.getUserId(), dto.getPassword());
    }
}
```

---

## 八、测试约束

### 8.1 测试分层策略

| 测试类型 | 目标覆盖率 | 框架 | 启动 Spring |
|---------|-----------|------|-------------|
| Domain 单测 | > 80% | JUnit5 + Mockito | ❌ 不启动 |
| Application 集成测试 | > 60% | JUnit5 + SpringBootTest | ✅ 启动 |
| API 端到端测试 | > 40% | MockMvc + Testcontainers | ✅ 启动 |

### 8.2 测试命名规范

```java
class OrderServiceTest {
    
    @Test
    void createOrder_Success() {
        // Given - 准备测试数据
        // When - 执行被测方法
        // Then - 验证结果
    }
    
    @Test
    void createOrder_FailWhenAmountNegative() {
        // 测试异常场景
    }
}
```

---

## 九、Git 提交规范

### 9.1 提交信息格式

```
<type>(<scope>): <subject>

<body>

<footer>
```

### 9.2 Type 类型

| Type | 说明 |
|------|------|
| feat | 新功能 |
| fix | Bug 修复 |
| docs | 文档更新 |
| style | 代码格式 |
| refactor | 重构 |
| test | 测试 |
| chore | 构建/工具 |

### 9.3 提交示例

```
feat(notice): 新增公告发布接口

- 新增 NoticePublishDTO
- 新增 publishNotice 方法
- 添加单元测试

Closes #123
```

---

## 十、变更历史

| 版本 | 日期 | 变更说明 |
|------|------|----------|
| v1.0 | 2026-04-14 | 初始版本，定义架构约束与开发规范 |

---

## 附录：违规检测规则（ArchUnit）

```java
// 1. 分层依赖规则
noClasses()
    .that().resideInAnyPackage("..domain..")
    .should().dependOnClassesThat().resideInAnyPackage("..application..", "..infrastructure..", "..api..");

// 2. Domain 层纯净规则
noClasses()
    .that().resideInAnyPackage("..domain..")
    .should().dependOnClassesThat().haveNameMatching(".*@Service.*|.*@Repository.*|.*@Component.*");

// 3. 循环依赖检测
slices().matching("org.flowengine.(*)..").should().notDependOnEachOther();
```

---

**文档维护**：FlowEngine 架构整改团队
**最后更新**：2026-04-14
**下次评审**：2026-07-14（季度评审）
