# DDSOFT企业级综合 OA 工作流平台

![JDK](https://img.shields.io/badge/JDK-25%20LTS-blue.svg)![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-green.svg)![Flowable](https://img.shields.io/badge/Flowable-8.0.0-orange.svg)![MyBatis-Plus](https://img.shields.io/badge/MyBatis--Plus-3.5.18.1-blueviolet.svg)![Sa-Token](https://img.shields.io/badge/Sa--Token-1.46.0-yellow.svg)![Architecture](https://img.shields.io/badge/Architecture-DDD%20%2B%20Clean%20%2B%20Hexagonal-red.svg)![Frontend](https://img.shields.io/badge/前端-Vue3%20%2B%20TypeScript%20%2B%20Soybean-brightgreen.svg)![License](https://img.shields.io/badge/License-DDSoft%20%E8%87%AA%E5%AE%9A%E4%B9%89%E5%8D%8F%E8%AE%AE-red.svg)

---

## 写在前面

AI 时代写代码的门槛被拉到前所未有的低度。人人都能通过 AI 生成各种系统，市场不缺 OA；但如果 OA **不是自己的**、**自己没有代码**，数据不安全、功能没法扩展、定制受限、开发受限，这同样不能被接受。同类型的系统不需要那么多人重复生成、浪费 tokens，需要有人懂需求、理解业务，有产品打磨、架构沉淀与系统工程经验，先做出一个成熟的系统，再把代码开放出来。作者在此行业 15 年，自费 token、用爱发电，依据最佳实践与多年产品经理、项目经理、销售总监的经验，输出一套综合办公系统并开放代码，邀请有兴趣的同仁一起添砖加瓦，最终做一个普惠行业的企业级办公系统。

**现在招募**：合同模块、会议模块、知识管理模块的产品经理，一起添砖加瓦。

## 关于作者

陈伟华在 OA 行业从业 **15 年**，积累了一线产品设计 > 市场业务 > 产品开发 > 项目实施 > 上线运维的全过程经验，服务过上千个客户的各类系统项目；参与多个超大型综合 OA 产品（门户、流程、文件、信息、项目、会议、公文、人事、CRM、IM、应用管理、移动办公等）的产品规划设计、研发、交付与运维管理。

## 理念：技术平权，功能平权

- 个人用户、中小企业（**合并用户数少于 1000 人，即不超过 999 人的单位**）全部免费（可商用），源码可见，并提供免费技术支持与安全支持。
- 不设社区版、不设商业版，所有用户功能一模一样，不因是否付费而在功能上区别对待（部分单独定制开发的功能除外）。
- 不靠阉割功能搞增值、不搞差异化收费；所有用户均享有完整功能与技术支持、安全维护服务。

## 使用须知

1. **请勿移除**登录页与系统首页底部的「技术支持」标识、弹框与其内链接（确需移除的，须先取得书面授权；否则构成违约并丧失使用许可）。
2. **企业商用请先登记**：单位商用上线可访问前，请提前发邮件至 `18826425029@qq.com`，提供单位名称、使用用户数、联系人、联系手机，即可免费商用，不产生任何费用；未登记的单位无权使用本项目及其所有相关附属品。

## 授权说明（使用本产品前您同意）

- **达到或超过 1000 人**（合并用户数 1000 人及以上）：须另行取得书面授权，按商业授权价目执行（见 `COMMERCIAL.md`）。
- **分发与对外服务**（二次开发销售 / 对外分发 / 对外服务 / SaaS）：一律禁止；确需开展的须事先取得书面授权。
- **二次开发或衍生品**：衍生成果的**著作财产权归广东思软信息科技有限公司**，乙方仅保留本单位内部实施许可，并须在投入使用后 30 日内提交源代码（详见 `LICENSE` 第 5 条）。
- **不移除**登录页与系统首页底部的「技术支持」标识、弹框与其内链接（确需移除的，须先取得书面授权；否则构成违约并丧失使用许可）。

## 作者靠什么生活

- OA 系统源码可见、内部使用免费，不对功能做任何形式的收费。
- 收入来自打赏、捐赠、代运维、培训、线下服务、OEM 服务；部署、培训、上门定制等为服务本身付费，不需要以上服务的不用付费。
- **OEM 服务**：咨询 / 技术服务 / 运维单位可低成本 OEM 专属版本对外服务。
- 您也可以成为**认证服务工程师**，为本项目用户提供线下或一对一服务。
- 觉得有用，就拿去用；遇到问题，提 Issue；有余力，贡献代码。一个人走得快，一群人走得远。

---

## 目录

- [项目简介](#项目简介)
- [技术栈](#技术栈)
- [主要功能](#主要功能)
- [项目结构与模块架构](#项目结构与模块架构)
- [新模块准入检查清单](#新模块准入检查清单)
- [快速开始](#快速开始)
- [构建与部署](#构建与部署)
- [配置说明](#配置说明)
- [许可证](#许可证)
- [编译注意事项](#编译注意事项)
- [联系方式](#联系方式)

---

## 项目简介

**FlowEngine** 是一款面向中大型企业的**综合 OA + 工作流 + 业务中台**一体化平台，基于开源框架 [RuoYi-Vue-Plus](https://gitee.com/dromara/RuoYi-Vue-Plus) 深度重构，采用 **DDD（领域驱动设计）+ Clean Architecture（整洁架构）+ Hexagonal Architecture（六边形架构）** 组合架构，集成 **Flowable 8.0** 流程引擎。

### 项目定位

| 维度   | 说明                                                    |
| ---- | ----------------------------------------------------- |
| 架构形态 | **单体模块化（Modulith）**：一次部署，Maven 模块按需启用/禁用              |
| 架构理论 | DDD + Clean Architecture + Hexagonal 组合落地             |
| 流程引擎 | **Flowable 8.0.0**（核心工作流引擎）                           |
| 运行环境 | JDK 25 LTS + Spring Boot 4.1.2                        |
| 权限模型 | Sa-Token + RBAC + 数据权限 + 多租户隔离（本项目并不重视此功能）            |
| 前端   | Vue 3 + TypeScript + Soybean Admin（独立仓库 `ddsoft-web`） |

### 核心特性

- **模块化 DDD**：业务模块统一为「聚合 POM + `*-domain / *-infrastructure / *-application / *-api` 四件套平铺」布局（33 个业务模块已全部达标），包名遵循 `org.flowengine.{module}.{layer}` 规范
- **CQRS 调度框架**：`flowengine-cqrs` 提供 Dispatcher、拦截器链、异步/批量/调度执行器与 Actuator 监控端点
- **可插拔 AutoConfiguration**：业务模块通过 `@ConditionalOnProperty` + `AutoConfiguration.imports` 实现可选装配
- **架构守护**：ArchUnit 架构测试强制依赖规则，防止分层腐化
- **多租户**：租户隔离、租户套餐、按租户初始化系统数据

---

## 技术栈

### 核心框架与运行时

| 组件           | 版本       | 说明                                                     |
| ------------ | -------- | ------------------------------------------------------ |
| Java / JDK   | 25 LTS   | Virtual Threads、ZGC                                    |
| Spring Boot  | 4.1.2    | 基础框架                                                   |
| Flowable     | 8.0.0    | 工作流引擎（引擎 + Spring Boot Starter + DMN + Event Registry） |
| MyBatis-Plus | 3.5.18.1 | 增强 ORM                                                 |
| Sa-Token     | 1.46.0   | 身份认证与授权                                                |

### 数据与存储

| 组件                         | 版本     | 说明                  |
| -------------------------- | ------ | ------------------- |
| PostgreSQL                 | 18     | 主数据库（推荐）            |
| MySQL / Oracle / SQLServer | -      | 兼容多数据库              |
| Redis                      | 7.x    | 缓存 / 分布式锁（Redisson） |
| Redisson                   | 4.8.0  | Redis 客户端 / 分布式锁    |
| Caffeine                   | 3.3.1  | 本地缓存（L1）            |
| AWS SDK v2                 | 2.58.0 | S3 / MinIO 对象存储     |

### 工具与中间件

| 组件                         | 版本            | 用途           |
| -------------------------- | ------------- | ------------ |
| Hutool                     | 5.8.48        | Java 工具集     |
| MapStruct / MapStruct-Plus | 1.6.3 / 1.5.3 | 编译期对象映射      |
| Lombok                     | 1.18.48       | 语法糖          |
| Lock4j                     | 2.2.7         | 分布式锁         |
| SnailJob                   | 1.9.0         | 分布式任务调度      |
| Resilience4j               | 2.4.0         | 熔断 / 限流      |
| SpringDoc / Knife4j        | 3.2.0 / 4.5.0 | OpenAPI 3 文档 |
| Fastexcel                  | 1.3.0         | Excel 导入导出   |
| Sms4j                      | 3.3.5         | 短信聚合         |
| JustAuth                   | 1.16.7        | 第三方登录        |
| ip2region                  | 3.3.8         | IP 地址解析      |

### 安全与质量

| 组件                               | 版本         | 用途      |
| -------------------------------- | ---------- | ------- |
| OWASP Java HTML Sanitizer        | 20261110.1 | XSS 防护  |
| BouncyCastle                     | 1.87       | 加密算法    |
| Testcontainers                   | 1.20.6     | 集成测试容器化 |
| ArchUnit                         | 1.5.1      | 架构测试    |
| JUnit 5 / Mockito / Rest Assured | -          | 测试框架    |

---

## 主要功能

### 系统管理

- 用户、角色、菜单、部门、岗位管理
- 字典、参数、客户端管理
- 租户管理、租户套餐（多租户）
- 数据权限（`@DataScope`）、按钮权限（`@SaCheckPermission`）

### 工作流管理（核心）

- 流程设计器（可视化设计）、流程部署 / 定义 / 实例管理
- 审批：通过、驳回、转办、委派、加签、减签
- 会签、或签、票签
- 流程监控、流程历史、流程跟踪
- 流程权限（流程级、表单字段级）、流程表单绑定
- 流程分类、业务模块流程

### OA 协同办公

- 通知公告、即时通讯（IM 私聊 / 群聊 / 文件 / 消息已读 / 群文件夹归档）
- 表单设计器（动态表单 + 业务表单）、在线表格文档、Avue 风格动态表单
- 知识库 / Wiki / 笔记、电子书 / 图书馆
- 项目管理（项目、阶段、模板、成员）、任务管理、会议管理
- 考勤管理、新闻采集、主页工作台（Panel 面板）
- OKR 目标管理（目标 / 关键结果 / 对齐 / 参与人 / 抄送 / 统计 / 团队）、预约与日程、日历协作

### 业务中台

- 应用市场、服务管理（工单 / 业务主题 / 套餐）
- BI 商业智能报表、CMS 内容管理
- 数据库管理（SQL 编辑器、动态数据源）
- 文件管理、轮播图、投票、话题、问卷调查
- CRM 客户关系（客户 / 商机 / 合同子域 / 报表 / 导入）、超级表单实例、低代码设计器（Studio）

### 社区与互动

- 社区论坛（帖子、评论、点赞）、问卷调查
- 电子书 / 图书馆、投票、话题

### 运维监控

- 服务监控（Spring Boot Admin）
- 日志监控（操作日志、登录日志、异常日志）
- 缓存监控（Redis Console）、SQL 监控（p6spy）
- 健康检查（Spring Boot Actuator + CQRS 端点）

### 安全特性

- Sa-Token + JWT 认证
- XSS 防护（OWASP HTML Sanitizer）
- SQL 注入防护（MyBatis-Plus LambdaQueryWrapper）
- BCrypt 密码加密、二级认证（`@SaCheckSafe`）
- 限流（`@RateLimiter`）、幂等（`@RepeatSubmit`）
- 敏感数据脱敏、文件上传安全校验（扩展名黑名单 + 魔数 + 脚本内容）

---

## 项目结构与模块架构

### 架构分层

```
┌──────────────────────────────────────────────────────────────┐
│ 启动入口   flowengine-server（唯一可运行应用，端口 8083）      │
├──────────────────────────────────────────────────────────────┤
│ 管理端     flowengine-admin（聚合）· flowengine-app-admin       │
├──────────────────────────────────────────────────────────────┤
│ 业务模块   标准四件套（33）/ 部分层（4）/ 单 jar（4）（见下表）      │
├──────────────────────────────────────────────────────────────┤
│ 核心层     flowengine-common · domain · infrastructure ·       │
│            application · application-oa · cqrs · adapter       │
├──────────────────────────────────────────────────────────────┤
│ 系统基础    flowengine-common · modules · extend（聚合）       │
│            flowengine-domain · infrastructure · cqrs          │
└──────────────────────────────────────────────────────────────┘
```

> 业务模块内依赖方向单向不可逆：`domain ← infrastructure ← application ← api`，由 ArchUnit 架构测试守护。

### 标准模块模板

开源基线要求业务模块统一为**标准 DDD 四件套**（以 `flowengine-wiki` 为模板）：

```
flowengine-wiki/                      # 聚合 POM（packaging=pom，无 src）
├── pom.xml                           # <modules> 平铺引用四件套
flowengine-wiki-domain/               # 领域层：实体 / 聚合根 / 值对象 / 仓储接口 / 领域服务
flowengine-wiki-infrastructure/       # 基础设施层：PO / Mapper / 仓储实现 / 缓存
flowengine-wiki-application/          # 应用层：应用服务 / DTO / 用例编排
flowengine-wiki-api/                  # Web/接口层：Controller + 对外 DTO
```

- 包名 `org.flowengine.{name}.{layer}`，子模块 parent 直挂根 pom（`relativePath ../pom.xml`）
- 符合标准的模块（**33 个**）：
  - 基线 13 个：wiki / form / report / im / community / workflow / formanalysis / questionnaire / ebook / attendance / newscollect / note / filemanager
  - 2026-08-25 四件套化完成（13 个，`topology` 已于后续版本移除）：market / notice / service / tool / formtabledocument / dynamic / configuration / carousel / vote / search / topic / portal / oaproject
  - 2026-09 后新建 / 四件套化（7 个）：avue / crm / okr / reservation / studio / super-form / home（`home` 由三层升级为完整四件套）

### 项目结构

```
Ddsoft-oa-Service/                      # 后端主仓库（本仓库）
├── pom.xml                             # 根 POM（revision=6.0.0，聚合 48 个顶层模块 / 179 个 jar 模块）
├── LICENSE                             # DDSoft 开源使用许可协议
├── EULA.md                             # 软件许可及服务协议（用户协议）
│
├── flowengine-server/                   # 【Web 入口】唯一可运行应用（DromaraApplication，端口 8083）
├── flowengine-admin/                    # 【管理端】管理后台聚合（admin-api：913 java / 134 ctrl）
├── flowengine-app-admin/                # 【管理端】应用管理模块（System*Config + Newtab*）
│
├── flowengine-modules/                  # 系统业务模块聚合（含 flowengine-system 系统管理）
├── flowengine-extend/                   # 预留扩展模块（pom 聚合壳）
│
├── flowengine-common/                  # FlowEngine 通用基础库（聚合，20 子模块）
├── flowengine-domain/                  # 核心领域层（纯 Java，零框架依赖）
├── flowengine-infrastructure/          # 核心基础设施层（事件存储 / ReadModel / Cache）
├── flowengine-application/             # 核心应用层（ApplicationService / CQRS Handler）
├── flowengine-application-oa/          # OA 应用服务聚合（菜单/市场/会议/项目/任务/协同）
├── flowengine-cqrs/                    # CQRS 调度框架（Dispatcher + 8 拦截器 + 异常转译）
├── flowengine-adapter/                 # 六边形架构适配器层（Controller / RPC / MQ / 多级缓存）
│
│   # —— 业务模块：标准 DDD 四件套（聚合 pom + 四件套子模块平铺于根目录，33 个）——
│
├── flowengine-wiki/  +  -domain/-infrastructure/-application/-api    # Wiki 知识库（标准模板）
├── flowengine-form/  +  -domain/-infrastructure/-application/-api    # 表单设计
├── flowengine-im/    +  -domain/-infrastructure/-application/-api    # 即时通讯
├── flowengine-workflow/ + -domain/-infrastructure/-application/-api  # 工作流（Flowable）
├── flowengine-community/ + -domain/-infrastructure/-application/-api # 社区论坛
├── flowengine-report/ + -domain/-infrastructure/-application/-api    # 报表
├── flowengine-formanalysis/ + ...                                     # 表单分析
├── flowengine-questionnaire/ + ...                                    # 问卷调查
├── flowengine-ebook/ + ...                                            # 电子书
├── flowengine-attendance/ + ...                                       # 考勤打卡
├── flowengine-newscollect/ + ...                                      # 新闻采集
├── flowengine-note/ + ...                                             # 笔记
├── flowengine-filemanager/ + ...                                      # 文件管理
├── flowengine-market/ + ...                                           # 应用市场
├── flowengine-notice/ + ...                                           # 通知公告
├── flowengine-service/ + ...                                          # 服务管理（工单/主题/套餐）
├── flowengine-tool/ + ...                                             # 工具箱
├── flowengine-formtabledocument/ + ...                                # 表格文档
├── flowengine-dynamic/ + ...                                          # 动态数据/表单
├── flowengine-configuration/ + ...                                    # 系统配置
├── flowengine-carousel/ + ...                                         # 轮播图
├── flowengine-vote/ + ...                                             # 投票
├── flowengine-search/ + ...                                           # 全文搜索
├── flowengine-topic/ + ...                                            # 话题
├── flowengine-portal/ + ...                                           # 门户扩展
├── flowengine-oaproject/ + ...                                        # OA 项目/任务/会议管理
├── flowengine-avue/ + ...                                             # Avue 风格动态表单
├── flowengine-crm/ + ...                                              # CRM 客户/商机/合同子域
├── flowengine-okr/ + ...                                              # OKR 目标管理
├── flowengine-reservation/ + ...                                      # 预约/日程
├── flowengine-studio/ + ...                                           # 低代码设计器
├── flowengine-super-form/ + ...                                       # 超级表单实例
│
│   # —— 业务模块：部分层（业务迭代时补全四件套）——
│
├── flowengine-library/            # 知识库（domain/infrastructure/api，缺 application）
├── flowengine-cms/                # 内容管理（domain/infrastructure，缺 application/api）
├── flowengine-business/           # 商机管理（domain/infrastructure/application-business）
├── flowengine-monitor/            # 监控域（domain/infrastructure/application-monitor）
│
│   # —— 业务模块：单 jar ——
│
├── flowengine-panel/      # 工作台/仪表盘面板
├── flowengine-database/   # 数据库管理（SQL 编辑器 + 动态数据源）
├── flowengine-bi/         # BI 商业智能报表
├── flowengine-app-admin/  # 应用管理（System*Config + Newtab*，单 jar）
│
├── dev/                                # 开发工具（mvnd + 快捷构建脚本）
├── docs/ doc/                          # 项目文档（本地维护，未随仓库发布）
└── script/                             # 运维脚本（Docker 等，未随仓库发布）
```

> 模块分类全景与完整清单（含各模块代码量、Controller 数、标准化状态）见 `docs/20260825-模块架构说明书.md`。存量业务模块已全部完成 DDD 四件套标准化（2026-08-25），剩余可选治理项见该文档「六」节。
>
> 前端项目为独立仓库 **`ddsoft-web`**（Vue 3 + TypeScript + Soybean Admin），与本仓库分开管理。

---

## 新模块准入检查清单

> 新增业务模块 `flowengine-{name}` 在合并至 `main` / 发布前，须逐条自检并通过架构评审。本清单基于「标准模块模板」（以 `flowengine-wiki` 为基线），由 ArchUnit 架构测试兜底。存量业务模块已于 2026-08-25 起陆续完成四件套对齐（截至 2026-11-09 共 33 个标准模块）；**新模块一律从零达标，不允许「历史包袱」式例外**。

### A. 命名与结构（强制）

- [ ] 模块名 `flowengine-{name}`；聚合 POM `packaging=pom` 且**无 `src/`**；四件套子模块 `-domain / -infrastructure / -application / -api` **平铺于仓库根目录**（非嵌套在聚合目录内）
- [ ] 子模块 parent 直挂根 POM：`relativePath ../pom.xml`；版本统一由根 POM `<dependencyManagement>` 管理，**子模块 pom 不写死版本号**
- [ ] 包名 `org.flowengine.{name}.{layer}`，与模块名、目录一一对应，无拼写漂移
- [ ] 确属纯接口型、无需四层的轻量模块，须注明理由并经架构负责人批准（`market` / `notice` 等历史上曾为单 `api` 模式，2026-08-25 已全部四件套化，已无既有先例可循）

### B. 分层与依赖（强制 · ArchUnit 守护）

- [ ] 依赖方向严格单向：`domain ← infrastructure ← application ← api`，**禁止反向依赖与循环依赖**
- [ ] `domain` 层零框架依赖（纯 Java）：不放 Mapper / Controller / Spring 注解 / 基础设施实现
- [ ] Web / `Controller` **仅存在于 `-api` 层**；`-application` 不放 Controller，`-infrastructure` / `-domain` 不放 Controller
- [ ] 跨模块调用走核心层（`flowengine-application` / `application-oa` / `adapter`）或对方 `-api`，禁止业务模块之间循环依赖

### C. 配置与安全（强制）

- [ ] **无硬编码密码 / 密钥 / 内网地址**；配置走 `application-{env}.yml` + 配置中心，敏感项一律占位符化
- [ ] 新增建表走 Flyway 迁移（`script/ddl/postgresql/migrations`），不将 `CREATE TABLE` 散落于业务代码
- [ ] 新增对外端点默认需鉴权，并补充权限 / 角色说明
- [ ] 不引入与现有组件重复的重型依赖（重复 ORM / 缓存 / JSON 库等）；确需引入须说明理由

### D. 不重复与职责单一（评审）

- [ ] 不与现有模块功能重叠（先查 `docs/20260825-模块架构说明书.md` 模块清单）；确有交集须**复用而非新建**
- [ ] 不属于「应在 `flowengine-admin` 管理端实现」的既有管理功能，避免与 `community-api` / `market-api` / `oaproject-api` 等已存在的管理接口重复

### E. 质量与文档（准入门槛）

- [ ] 模块根目录有 `README.md`（定位、功能、关键表、接口范围），或在仓库模块清单中登记
- [ ] 编译通过（`mvn -pl flowengine-{name}-api -am compile` 或全量），不引入新的编译告警
- [ ] 若涉及架构规则，补充 / 更新 ArchUnit 测试，CI 通过
- [ ] 在根 `pom.xml` `<modules>` 登记，并在本 README「项目结构」章节补充条目

---

## 快速开始

### 环境要求

| 软件         | 版本     | 说明                                               |
| ---------- | ------ | ------------------------------------------------ |
| JDK        | 25 LTS | 必需，`pom.xml` 中 `<java.version>25</java.version>` |
| Maven      | 3.9.x  | 推荐 3.9.14，或使用 `dev/` 内置 mvnd                     |
| PostgreSQL | 18     | 主数据库（推荐）                                         |
| MySQL      | 8.0+   | 备选                                               |
| Redis      | 6.0+   | 缓存                                               |
| Node.js    | 22 LTS | 仅前端需要                                            |
| Git        | 2.40+  | 版本控制                                             |

### 5 分钟上手

```bash
# 1. 克隆后端仓库
git clone https://github.com/llm52283/oa-service.git
cd oa-service

# 2. 初始化数据库
# 数据库脚本（DDL + 种子数据）位于 script/ 目录，按模块导入 PostgreSQL

# 3. 修改数据库连接
# 编辑 flowengine-server/src/main/resources/application-dev.yml
#   （数据源 / Redis 密码按本机环境调整）

# 4. 编译项目
mvn clean compile -DskipTests

# 5. 启动应用（端口 8083）
mvn -pl flowengine-server spring-boot:run
```

### 验证安装

| 地址                                                               | 说明                         |
| ---------------------------------------------------------------- | -------------------------- |
| [http://localhost:8083](http://localhost:8083)                   | 主应用（默认账号 admin / admin123） |
| [http://localhost:8083/doc.html](http://localhost:8083/doc.html) | Knife4j API 文档             |
| [http://localhost:8083/actuator](http://localhost:8083/actuator) | Spring Boot Actuator       |

---

## 构建与部署

### Maven 构建

```bash
# 全量构建（跳过测试）
mvn clean package -DskipTests

# 增量编译（日常开发，避免每次 clean）
mvn -pl flowengine-server -am install -DskipTests

# 构建指定模块及其依赖闭包
mvn -pl <module> -am install -DskipTests
```

### Docker 部署

```bash
cd script/docker
docker-compose up -d
```

### 生产环境建议

1. 反向代理：Nginx 统一入口
2. 集群部署：3000以用户以下不用集群。如果要至少 2 个应用实例 + 负载均衡
3. 数据库主从、Redis Sentinel / Cluster
4. 配置中心：敏感配置通过环境变量注入（如 `${DB_PASSWORD}`）
5. 监控告警：Spring Boot Admin + Prometheus + Grafana

---

## 配置说明

### 多环境配置

| 文件                        | 用途                                   | 加载方式                          |
| ------------------------- | ------------------------------------ | ----------------------------- |
| `application.yml`         | 公共配置（端口、Servlet、Flowable、Captcha、日志） | 始终加载                          |
| `application-dev.yml`     | 开发环境（本地数据库、Debug 日志）                 | `spring.profiles.active=dev`  |
| `application-prod.yml`    | 生产环境（连接池调优、生产数据库）                    | `spring.profiles.active=prod` |
| `application-modules.yml` | 模块开关（按业务模块启用/禁用）                     | 引入到 application.yml           |

### 模块开关

通过 `flowengine.*.enabled=true/false` 控制业务模块运行时启用：

```yaml
flowengine:
  workflow:
    enabled: true     # 启用工作流
  im:
    enabled: false    # 禁用 IM
  form:
    enabled: true     # 启用表单设计
```

> **打包策略**：所有 `flowengine-*` 模块在 `flowengine-server` 中标记为 `<optional>true</optional>`，默认打包进应用，可通过 Maven Profile 排除。

### 安全配置（生产前必读）

敏感配置（数据库密码、JWT 密钥等）务必通过环境变量注入，不要硬编码在配置文件中：

```yaml
spring:
  datasource:
    password: ${DB_PASSWORD}
sa-token:
  jwt-secret-key: ${JWT_SECRET}
```

---

## 许可协议（License）

本项目采用 **DDSoft 源码可见许可协议 2.2**（`SPDX-License-Identifier: LicenseRef-DDSoft-2.2`），**并非开源许可证**（Source-Available），由两份文件共同构成：

- [**`LICENSE`**](./LICENSE)（源代码许可 2.2）：约定复制、修改、内部实施、衍生成果归属与授权分级。
- [**`EULA.md`**](./EULA.md)（软件许可及服务协议 3.2）：最终用户**安装、部署、使用即视为同意**（点击/使用即同意 + 按需补签），是约束最终用户的主文件。

简要授权范围：

- **个人用户**：可免费用于个人学习、研究与非营利用途。
- **商业用户（单位内部使用）**：乙方及其**关联主体合并系统用户数少于 1000 人（即不超过 999 人）时，可在本单位内部免费商用**；用户数按"集团合并计"——母公司、子公司、分公司、各部门全部账号（含启用、停用、离职、注销）合并计算，**不得拆分主体、一人多号或拆分部署规避**。
- **达到或超过 1000 人**：须另行取得书面授权，按 `COMMERCIAL.md` 价目执行。
- **禁止分发与对外服务**：不得向任何单位分发、不得向第三方提供访问或账号，不得作为对外服务（SaaS / 云平台 / API / 托管 / OEM / 白标）提供。
- **衍生成果**：二次开发产生的衍生成果，其**著作财产权归广东思软信息科技有限公司**，乙方仅保留内部实施许可，并须在投入使用后 30 日内提交源代码（`LICENSE` 第 5 条）。
- **品牌标识**：登录页与系统首页底部的「技术支持」标识、其弹框与链接、`DDSoft` 商标与标识，不得删除、隐藏、遮挡或改写；移除须取得书面授权（`LICENSE` 第 9.9 条）。
- **第三方组件**：完全按其各自原始许可协议处理，不受本协议关于用户数、内部使用、禁止分发、衍生成果权属与品牌标识的限制（见 `NOTICE`）。

完整条款以 [`LICENSE`](./LICENSE) 与 [`EULA.md`](./EULA.md) 文件为准。商业授权、超额度授权与标识移除授权：`18826425029@qq.com`，备案系统 [http://www.weiteam.cn:8086](http://www.weiteam.cn:8086)。

> 本软件基于 RuoYi-Vue-Plus（MIT, © 2024 xlsea）构建，
> 其上游部分仍遵循上游 MIT 许可证，详见 [`LICENSE`](./LICENSE) 附录 A。

完整条款以 [`LICENSE`](./LICENSE) 与 [`EULA.md`](./EULA.md) 文件为准。

> 本软件基于 RuoYi-Vue-Plus（MIT, © 2024 xlsea）构建，
> 其上游部分仍遵循上游 MIT 许可证，详见 [`LICENSE`](./LICENSE) 附录 A。

---

## 编译注意事项

### 环境要求

- **JDK 25**（必需）：项目硬性要求，`pom.xml` 中 `<java.version>25</java.version>`
- Maven 3.9.x（推荐 3.9.11 或 3.9.14）
- （可选）`dev/` 目录已内置 **Maven Daemon (mvnd)**，无需单独安装

### 快速编译（推荐）

项目根目录自带 `dev/` 开发工具目录，内置 mvnd 和快捷脚本：

```bash
# 增量编译（只编译 flowengine-server 及其依赖闭包，日常开发推荐）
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
mvn -pl flowengine-server -am install -DskipTests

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
    dev\maven-mvnd-1.0.6-windows-amd64\bin\mvnd.cmd -T 4 -pl flowengine-server -am install -DskipTests
   ```
3. **Maven 版本影响默认插件版本**：不同 Maven 小版本的默认 `maven-jar-plugin`
    版本不同（3.9.11 → 3.4.1，3.9.14 → 3.5.0）。若遇到
    `You have to use a classifier to attach supplemental artifacts`，在根 `pom.xml`
    的 `<pluginManagement>` 中显式锁定插件版本。
4. **编译前清理残留进程**：残留的 Maven/Java 进程会锁文件（表现为
    `AccessDeniedException`），编译前建议 `tasklist | findstr java` 检查并清理。

### 常见编译错误速查

| 报错                                    | 原因                           | 解决                                    |
| ------------------------------------- | ---------------------------- | ------------------------------------- |
| `Could not extract version from ""`   | fork 编译找不到 javac（PATH 缺 JDK） | 移除 `<fork>true</fork>`，或把 JDK 加入 PATH |
| `You have to use a classifier...`     | 空 jar 模块 / Maven 默认插件版本漂移    | 移除空模块，或锁定 `maven-jar-plugin` 版本       |
| `Could not acquire lock`              | Windows 并行构建锁冲突              | 重试，或降并行度 `-T 4` / `-T 1`              |
| `Error while storing the mojo status` | 并行写入 target 状态文件冲突           | 清理 `target/maven-status`，降并行度重试       |

### 加速建议

- 日常开发用**增量编译**（不要每次 `clean install`，clean 会全量重编）。
- 加大 Maven JVM 内存：`export MAVEN_OPTS="-Xmx4g -Xms1g -XX:+UseG1GC"`
- 依赖已缓存时加 `-o`（离线）跳过网络检查，进一步提速。

---

## 联系方式

- 💻 GitHub：[https://github.com/llm52283/oa-service](https://github.com/llm52283/oa-service)
- 📧 授权 / 商务：[18826425029@qq.com](mailto:18826425029@qq.com)
- 💬 技术支持：请通过 GitHub Issues 提交问题

所在内容最终解释权归陈伟华所有

### 支持作者

作者：**陈伟华** —— OA 行业 15 年从业者，全职做开源。

如果项目对你有帮助，欢迎添加微信交流，或扫码打赏支持作者持续维护：

<img src="assets/weixin.webp" alt="作者微信二维码 · 陈伟华" width="220" /> &nbsp;&nbsp;&nbsp; <img src="assets/shoukuang.webp" alt="打赏收款码 · 陈伟华" width="220" />

左：作者微信　右：打赏收款码（微信支付）

---

## 当前状态速览（2026-11-09 更新）

> 本节面向**接手开发者**，反映仓库当前的真实状态。
> 上面"开源说明 / 使用须知 / 授权说明"段落是面向最终用户的法规性内容，保持稳定不变。

### 一、技术栈基线

| 维度                | 版本                       |
| ----------------- | ------------------------ |
| JDK               | 25 LTS                   |
| Spring Boot       | 4.1.2                    |
| Flowable          | 8.0.0                    |
| MyBatis-Plus      | 3.5.18.1                 |
| Sa-Token          | 1.46.0                   |
| 架构                | DDD 四层 + Clean/Hexagonal |
| ArchUnit          | 1.5.1（架构门禁）              |
| Spring Boot Admin | 4.1.5                    |
| Redisson          | 4.8.0                    |
| PostgreSQL        | 18（主库，推荐）                |

### 二、模块总览（2026-11-09 实况）

> 项目历经多轮版本迭代，早期"大量占位空壳"的局面已大幅改观：业务模块基本完成 DDD 四件套标准化。
> 以下按形态分类，完整模块树见上方「项目结构与模块架构」。

| 形态                                                 | 数量     | 模块                                                                                                                                                                                                                                                                             |
| -------------------------------------------------- | ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 标准四件套（domain / infrastructure / application / api） | **33** | wiki、form、report、im、community、workflow、formanalysis、questionnaire、ebook、attendance、newscollect、note、filemanager、market、notice、service、tool、formtabledocument、dynamic、configuration、carousel、vote、search、topic、portal、oaproject、avue、crm、okr、reservation、studio、super-form、home |
| 部分层（迭代中补全四件套）                                      | 4      | library（3 层：domain/infrastructure/api）、cms（2 层：domain/infrastructure）、business（聚合 + 3 层）、monitor（3 层：domain/infrastructure/application-monitor）                                                                                                                                |
| 单 jar                                              | 4      | panel、database、bi、app-admin                                                                                                                                                                                                                                                    |
| 核心层 / 聚合                                           | 多      | common、domain、infrastructure、application、application-oa、cqrs、adapter、modules、admin、server、application-business、application-monitor 等                                                                                                                                           |
| 已移除                                                | 1      | topology（后续版本下线）                                                                                                                                                                                                                                                               |

要点：

- 标准四件套模块由 2026-08-25 的 **27 个增至 33 个**：新增 `avue` / `crm` / `okr` / `reservation` / `studio` / `super-form` 六个，`home` 由三层升级为完整四件套，`topology` 已移除。
- 启动入口仍为 `flowengine-server`（端口 8083）；监控独立进程 `flowengine-monitor-admin`（端口 8848）。
- 合同管理（contract）**不是独立模块**，而是 `flowengine-application-oa` 下的业务子域（同时 `flowengine-community-application` 也有引用），Calendar/日历协作属 OA 应用层与预约（reservation）范畴，均无独立模块。

### 三、已下线 / 废弃 / 移除模块（仅供溯源）

| 模块             | 处置  | 说明                                             |
| -------------- | --- | ---------------------------------------------- |
| 代码生成器模块        | 废弃  | RuoYi 6.X 起能力已下线，磁盘无源码，无需重建                    |
| 定时任务调度模块       | 废弃  | 定时任务统一由 SnailJob 接管（见 `flowengine-common-job`） |
| `topology`（拓扑） | 移除  | 曾列入标准四件套清单，后续版本下线，目录已不存在                       |

> 详见 `docs/20260903-被排除模块诊断与处置报告.md` 决策归档。

### 四、快速启动

#### 1. 业务主进程

```bash
cd D:/dev/oa-service
"D:/apache-maven-3.9.14/bin/mvn.cmd" -pl flowengine-server -am clean install -DskipTests
java -jar flowengine-server/target/flowengine-server-6.0.0.jar
# 默认端口 8083，浏览器访问 http://localhost:8083
```

#### 2. Spring Boot Admin Server（独立监控进程）

```bash
cd D:/dev/oa-service
"D:/apache-maven-3.9.14/bin/mvn.cmd" -pl flowengine-monitor-admin -am clean install -DskipTests
java -jar flowengine-monitor-admin/target/flowengine-monitor-admin-6.0.0.jar
# 默认端口 8848，浏览器访问 http://localhost:8848
# 默认账号 admin / flowengine123（生产环境通过环境变量 ADMIN_USER / ADMIN_PASSWORD 覆盖）
```

业务进程启动后会自动向 Admin Server 注册（无需额外配置）；
多实例场景下，所有 `flowengine-server` 都会显示在同一个 Admin UI 列表里。

> 上述 Maven 路径为本机本地配置（`D:/apache-maven-3.9.14`），其他机器请替换为自身 Maven 路径，或直接使用仓库内置的 `dev/` 开发工具（mvnd + 快捷脚本）。

### 五、开发规范要点

1. **DDD 四层结构**：每个已完成标准化的业务模块按 `flowengine-XXX-{domain,infrastructure,application,api}` 四子模块切分，依赖方向 `api → application → domain ← infrastructure`，反向依赖由 ArchUnit 门禁拦截。
2. **没有 AI 痕迹**：注释用中文说明"为什么这么写"，不含 `@author` / `@since` / `Generated by AI` 等开发流水标签。
3. **遇到问题不排除模块**：根 pom 中被注释的 `<module>...</module>` 段不接受"暂不可用"作为长期状态——要么修好要么删除。
4. **Maven 本地仓库约定**：使用 `D:/repositoryRuoYi`（由 `~/.m2/settings.xml` 默认指向，`D:/settings.xml` 为源）。不再使用 `~/.m2/repository`。
5. **架构门禁**：`flowengine-archtest` 模块跑 R1-R5 五规则；新增模块后必须确认对应规则没有破坏，否则不通过编译门禁。
6. **数据库变更走 Flyway**：新增建表 / 改表一律写 `script/ddl/postgresql/migrations` 迁移脚本，**已应用的迁移禁止修改内容**（Flyway 按全文 checksum 校验，改了会启动失败，需用 `repair` 或同步 `flyway_schema_history.checksum`）；新结构用新版本号。

### 六、当前模块标准化进度

| #   | 模块                                                   | 状态        | 备注                                                                     |
| --- | ---------------------------------------------------- | --------- | ---------------------------------------------------------------------- |
| 1   | flowengine-home                                      | ✅ 完成      | 移除 Serializable、改 record 值对象、清 `@author`/`@since`、ArchUnit 门禁 R1-R5 全绿 |
| 2   | flowengine-system                                    | 🟡 已启用未整改 | 当前是传统 RuoYi 单层结构，待 Plan B                                              |
| 3   | flowengine-monitor-admin                             | ✅ 完成      | Spring Boot Admin Server 独立部署                                          |
| 4   | flowengine-archtest                                  | ✅ 完成      | ArchUnit 1.5.0 五规则 5/5 全绿                                              |
| 5   | avue / crm / okr / reservation / studio / super-form | ✅ 新建即四件套  | 2026-09 后新建模块，直接以标准四件套落地，无历史包袱                                         |

> 历史改造详情见 `docs/` 目录下的 `20260903-*` 系列报告；模块架构全景见 `docs/20260825-模块架构说明书.md`。

---

Built with ❤️ by DDSoft · JDK 25 + Spring Boot 4 + Flowable 8.0



---

