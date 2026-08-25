# FlowEngine 企业级工作流平台

<p align="center">
  <img src="https://img.shields.io/badge/JDK-25%20LTS-blue.svg" alt="JDK">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1.0-green.svg" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Flowable-8.0.0-orange.svg" alt="Flowable">
  <img src="https://img.shields.io/badge/MyBatis--Plus-3.5.17-blueviolet.svg" alt="MyBatis-Plus">
  <img src="https://img.shields.io/badge/Sa--Token-1.45.0-yellow.svg" alt="Sa-Token">
  <img src="https://img.shields.io/badge/Architecture-DDD%20%2B%20Clean%20%2B%20Hexagonal-red.svg" alt="Architecture">
  <img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="License">
</p>

> **FlowEngine Reborn** —— 基于 [RuoYi-Vue-Plus v5.5.3](https://gitee.com/dromara/RuoYi-Vue-Plus) 深度重构的下一代企业级工作流平台。
> 全面采用 **DDD（领域驱动设计）+ Clean Architecture（整洁架构）+ Hexagonal Architecture（六边形架构）** 的组合架构，集成 **Flowable 8.0.0** 跨语言高性能流程引擎。

---

## 目录

- [项目简介](#项目简介)
- [技术栈](#技术栈)
- [架构设计](#架构设计)
- [主要功能](#主要功能)
- [项目结构](#项目结构)
- [模块清单](#模块清单)
- [DDD 分层结构](#ddd-分层结构)
- [关键设计决策](#关键设计决策)
- [快速开始](#快速开始)
- [构建与部署](#构建与部署)
- [配置说明](#配置说明)
- [文档导航](#文档导航)
- [质量与评估](#质量与评估)
- [许可证](#许可证)
- [联系方式](#联系方式)

---

## 项目简介

**FlowEngine** 是一款面向中大型企业的 **工作流 + OA + 业务中台** 一体化平台，定位为"开箱即用、架构严谨、可深度扩展"的现代化企业级应用底座。

### 项目定位

| 维度 | 说明 |
|------|------|
| 架构形态 | **单体模块化（Modulith）** —— 一次部署，通过 Maven 模块按需启用/禁用 |
| 架构理论 | **DDD + Clean Architecture + Hexagonal** 三位一体 |
| 核心引擎 | **Flowable 8.0.0** —— 2025 重写版，跨语言、C10B 优化 |
| 性能底座 | **JDK 25 LTS + Virtual Threads + ZGC** —— 2026 第一梯队 Java 生态 |
| 权限模型 | **Sa-Token + RBAC + 数据权限 + 租户隔离** 四合一 |
| 工程范式 | ArchUnit 强制架构守护、CQRS 调度框架、AutoConfiguration 可插拔 |

### 核心优势

- ✅ **技术栈极其前沿**：JDK 25 LTS、Spring Boot 4.x、Flowable 8.0 三大主框架均已升级到 2026 第一梯队版本
- ✅ **架构严谨落地**：18+ 模块遵循 `*-domain / *-application / *-infrastructure / *-api` 命名
- ✅ **CQRS 生产级**：`flowengine-cqrs` 模块提供完整 Dispatcher + 8 个拦截器 + 异常转译 + 指标埋点 + 审计 + 熔断限流
- ✅ **可插拔 AutoConfiguration**：所有业务模块通过 `@ConditionalOnProperty` 实现可选装配
- ✅ **架构守护**：`flowengine-archtest` 用 ArchUnit 强制依赖矩阵，防止架构腐化
- ✅ **完整文档**：95+ 份文档（含 12 份 ADR）+ 完整迁移指南 + 安全/编码规范

---

## 技术栈

### 核心框架与运行时

| 组件 | 版本 | 说明 |
|------|------|------|
| Java / JDK | **25 LTS** | 2025-09 GA，Virtual Threads 成熟 |
| Spring Boot | **4.1.0** | 2025 GA，兼容 JDK 25 |
| Flowable | **8.0.0** | 跨语言、C10B 优化 |
| Warm-Flow | 1.8.4 | 国产轻量流程引擎（部分模块使用） |
| MyBatis-Plus | 3.5.17 | 增强 ORM |
| MyBatis | 3.5.19 | 底层 ORM |
| Sa-Token | 1.45.0 | 身份认证与授权（Spring Boot 4 适配版） |

### 数据与存储

| 组件 | 版本 | 说明 |
|------|------|------|
| PostgreSQL Driver | 42.7.3 | 主数据库（推荐） |
| MySQL / Oracle / SQLServer | - | 兼容多数据库 |
| Dynamic DataSource | 4.5.0 | Spring Boot 4 适配的动态数据源 |
| Redis | 7.x | 缓存 |
| Redisson | 4.0.0 | Redis 客户端/分布式锁（JDK 25 适配） |
| Caffeine | 3.1.8 | L1 本地缓存 |
| AWS SDK v2 | 2.28.22 | S3/MinIO 对象存储 |

### 工具与中间件

| 组件 | 版本 | 用途 |
|------|------|------|
| Hutool | 5.8.43 | Java 工具集 |
| MapStruct | 1.6.0 | 编译期对象映射 |
| MapStruct-Plus | 1.5.0 | 对象映射增强 |
| Lombok | 1.18.46 | 语法糖 |
| Lock4j | 2.2.7 | 分布式锁 |
| SnailJob | 1.9.0 | 分布式任务调度 |
| Resilience4j | 2.3.0 | 熔断/限流 |
| SpringDoc | 3.0.2 | OpenAPI 3 |
| Knife4j | 4.5.0 | Swagger UI 增强 |
| Fastexcel | 1.3.0 | 高性能 Excel |
| Velocity | 2.3 | 代码生成模板 |
| AnyLine | 8.7.3 | 增强 D-ORM 特性 |
| Sms4j | 3.3.5 | 短信聚合 |
| JustAuth | 1.16.7 | 第三方登录 |
| ip2region | 3.3.4 | IP 地址解析 |

### 安全与质量

| 组件 | 版本 | 用途 |
|------|------|------|
| OWASP Java HTML Sanitizer | 20240325.1 | XSS 防护官方实现 |
| BouncyCastle | 1.83 | 加密算法 |
| Testcontainers | 1.20.6 | 集成测试容器化 |
| ArchUnit | 1.4.0 | 架构测试，强制依赖规则 |
| JUnit 5 + Mockito | - | 单元测试 |
| Rest Assured | 5.5.0 | 接口测试 |

### 可选启动应用（基于同一套业务模块）

| 入口模块 | 启动类 | 端口 | 用途 |
|---------|--------|------|------|
| `ruoyi-admin` | `org.dromara.DromaraApplication` | **8083** | 主 Web 入口（兼容 RuoYi） |
| `flowengine-app-admin` | - | - | FlowEngine 品牌主入口（独立 Logo / 登录页） |
| `ruoyi-extend/ruoyi-monitor-admin` | - | - | Spring Boot Admin 服务监控端 |
| `ruoyi-extend/ruoyi-snailjob-server` | - | - | SnailJob 分布式任务调度管理端 |

---

## 架构设计

### 整体架构

```
┌──────────────────────────────────────────────────────────────────────┐
│              FlowEngine 架构：DDD 四层 + 六边形 + CQRS + Modulith       │
└──────────────────────────────────────────────────────────────────────┘

   Interface / Adapter (API 层)
   ┌────────────────────────────────────────────────────────┐
   │  Controller / RPC Adapter / MQ Consumer / WebSocket    │
   │  flowengine-*-api、flowengine-adapter                  │
   └──────────────────────┬─────────────────────────────────┘
                          │ 依赖
   Application (应用层)
   ┌──────────────────────▼─────────────────────────────────┐
   │  ApplicationService / CQRS Command/Query Handler        │
   │  flowengine-application / flowengine-application-*       │
   └──────────────────────┬─────────────────────────────────┘
                          │ 依赖
   Domain (领域层 —— 零框架依赖)
   ┌──────────────────────▼─────────────────────────────────┐
   │  Aggregate Root / Entity / Value Object / Domain Event │
   │  Repository Interface / Domain Service                 │
   │  flowengine-*-domain（纯 Java，无 MyBatis/Spring 依赖） │
   └──────────────────────▲─────────────────────────────────┘
                          │ 实现
   Infrastructure (基础设施层)
   ┌────────────────────────────────────────────────────────┐
   │  Repository Impl / PO / Mapper / Converter / EventBus  │
   │  flowengine-*-infrastructure、flowengine-infrastructure │
   └────────────────────────────────────────────────────────┘
```

### 架构亮点

1. **DDD 四层严格落地**：`flowengine-*-domain` 模块已系统性移除 MyBatis-Plus / MapStruct / Swagger 等技术关注点
2. **六边形适配器层**：`flowengine-adapter` 提供 Controller 适配器、RPC 适配器（HttpRpcAdapter）、MQ 消费者适配器
3. **CQRS 框架**：`flowengine-cqrs` 提供完整 Dispatcher + 拦截器链（8 个）+ 异步/批量/调度 + Actuator 端点
4. **ArchUnit 守护**：`flowengine-archtest` 强制依赖规则（Domain 不能依赖 Infrastructure 等）
5. **统一响应/异常/分页**：`flowengine-common-result`、`flowengine-common-exception`、`R<T>` 包装
6. **ADR 决策记录**：12 份 ADR 覆盖 Flowable 选型、DDD 分层、命名规范、异常处理等关键决策
7. **可插拔 AutoConfiguration**：使用 `@ConditionalOnProperty` + `AutoConfiguration.imports` 实现模块可选装配

---

## 主要功能

### 系统管理
- 👤 用户管理、角色管理、菜单管理、部门管理、岗位管理
- 📖 字典管理、参数管理、客户端管理
- 🏢 租户管理、租户套餐（多租户架构）
- 🔐 数据权限（`@DataScope`）、按钮权限（`@SaCheckPermission`）

### 工作流管理（核心）
- 🎨 流程设计器（可视化设计）
- 🚀 流程部署、流程实例管理、流程定义
- ✅ 审批流程：通过、驳回、转办、委派、加签、减签
- 🤝 会签、或签、票签
- 📊 流程监控、流程历史、流程跟踪
- 🔒 流程权限（流程级、表单字段级）
- 📋 流程表单绑定（动态表单 + 业务表单）
- 🏷️ 流程分类、业务模块流程

### OA 协同办公
- 📢 通知公告
- 💬 即时通讯（IM 私聊 / 群聊 / 文件 / 消息已读）
- 📝 表单设计器（动态表单 + 业务表单）
- 📚 知识库 / Wiki / 笔记
- 🗂️ 项目管理（项目、阶段、模板、成员）
- ✅ 任务管理、会议管理
- 📋 工作清单

### 业务中台
- 🛒 应用市场 / 服务管理
- 📊 BI 商业智能报表
- 📋 CMS 内容管理
- 🏠 主页工作台（Panel 面板配置）
- 🗃️ 数据库管理（SQL 编辑器、动态数据源）
- 📑 在线表单文档（formtabledocument）
- 🧾 合同评估、考勤管理（attendance）
- 📰 新闻采集（newscollect）

### 社区与互动
- 💭 社区论坛（帖子、评论、点赞）
- 🗳️ 问卷调查（questionnaire）
- 📖 电子书 / 图书馆（ebook / library）
- 🏆 投票（vote-api）
- 🎯 话题（topic-api）

### 运维监控
- 📈 服务监控（Spring Boot Admin）
- 📜 日志监控（操作日志、登录日志、异常日志）
- 💾 缓存监控（Redis Console）
- 🗄️ SQL 监控（p6spy）
- 🚦 限流监控（Resilience4j）
- ❤️ 健康检查（Spring Boot Actuator + CQRS 端点）

### 安全特性
- 🔒 Sa-Token 1.45.0 + JWT
- 🛡️ XSS 防护（OWASP HTML Sanitizer）
- 🔐 SQL 注入防护（MyBatis-Plus LambdaQueryWrapper）
- 🔑 BCrypt 密码加密 + 二级认证（`@SaCheckSafe`）
- ⏱️ 限流（`@RateLimiter`）、幂等（`@RepeatSubmit`）
- 🔍 敏感数据脱敏（`@JsonSerialize`）
- 📁 文件上传安全校验（550+ 黑名单扩展名 + 魔数 + 脚本内容）

---

## 项目结构

```
flowengine-reborn/
├── RuoYi-Vue-Plus-5.X/                              # 后端主项目（本仓库核心）
│   ├── pom.xml                                      # 根 POM（revision=6.0.0）
│   ├── .flattened-pom.xml                           # flatten-maven-plugin 产物
│   ├── ruoyi-admin/                                 # 【Web 入口】主启动类 org.dromara.DromaraApplication（端口 8083）
│   ├── flowengine-app-admin/                        # 【Web 入口】FlowEngine 品牌主入口（独立 Logo / 登录页）
│   │
│   ├── ruoyi-common/                                # RuoYi 通用基础库父模块（22 个子模块）
│   │   ├── ruoyi-common-core                        # 核心工具（Bean、线程、反射、字符串等）
│   │   ├── ruoyi-common-json                        # Jackson / Fastjson2 封装
│   │   ├── ruoyi-common-mybatis                     # MyBatis-Plus 配置 + 分页 + 数据权限
│   │   ├── ruoyi-common-redis                       # Redis 序列化 + 工具类
│   │   ├── ruoyi-common-satoken                     # Sa-Token 集成与配置
│   │   ├── ruoyi-common-security                    # Spring Security + BCrypt
│   │   ├── ruoyi-common-tenant                      # 多租户实现（TenantLineInnerInterceptor）
│   │   ├── ruoyi-common-log                         # 操作日志注解 AOP + Logback
│   │   ├── ruoyi-common-web                         # Web 全局配置（异常、CORS、Swagger）
│   │   ├── ruoyi-common-excel                       # Excel 导入导出（Fastexcel）
│   │   ├── ruoyi-common-oss                         # AWS SDK v2 + MinIO 对象存储
│   │   ├── ruoyi-common-sms                         # Sms4j 短信聚合
│   │   ├── ruoyi-common-mail                        # 邮件发送
│   │   ├── ruoyi-common-encrypt                     # 加解密（AES、RSA、SM4 国密）
│   │   ├── ruoyi-common-idempotent                  # 幂等性支持（@RepeatSubmit）
│   │   ├── ruoyi-common-ratelimiter                 # 限流（基于 Redisson 令牌桶）
│   │   ├── ruoyi-common-translation                 # 国际化（i18n）
│   │   ├── ruoyi-common-sse                         # Server-Sent Events
│   │   ├── ruoyi-common-websocket                   # WebSocket STOMP
│   │   ├── ruoyi-common-sensitive                   # 数据脱敏序列化器
│   │   ├── ruoyi-common-social                      # JustAuth 第三方登录
│   │   ├── ruoyi-common-job                         # SnailJob 客户端
│   │   └── ruoyi-common-bom                         # 依赖 BOM 统一管理
│   │
│   ├── flowengine-common/                           # FlowEngine 通用基础库父模块（24 个子模块）
│   │   ├── flowengine-common-core                   # 框架基础
│   │   ├── flowengine-common-doc                    # SpringDoc/Knife4j 自动装配
│   │   ├── flowengine-common-result                 # R<T> 统一响应 + 分页 + 缓存 TTL
│   │   ├── flowengine-common-exception              # 全局异常处理基础设施
│   │   ├── flowengine-common-security               # 安全认证工具
│   │   ├── flowengine-common-satoken                # Sa-Token 适配层
│   │   ├── flowengine-common-mybatis                # MyBatis-Plus 业务增强
│   │   ├── flowengine-common-redis                  # Redis 业务封装
│   │   ├── flowengine-common-tenant                 # 租户业务封装
│   │   ├── flowengine-common-log                    # 业务日志
│   │   ├── flowengine-common-web                    # Web 业务配置
│   │   ├── flowengine-common-oss                    # OSS 业务封装
│   │   ├── flowengine-common-excel                  # Excel 业务封装
│   │   ├── flowengine-common-sms                    # 短信业务
│   │   ├── flowengine-common-mail                   # 邮件业务
│   │   ├── flowengine-common-encrypt                # 加密业务
│   │   ├── flowengine-common-idempotent             # 幂等业务
│   │   ├── flowengine-common-ratelimit              # 限流业务
│   │   ├── flowengine-common-sensitive             # 脱敏业务
│   │   ├── flowengine-common-translation            # 国际化业务
│   │   ├── flowengine-common-sse                    # SSE 业务
│   │   ├── flowengine-common-websocket              # WebSocket 业务
│   │   ├── flowengine-common-monitor                # 监控工具
│   │   ├── flowengine-common-social                 # 第三方登录业务
│   │   └── pom.xml
│   │
│   ├── flowengine-adapter/                          # 六边形架构适配器层
│   │                                                  # - Controller Adapter / HttpRpcAdapter
│   │                                                  # - MQ Consumer Adapter
│   │                                                  # - 多级缓存服务（L1 Caffeine + L2 Redis）
│   │                                                  # - 通知服务、DTO 转换
│   │
│   ├── flowengine-domain/                           # 核心领域层（纯 Java 零框架依赖）
│   │   └── org.flowengine.domain                   #   User / Dept / Role / Tenant / Menu 聚合根
│   │
│   ├── flowengine-infrastructure/                   # 核心基础设施层
│   │                                                  # - 事件存储（Event Store）
│   │                                                  # - ReadModel / Cache / Configuration
│   │
│   ├── flowengine-application/                      # 核心应用层
│   │   └── ApplicationService / CQRS Handler
│   │
│   ├── flowengine-api/                              # 核心 API 模块（267 个 Java 文件）
│   │   └── 系统管理（CQRS）/ 社区论坛 / 通知 / 监控 / BI / 市场模块
│   │
│   ├── flowengine-admin-api/                        # 管理后台 API
│   │                                                  # 菜单验证 / 扩展配置 / 应用市场
│   │
│   ├── flowengine-service/                          # 服务管理模块持久层
│   │                                                  # MyBatis Mapper 实现（WorkSpecial/WorkOrder/ServicePlatform 等）
│   ├── flowengine-service-api/                      # 服务管理 API（工单 / 业务主题 / 套餐）
│   │
│   ├── flowengine-cqrs/                             # 【核心】CQRS 调度框架
│   │                                                  # - CqrsDispatcher（O(1) 零反射路由）
│   │                                                  # - 8 个内置拦截器（ContextInit/Logging/Metrics/
│   │                                                  #   Idempotency/CircuitBreaker/RateLimiter/
│   │                                                  #   Transaction/Audit）
│   │                                                  # - 异常转译矩阵（11 类）
│   │                                                  # - Async / Batch / Schedule Executor
│   │                                                  # - CqrsEndpoint（/actuator/cqrs）
│   │
│   ├── flowengine-archtest/                         # ArchUnit 架构测试
│   │                                                  # 强制依赖规则（Domain 不能依赖 Infrastructure）
│   │
│   ├── flowengine-business-domain/                  # 商业域（聚合根）
│   ├── flowengine-business-infrastructure/          # 商业基础设施
│   │
│   ├── flowengine-workflow-domain/                  # 工作流领域层（聚合根）
│   ├── flowengine-workflow-infrastructure/          # 工作流基础设施（Flowable 8.0.0 集成 + 30+ PO）
│   ├── flowengine-workflow-application/             # 工作流应用层
│   ├── flowengine-workflow-api/                     # 工作流 API（178 个 Java 文件）
│   │
│   ├── flowengine-oaproject-domain/                 # OA 项目管理领域层
│   ├── flowengine-oaproject-task-domain/            # OA 任务管理领域层
│   ├── flowengine-oaproject-application/            # OA 应用层
│   ├── flowengine-oaproject-api/                    # OA 项目 API
│   ├── flowengine-oaproject-meeting/                # OA 会议管理 API
│   ├── flowengine-oaproject-project/                # OA 项目 Bounded Context
│   ├── flowengine-oaproject-task/                   # OA 任务 Bounded Context
│   ├── flowengine-application-oa/                   # OA 应用聚合模块
│   │
│   ├── flowengine-im-domain/                        # 即时通讯领域层
│   ├── flowengine-im-infrastructure/                # IM 基础设施（ImMessage PO / Mapper）
│   ├── flowengine-im-application/                   # IM 应用层
│   ├── flowengine-im-api/                           # IM API
│   │
│   ├── flowengine-form-domain/                      # 表单设计领域层
│   ├── flowengine-form-infrastructure/              # 表单基础设施
│   ├── flowengine-form-application/                 # 表单应用层
│   ├── flowengine-form-api/                         # 表单设计 API
│   ├── flowengine-formanalysis-domain/              # 表单分析领域层
│   ├── flowengine-formanalysis-infrastructure/      # 表单分析基础设施
│   ├── flowengine-formanalysis-application/         # 表单分析应用层
│   ├── flowengine-formanalysis-api/                 # 表单分析 API
│   ├── flowengine-formtabledocument-api/           # 在线表格文档 API
│   │
│   ├── flowengine-library-domain/                   # 知识库领域层
│   ├── flowengine-library-infrastructure/           # 知识库基础设施
│   ├── flowengine-library-api/                      # 知识库 API
│   │
│   ├── flowengine-cms-domain/                       # CMS 内容管理领域层
│   ├── flowengine-cms-infrastructure/               # CMS 基础设施
│   ├── flowengine-cms-api/                          # CMS 内容管理 API
│   │
│   ├── flowengine-community-domain/                 # 社区论坛领域层
│   ├── flowengine-community-infrastructure/         # 社区基础设施
│   ├── flowengine-community-application/            # 社区应用层
│   ├── flowengine-community-api/                    # 社区论坛 API
│   │
│   ├── flowengine-home-domain/                      # 主页领域层
│   ├── flowengine-home-application/                 # 主页应用层
│   ├── flowengine-home-api/                         # 主页 API（首页数据聚合）
│   │
│   ├── flowengine-monitor-domain/                   # 监控领域层
│   ├── flowengine-monitor-infrastructure/           # 监控基础设施
│   │
│   ├── flowengine-questionnaire-domain/             # 问卷领域层
│   ├── flowengine-questionnaire-infrastructure/     # 问卷基础设施
│   ├── flowengine-questionnaire-application/        # 问卷应用层
│   ├── flowengine-questionnaire-api/                # 问卷调查 API
│   │
│   ├── flowengine-newscollect-domain/               # 新闻采集领域层
│   ├── flowengine-newscollect-infrastructure/       # 新闻采集基础设施
│   ├── flowengine-newscollect-application/          # 新闻采集应用层
│   ├── flowengine-newscollect-api/                  # 新闻采集 API
│   │
│   ├── flowengine-note-domain/                      # 笔记领域层
│   ├── flowengine-note-infrastructure/              # 笔记基础设施
│   ├── flowengine-note-application/                 # 笔记应用层
│   ├── flowengine-note-api/                         # 笔记 API
│   │
│   ├── flowengine-wiki-domain/                      # Wiki 领域层
│   ├── flowengine-wiki-infrastructure/              # Wiki 基础设施
│   ├── flowengine-wiki-application/                 # Wiki 应用层
│   ├── flowengine-wiki-api/                         # Wiki API
│   │
│   ├── flowengine-report-domain/                    # 报表领域层
│   ├── flowengine-report-infrastructure/            # 报表基础设施
│   ├── flowengine-report-application/               # 报表应用层
│   ├── flowengine-report-api/                       # 报表 API
│   │
│   ├── flowengine-ebook-domain/                     # 电子书领域层
│   ├── flowengine-ebook-infrastructure/             # 电子书基础设施
│   ├── flowengine-ebook-application/                # 电子书应用层
│   ├── flowengine-ebook-api/                        # 电子书 API
│   │
│   ├── flowengine-attendance-domain/                # 考勤领域层
│   ├── flowengine-attendance-infrastructure/        # 考勤基础设施
│   ├── flowengine-attendance-application/           # 考勤应用层
│   ├── flowengine-attendance-api/                   # 考勤 API
│   │
│   ├── flowengine-application-business/             # 业务应用聚合模块
│   ├── flowengine-application-business-infrastructure/ # 业务应用基础设施（重命名后）
│   ├── flowengine-application-monitor/               # 监控应用聚合模块
│   │
│   ├── flowengine-system-infrastructure/            # 系统管理基础设施（用户/部门/角色仓储实现 + MapStruct）
│   │
│   ├── flowengine-carousel-api/                     # 轮播图 API
│   ├── flowengine-configuration-api/                # 系统配置 API
│   ├── flowengine-portal-api/                       # 门户 API（多门户页面配置）
│   ├── flowengine-filemanager-api/                  # 文件管理 API
│   ├── flowengine-dynamic-api/                      # 动态数据 API
│   ├── flowengine-search-api/                       # 全局搜索 API
│   ├── flowengine-market-api/                       # 应用市场 API
│   ├── flowengine-notice-api/                       # 通知公告 API
│   ├── flowengine-notice-application/               # 通知公告应用层
│   ├── flowengine-market-application/               # 市场应用层
│   ├── flowengine-tool-api/                         # 工具 API（父 POM 定义，目录未创建）
│   ├── flowengine-topic-api/                        # 专题 API（概念名）
│   ├── flowengine-vote-api/                         # 投票 API
│   ├── flowengine-topology-api/                     # 拓扑 API
│   │
│   ├── flowengine-panel/                            # 工作台/仪表盘面板配置
│   ├── flowengine-bi/                               # 商业智能报表与统计分析
│   ├── flowengine-database/                         # 数据库管理（SQL 编辑器 + 动态数据源注册）
│   ├── flowengine-form/                             # 表单聚合 POM（含 form-domain/application/infrastructure/api）
│   ├── flowengine-im/                               # IM 聚合 POM
│   │
│   ├── flowengine-oaservice/                        # 计划名（对应 flowengine-service-api/service）
│   ├── flowengine-oatask/                           # 计划名（对应 oaproject-task-domain/task）
│   ├── flowengine-onlineform/                       # 在线表单设计器 + 在线表格
│   ├── flowengine-onlineforms-api/                  # 计划名
│   │
│   ├── ruoyi-modules/                               # RuoYi 业务模块父模块
│   │   ├── ruoyi-system                             # 系统管理 Controller / Service / Mapper
│   │   ├── ruoyi-system-domain                      # 系统管理领域层
│   │   ├── ruoyi-generator                          # 代码生成器
│   │   └── ruoyi-job                                # 任务调度模块
│   │
│   ├── ruoyi-extend/                                # RuoYi 扩展服务端
│   │   ├── ruoyi-monitor-admin                      # Spring Boot Admin 监控
│   │   └── ruoyi-snailjob-server                    # SnailJob 分布式任务调度管理端
│   │
│   ├── docs/                                        # 项目文档目录（95+ 份文档）
│   │   ├── adr/                                     # 架构决策记录（12 份 ADR）
│   │   ├── 20260404-项目架构说明文档.md
│   │   ├── 20260410-项目结构说明文档.md
│   │   ├── 20260725-PROJECT_QUALITY_ASSESSMENT.md
│   │   ├── 20260725-flowengine-cqrs全面健壮化实施报告.md
│   │   ├── 20260725-架构问题总结报告.md
│   │   ├── 20260725-模块分布说明.md
│   │   ├── 20260725-通用层职责分工约定.md
│   │   ├── 20260725-非标准模块分布说明.md
│   │   ├── 20260725-全项目架构问题修复报告.md
│   │   ├── 20260418-SECURITY_RULES.md
│   │   ├── 20260418-CODE_REVIEW_RULES.md
│   │   ├── 20260418-CODE_QUALITY_REPORT.md
│   │   ├── spring-boot-4.1.0-upgrade-checklist.md
│   │   ├── UPGRADE-RECORD.md
│   │   └── ...
│   │
│   ├── doc/                                         # 历史文档目录（与 docs 部分重复，待合并）
│   │
│   ├── sql/                                         # SQL 建表脚本（按功能域分类）
│   │   ├── oa/                                      # OA 模块表
│   │   ├── business/                                # 业务模块表
│   │   ├── cms/                                     # CMS 模块表
│   │   ├── library/                                 # 知识库表
│   │   ├── market/                                  # 市场模块表
│   │   ├── migration/                               # 数据迁移脚本
│   │   ├── bat/                                     # SQL 批处理脚本
│   │   ├── 20260527-public.sql                      # 公共建表脚本（2.1 MB）
│   │   ├── flowengine-service-tables.sql
│   │   ├── attendance_tables_execute.sql
│   │   ├── contract_evaluate_tables.sql
│   │   ├── product_module_tables.sql
│   │   └── ...
│   │
│   ├── script/                                      # 脚本目录
│   │   └── docker/                                  # Docker / docker-compose 配置
│   │
│   ├── .idea/                                       # IntelliJ IDEA 项目配置
│   ├── .run/                                        # IDEA 运行配置
│   ├── .mvn/                                        # Maven Wrapper 配置
│   │
│   ├── QUICKSTART.md                                # 快速开始指南
│   ├── start-app.bat                                # Windows 启动脚本
│   ├── start-spring-boot.bat                        # Spring Boot 启动脚本
│   ├── compile-wf.bat                               # 工作流编译脚本
│   ├── db_check.bat                                 # 数据库检查脚本
│   ├── settings.xml                                 # Maven 配置
│   ├── lombok.config                                # Lombok 配置
│   └── LICENSE                                      # Apache 2.0 许可证
│
├── ruoyi-plus-soybean-master/                       # 前端项目（Vue3 + TypeScript + Soybean UI）
├── FULL_TEST_REPORT.md                              # 全量测试报告
├── TASK_ALIGNMENT_CHECKLIST.md                      # 任务对齐清单
├── TEST-GUIDE.md                                    # 测试指南
└── 前后端功能对比报告.md                              # 前后端功能对比报告
```

---

## 模块清单

> 当前项目共 **130+ Maven 模块**（已统计），按职责分为 8 大类。

| 模块类别 | 数量 | 代表模块 |
|---------|------|---------|
| RuoYi 通用基础（`ruoyi-common-*`） | 22 | core、json、mybatis、redis、satoken、security、tenant、log、web、excel、oss、sms、mail、encrypt、idempotent、ratelimiter、translation、sse、websocket、sensitive、social、job |
| FlowEngine 通用基础（`flowengine-common-*`） | 24 | core、doc、result、exception、security、satoken、mybatis、redis、tenant、log、web、oss、excel、sms、mail、encrypt、idempotent、ratelimit、sensitive、translation、sse、websocket、monitor、social |
| 业务 API 模块（`flowengine-*-api`） | 32 | workflow-api、oaproject-api、im-api、form-api、cms-api、community-api、notice-api、configuration-api、portal-api、home-api、library-api、search-api、market-api、service-api、attendance-api、questionnaire-api、newscollect-api、note-api、wiki-api、ebook-api、report-api、filemanager-api、dynamic-api、carousel-api、formanalysis-api、formtabledocument-api、vote-api、topic-api、topology-api、tool-api、admin-api、api |
| DDD 领域层（`flowengine-*-domain`） | 10 | domain、workflow-domain、oaproject-domain、oaproject-task-domain、monitor-domain、business-domain、form-domain、library-domain、im-domain |
| DDD 基础设施层（`flowengine-*-infrastructure`） | 7 | infrastructure、workflow-infrastructure、system-infrastructure、monitor-infrastructure、business-infrastructure、im-infrastructure、form-infrastructure、formanalysis-infrastructure、library-infrastructure、community-infrastructure、cms-infrastructure、note-infrastructure、newscollect-infrastructure、wiki-infrastructure、ebook-infrastructure、attendance-infrastructure、questionnaire-infrastructure、report-infrastructure |
| DDD 应用层（`flowengine-*-application`） | 5+ | application、workflow-application、oaproject-application、im-application、form-application、library-application（聚合） |
| 扩展业务模块 | 4 | panel、bi、database、onlineform、archtest、cqrs、service、app-admin |
| RuoYi 兼容模块 | 4 | ruoyi-system、ruoyi-system-domain、ruoyi-generator、ruoyi-job |
| 入口与扩展 | 4 | ruoyi-admin、flowengine-app-admin、ruoyi-monitor-admin、ruoyi-snailjob-server |

> ⚠️ **关于模块数量**：模块数较多（130+）是 FlowEngine 当前架构的"历史累积"。详见 [`docs/20260725-模块分布说明.md`](docs/20260725-模块分布说明.md) 中"为什么暂不合并"的论证。

---

## DDD 分层结构

### Domain 层（领域层）

- **包路径**：`org.flowengine.*.domain`
- **依赖规则**：纯 Java，**零框架依赖**（不依赖 Spring / MyBatis / Lombok）
- **核心组件**：
  - **聚合根（Aggregate Root）**：实体一致性边界
  - **实体（Entity）**：有唯一标识的领域对象
  - **值对象（Value Object）**：无标识的不可变对象
  - **领域服务（Domain Service）**：跨聚合的业务逻辑
  - **仓储接口（Repository）**：抽象数据访问，由 Infrastructure 实现
  - **领域事件（Domain Event）**：通过 Spring `ApplicationEvent` 发布

### Application 层（应用层）

- **包路径**：`org.flowengine.*.application`
- **职责**：编排领域逻辑完成用例，事务边界，权限校验
- **核心组件**：
  - **ApplicationService**：用例编排入口
  - **CQRS Command Handler / Query Handler**（通过 `flowengine-cqrs` 调度）
  - **DTO/VO**：数据传输对象（与 Domain 解耦）
  - **MapStruct 转换器**：`*-application` 与 `*-infrastructure` 通过 MapStruct-Plus 互转

### Infrastructure 层（基础设施层）

- **包路径**：`org.flowengine.*.infrastructure`
- **职责**：实现 Domain 定义的仓储接口、与 MyBatis Mapper 对接、缓存、消息发送
- **核心组件**：
  - **Repository Impl**：基于 MyBatis-Plus 的仓储实现
  - **PO（Persistence Object）**：数据库实体
  - **Mapper**：MyBatis Mapper 接口与 XML
  - **Converter**：PO ↔ Entity 转换（MapStruct）
  - **Event Listener**：领域事件监听与处理

### Interface / API 层（接口层）

- **包路径**：`org.flowengine.*.web` 或 `org.flowengine.*.controller`
- **职责**：HTTP / RPC / MQ 入口，DTO 接收与返回
- **核心组件**：
  - **Controller**：`@RestController` + `@SaCheckPermission`
  - **DTO/VO/Query/Form**：API 数据契约
  - **Validation**：`@Valid` + Jakarta Validation
  - **OpenAPI 注解**：`@Operation` + `@Schema`

### Adapter 层（六边形适配器）

- **模块**：`flowengine-adapter`
- **职责**：跨边界技术适配（Controller Adapter、HttpRpcAdapter、MQ Consumer Adapter、多级缓存服务、通知服务、DTO 转换）

---

## 关键设计决策

详见 [`docs/adr/`](docs/adr/) 目录下的 12 份架构决策记录：

| ADR | 标题 | 核心决策 |
|-----|------|---------|
| [ADR-0002](docs/adr/0002-flowable-80-选型.md) | Flowable 8.0 选型 | 选 Flowable 8.0.0 而非 6.x/7.x（性能 + 跨语言） |
| [ADR-0003](docs/adr/0003-mybatis-plus-3516-选型.md) | MyBatis-Plus 3.5.16 选型 | 升级到 3.5.16（修复 Lambda 性能） |
| [ADR-0004](docs/adr/0004-ddd-四层架构.md) | DDD 四层架构 | 严格 Domain/Application/Infrastructure/Interface |
| [ADR-0005](docs/adr/0005-单体模块化架构.md) | 单体模块化架构 | 选择 Modulith 而非微服务 |
| [ADR-0006](docs/adr/0006-依赖倒置原则.md) | 依赖倒置原则 | Domain 零框架依赖 |
| [ADR-0007](docs/adr/0007-统一异常处理.md) | 统一异常处理 | 全局异常 + CQRS 异常转译 |
| [ADR-0008](docs/adr/0008-聚合根命名规范.md) | 聚合根命名规范 | 业务语义清晰 |
| [ADR-0009](docs/adr/0009-文件管理模块.md) | 文件管理模块 | 550+ 黑名单 + 6 层校验 |
| [ADR-0010](docs/adr/0010-流程定义版本兼容.md) | 流程定义版本兼容 | Flowable 8 表结构升级 |
| [ADR-0011](docs/adr/0011-mybatis-plus-3.5.17-升级.md) | MyBatis-Plus 3.5.17 升级 | 跟随官方版本迭代 |
| [ADR-0012](docs/adr/0012-架构问题整改.md) | 架构问题整改 | 模块合并、命名统一、清理冗余 |

---

## 快速开始

### 环境要求

| 软件 | 版本 | 说明 |
|------|------|------|
| **JDK** | **25 LTS** | 必须，`java -version` 应显示 25 |
| **Maven** | **3.9.0+** | 推荐使用项目根目录的 `mvnw` |
| **PostgreSQL** | 14+ | 主数据库（推荐） |
| **MySQL** | 8.0+ | 备选（项目兼容多数据库） |
| **Redis** | 6.0+ | 缓存 |
| **Node.js** | 22 LTS | 仅前端项目需要 |
| **Git** | 2.40+ | 版本控制 |

### 5 分钟上手

```bash
# 1. 克隆仓库
git clone https://github.com/flowengine/flowengine-vue-plus.git
cd flowengine-reborn/RuoYi-Vue-Plus-5.X

# 2. 配置 Maven 镜像（国内加速）
# 编辑 ~/.m2/settings.xml，添加阿里云镜像：
#   <mirror>
#     <id>aliyunmaven</id>
#     <name>Aliyun Maven</name>
#     <url>https://maven.aliyun.com/repository/public</url>
#     <mirrorOf>central</mirrorOf>
#   </mirror>

# 3. 初始化数据库
# 执行 sql/20260527-public.sql + 各模块 SQL

# 4. 修改数据库连接
# 编辑 ruoyi-admin/src/main/resources/application-dev.yml

# 5. 编译项目
mvn clean compile -DskipTests

# 6. 启动应用
mvn -pl ruoyi-admin spring-boot:run

# 或使用启动脚本（Windows）
.\start-app.bat
```

### 验证安装

启动成功后访问：

| 地址 | 说明 |
|------|------|
| http://localhost:8083 | 主应用（默认账号 admin / admin123） |
| http://localhost:8083/doc.html | Knife4j API 文档 |
| http://localhost:8083/actuator | Spring Boot Actuator |
| http://localhost:8083/actuator/cqrs | CQRS 监控端点 |

---

## 构建与部署

### Maven 构建

```bash
# 完整构建（跳过测试）
mvn clean package -DskipTests

# 构建并运行单元测试
mvn clean test

# 构建指定模块
mvn clean package -pl ruoyi-admin -am

# 构建并发布到本地仓库
mvn clean install -DskipTests
```

### Docker 部署

```bash
# 进入 Docker 脚本目录
cd script/docker

# 一键启动所有中间件 + 应用
docker-compose up -d

# 查看运行状态
docker-compose ps
```

### 生产环境部署建议

1. **使用反向代理**：Nginx / OpenResty 统一入口
2. **集群部署**：至少 2 个应用实例 + Nginx 负载均衡
3. **数据库主从**：PostgreSQL 主从 / MySQL MGR
4. **Redis 集群**：Redis Sentinel 或 Cluster
5. **配置中心**：建议迁移到 Nacos / Apollo（详见 [`docs/20260725-PROJECT_QUALITY_ASSESSMENT.md`](docs/20260725-PROJECT_QUALITY_ASSESSMENT.md) §4 安全改进路线图）
6. **监控告警**：Spring Boot Admin + Prometheus + Grafana
7. **日志采集**：Filebeat + ELK / Loki
8. **CI/CD**：建议引入 GitHub Actions / GitLab CI（详见 `docs/20260421-MAVEN-BUILD-CONSTRAINTS.md`）

---

## 配置说明

### 多环境配置

| 文件 | 用途 | 加载方式 |
|------|------|---------|
| `application.yml` | 公共配置（端口、Servlet、Flowable、Captcha、日志） | 始终加载 |
| `application-dev.yml` | 开发环境（本地数据库、Debug 日志） | `spring.profiles.active=dev` |
| `application-prod.yml` | 生产环境（连接池调优、生产数据库） | `spring.profiles.active=prod` |
| `application-modules.yml` | **模块开关**（按业务模块启用/禁用） | 引入到 application.yml |

### 模块开关（application-modules.yml）

通过 `flowengine.*.enabled=true/false` 控制模块运行时启用：

```yaml
flowengine:
  workflow:
    enabled: true     # 启用工作流
  im:
    enabled: false    # 禁用 IM
  form:
    enabled: true     # 启用表单设计
  # ...
```

> **打包策略**：所有 `flowengine-*` 模块在 `ruoyi-admin` 中都标记为 `<optional>true</optional>`，默认会打包进应用，可通过 Maven Profile 排除。

### 安全配置（生产前必须修改）

> ⚠️ **重要提示**：当前 `application-prod.yml` 中**硬编码了生产数据库密码**，开源前必须修复。详见 [`docs/20260725-PROJECT_QUALITY_ASSESSMENT.md`](docs/20260725-PROJECT_QUALITY_ASSESSMENT.md) §4.2。

```yaml
# 推荐：通过环境变量注入敏感配置
spring:
  datasource:
    password: ${DB_PASSWORD}
sa-token:
  jwt-secret-key: ${JWT_SECRET}
```

---

## 文档导航

### 📘 架构与设计

- [`docs/20260404-项目架构说明文档.md`](docs/20260404-项目架构说明文档.md) — 项目整体架构说明
- [`docs/20260410-项目结构说明文档.md`](docs/20260410-项目结构说明文档.md) — 模块结构详细说明
- [`docs/20260413-FULL-ARCHITECTURE-ASSESSMENT.md`](docs/20260413-FULL-ARCHITECTURE-ASSESSMENT.md) — 完整架构评估报告
- [`docs/20260725-架构问题总结报告.md`](docs/20260725-架构问题总结报告.md) — 架构问题与整改总结
- [`docs/20260725-模块分布说明.md`](docs/20260725-模块分布说明.md) — 32 个 `-api` 模块的合并判断
- [`docs/20260725-通用层职责分工约定.md`](docs/20260725-通用层职责分工约定.md) — `ruoyi-common-*` vs `flowengine-common-*`
- [`docs/20260725-非标准模块分布说明.md`](docs/20260725-非标准模块分布说明.md) — `flowengine-form` / `flowengine-im` 分布说明
- [`docs/adr/`](docs/adr/) — 12 份架构决策记录（ADR）

### 🔧 开发与规范

- [`docs/20260409-DDD实施细则.md`](docs/20260409-DDD实施细则.md) — DDD 实施规范
- [`docs/20260408-编码规范.md`](docs/20260408-编码规范.md) — 编码规范
- [`docs/20260418-CODE_REVIEW_RULES.md`](docs/20260418-CODE_REVIEW_RULES.md) — Code Review 规则
- [`docs/20260418-SECURITY_RULES.md`](docs/20260418-SECURITY_RULES.md) — 安全编码规范（670 行）
- [`docs/20260418-CODE_QUALITY_REPORT.md`](docs/20260418-CODE_QUALITY_REPORT.md) — 代码质量报告

### 🚀 构建与升级

- [`QUICKSTART.md`](QUICKSTART.md) — 快速开始指南（3 分钟）
- [`docs/spring-boot-4.1.0-upgrade-checklist.md`](docs/spring-boot-4.1.0-upgrade-checklist.md) — Spring Boot 4.1 升级清单
- [`docs/UPGRADE-RECORD.md`](docs/UPGRADE-RECORD.md) — 升级记录
- [`docs/20260421-MAVEN-BUILD-CONSTRAINTS.md`](docs/20260421-MAVEN-BUILD-CONSTRAINTS.md) — Maven 构建约束
- [`docs/20260424-BUILD_GUIDE.md`](docs/20260424-BUILD_GUIDE.md) — 构建指南

### 📊 质量与运维

- [`docs/20260725-PROJECT_QUALITY_ASSESSMENT.md`](docs/20260725-PROJECT_QUALITY_ASSESSMENT.md) — **开源项目质量综合评估报告**
- [`docs/20260725-flowengine-cqrs全面健壮化实施报告.md`](docs/20260725-flowengine-cqrs全面健壮化实施报告.md) — CQRS 健壮化报告
- [`docs/20260725-全项目架构问题修复报告.md`](docs/20260725-全项目架构问题修复报告.md) — 全项目修复报告
- [`docs/20260610-REDIS_CONSOLE.md`](docs/20260610-REDIS_CONSOLE.md) — Redis 控制台使用
- [`docs/20260710-定时任务日志控制-ConsoleLog.md`](docs/20260710-定时任务日志控制-ConsoleLog.md) — 定时任务日志

### 🔄 迁移文档

- [`doc/20260331-flowengine-migration-report.md`](doc/20260331-flowengine-migration-report.md) — FlowEngine 迁移报告
- [`doc/20260331-flowsvc-migration-report.md`](doc/20260331-flowsvc-migration-report.md) — FlowSvc 迁移报告
- [`doc/20260402-迁移功能对照表.md`](doc/20260402-迁移功能对照表.md) — 迁移功能对照表
- [`docs/20260430-新版FlowEngine路径清单.md`](docs/20260430-新版FlowEngine路径清单.md) — 新版路径清单

---

## 质量与评估

### 综合评级（2026-07-25）

| 维度 | 评分 | 评价 |
|------|------|------|
| **技术栈先进性** | ⭐⭐⭐⭐⭐ (5/5) | JDK 25 LTS + Spring Boot 4.x + Flowable 8.0，2026 第一梯队 |
| **架构设计** | ⭐⭐⭐⭐ (4/5) | DDD + 六边形 + CQRS + Modulith 落地严谨 |
| **代码质量** | ⭐⭐⭐⭐ (4/5) | 规范统一，RuntimeException/TODO 修复完成 |
| **安全性** | ⭐⭐⭐ (3/5) | 防护体系完整，但生产密码硬编码待修复 |
| **测试覆盖率** | ⭐⭐ (2/5) | ArchUnit 已引入，但覆盖率仅 ~8% |
| **CI/CD** | ⭐⭐ (2/5) | 有 Dockerfile，无 GitHub Actions |
| **文档完整性** | ⭐⭐⭐⭐ (4/5) | 95+ 份文档，远超一般开源项目 |
| **可升级性** | ⭐⭐⭐⭐ (4/5) | 升级路径清晰 |

**综合评级：⭐⭐⭐⭐☆ (3.9/5.0)**

> 📋 **详细评估**：见 [`docs/20260725-PROJECT_QUALITY_ASSESSMENT.md`](docs/20260725-PROJECT_QUALITY_ASSESSMENT.md)

### 开源建议

- ✅ **可以发布**：技术亮点（DDD + JDK 25 + Flowable 8.0）在国内开源领域有显著辨识度
- 🔴 **发布前必须修复**：
  - 生产密码硬编码（详见 §4.2）
  - 引入 CI/CD（GitHub Actions）
  - 提升单元测试覆盖率至 60%+

---

## 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源。

---

## 编译注意事项

### 环境要求

- **JDK 25**（必需）：项目硬性要求，`pom.xml` 中 `<java.version>25</java.version>`
- Maven 3.9.x（推荐 3.9.11 或 3.9.14）
- （可选）`dev/` 目录已内置 **Maven Daemon (mvnd)**，无需单独安装

### 快速编译（推荐）

项目根目录自带 `dev/` 开发工具目录，内置 mvnd 和快捷脚本：

```bash
# 增量编译（只编译 ruoyi-admin 及其依赖闭包，日常开发推荐）
dev\build-fast.bat            # Windows CMD
bash dev/build-fast.sh        # Git Bash

# 全量并行重建（clean install，跳过测试）
dev\build-all.bat
```

脚本使用相对路径，clone 仓库后可直接使用（需本机配置 `JAVA_HOME` 指向 JDK 25）。

### 传统 Maven 命令

```bash
# 全量编译（跳过测试）
mvn clean install -DskipTests

# 增量编译（日常开发，不要每次 clean）
mvn -pl ruoyi-admin -am install -DskipTests

# 只编译某个模块及其依赖闭包
mvn -pl <module> -am install -DskipTests
```

### ⚠️ 并行构建注意事项（Windows）

1. **并行不稳定**：本项目在 Windows 上使用 `-T 1C` 并行编译时，可能随机遇到
   `Could not acquire lock` / `Error while storing the mojo status` /
   `AccessDeniedException`（多模块文件竞态）。失败后**重试一次通常可通过**；
   若频繁失败，改用 `-T 4` 或串行 `-T 1`。
2. **mvnd 并行同样受影响**：`dev/` 内置脚本默认 `-T 1C`，遇锁冲突时可手动降级：
   ```bash
   dev\maven-mvnd-1.0.6-windows-amd64\bin\mvnd.cmd -T 4 -pl ruoyi-admin -am install -DskipTests
   ```
3. **Maven 版本影响默认插件版本**：不同 Maven 小版本的默认 `maven-jar-plugin`
   版本不同（3.9.11 → 3.4.1，3.9.14 → 3.5.0）。若遇到
   `You have to use a classifier to attach supplemental artifacts`，在根 `pom.xml`
   的 `<pluginManagement>` 中显式锁定插件版本。
4. **编译前清理残留进程**：残留的 Maven/Java 进程会锁文件（表现为
   `AccessDeniedException`），编译前建议 `tasklist | findstr java` 检查并清理。

### 常见编译错误速查

| 报错 | 原因 | 解决 |
|---|---|---|
| `Could not extract version from ""` | fork 编译找不到 javac（PATH 缺 JDK） | 移除 `<fork>true</fork>`，或把 JDK 加入 PATH |
| `You have to use a classifier...` | 空 jar 模块 / Maven 默认插件版本漂移 | 移除空模块，或锁定 `maven-jar-plugin` 版本 |
| `Could not acquire lock` | Windows 并行构建锁冲突 | 重试，或降并行度 `-T 4` / `-T 1` |
| `Error while storing the mojo status` | 并行写入 target 状态文件冲突 | 清理 `target/maven-status`，降并行度重试 |

### 加速建议

- 日常开发用**增量编译**（不要每次 `clean install`，clean 会全量重编）。
- 加大 Maven JVM 内存：`export MAVEN_OPTS="-Xmx4g -Xms1g -XX:+UseG1GC"`
- mvnd daemon 堆内存可在 `~/.m2/mvnd.properties` 中配置（本机已配 `-Xmx4g`）。
- 依赖已缓存时加 `-o`（离线）跳过网络检查，进一步提速。

---

## 联系方式

- 🌐 官网：https://flowengine.com
- 💻 GitHub：https://github.com/flowengine/flowengine-vue-plus
- 📧 邮箱：flowengine@example.com
- 💬 微信群：见官网公告

---

<p align="center">
  <sub>Built with ❤️ by FlowEngine Team · Powered by JDK 25 + Spring Boot 4 + Flowable 8.0</sub>
</p>
