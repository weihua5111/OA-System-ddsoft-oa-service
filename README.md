# DDSOFT 企业级综合 OA 工作流平台

![JDK](https://img.shields.io/badge/JDK-25%20LTS-blue.svg)![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-green.svg)![Flowable](https://img.shields.io/badge/Flowable-8.0.0-orange.svg)![MyBatis-Plus](https://img.shields.io/badge/MyBatis--Plus-3.5.18.1-blueviolet.svg)![Sa-Token](https://img.shields.io/badge/Sa--Token-1.46.0-yellow.svg)![Architecture](https://img.shields.io/badge/Architecture-DDD%20%2B%20Clean%20%2B%20Hexagonal-red.svg)![Frontend](https://img.shields.io/badge/前端-Vue3%20%2B%20TypeScript%20%2B%20Soybean-brightgreen.svg)![License](https://img.shields.io/badge/License-AGPL--3.0-blue.svg)

面向中大型企业的**综合 OA + 工作流 + 业务中台**一体化平台。基于 RuoYi-Vue-Plus 深度重构并开发增加专业级功能，采用 DDD + Clean Architecture + Hexagonal Architecture 组合架构，集成 Flowable 8.0 流程引擎。

流程审批、考勤、公文、报表与移动办公，即时通讯、流程审批、0代码设计平台、通知公告、信息管理、文件管理、人事管理、文库管理、ERM伙伴关系管理、报表管理、项目管理、任务管理、OKR管理、考试系统、指标系统、CRM客户管理、CRM客户中台、智能办公workAI、办平服务平台、移动办公、桌面客户端等综合OA办公系统专业级功能，由后台服务端、PCweb端、PC桌面端、移动端四端同源组成。

> 系统随时更新中迁移脚本如不全的，请通过QQ群或联系作者获取BD脚本，在群文件中。部分新群没有上传或更新的请联系群主。

---

## 项目导航

DDSOFT 办公是一套企业级「OA + 工作流 + 业务中台」产品族，由下面五个仓库组成，代码在 GitCode、GitHub 两处同步托管，本仓库是其中之一。

| 仓库 | 定位 | 技术栈 | 代码托管 |
| --- | --- | --- | --- |
| **ddsoft-oa-web** | OA 前端管理后台：工作台、日程、即时通讯、流程审批、文件管理、文库、考试等 | Vue 3 + Vite + TypeScript + Naive UI | [GitHub](https://github.com/llm52283/ddsoft-oa-web) · [GitCode](https://gitcode.com/chen-weihua/oa-web) |
| **ddsoft-oa-service**（本仓库） | OA 后端服务：综合 OA + 工作流 + 业务中台，DDD / Clean / Hexagonal 分层 | JDK 25 + Spring Boot 4.1 + Flowable 8 + MyBatis-Plus + Sa-Token | [GitHub](https://github.com/llm52283/ddsoft-oa-service) · [GitCode](https://gitcode.com/chen-weihua/oa-service) |
| **ddsoft-oa-electron** | Electron 桌面客户端：多标签浏览器外壳、免登录内嵌后台、消息中心、系统设置 | Electron 45 + Vue 3 + TypeScript + Vite 8 | [GitHub](https://github.com/llm52283/ddsoft-oa-electron) · [GitCode](https://gitcode.com/chen-weihua/oa-electron) |
| **ddsoft-oa-office** | 同源内嵌 Office 编辑器静态站：Quire 文字 / Ledger 表格 / Lectern 演示，直接读写 `.docx / .xlsx / .pptx` | 纯静态站点 + iframe（源自 VibeOffice，Apache-2.0） | [GitHub](https://github.com/llm52283/ddsoft-oa-office) · [GitCode](https://gitcode.com/chen-weihua/oa-office) |
| **ddsoft-oa-desktop** | Tauri 2 桌面客户端：浏览器式多标签、页签右键菜单、主页下拉、托盘常驻、开机自启 | Tauri 2 + Rust + WebView2 | [GitHub](https://github.com/llm52283/ddsoft-oa-desktop) · [GitCode](https://gitcode.com/chen-weihua/oa-desktop) |

各仓库的调用关系：

```text
ddsoft-oa-web（前端后台）── iframe ──▶ ddsoft-oa-office / mini-office（文档预览与在线编辑）
   │
   └── REST + WebSocket ──▶ ddsoft-oa-service（Spring Boot + Flowable + PostgreSQL）

ddsoft-oa-desktop / ddsoft-oa-electron（桌面外壳）── 加载 ──▶ ddsoft-oa-web 页面
```

> 以上仓库在 GitHub、GitCode 上有对应镜像；

**在线试用**：<http://oa.weiteam.cn:9527/> —— 浏览器直接打开即可体验完整 OA（工作台、日程、即时通讯、流程审批、文件管理、文库、考试等），无需安装。桌面端绿色版可直接下载：`ddsoft-oa-desktop` 仓库的 `dist/DDSOFT办公.exe`。

## 界面截图

截图全部取自在线试用环境 <http://oa.weiteam.cn:9527/>，19 张按模块分五组：前四组是网页端各业务模块（数据、流程、权限都由本仓驱动），最后一组是 `ddsoft-oa-desktop` 客户端外壳里的实际效果。

### 工作台与入口

**企业工作台**：待办 12 / 已办 86 / 抄送 24 / 消息 5 四项统计由本仓待办与流程接口汇总，右侧是日程、待办页签与通知公告。

![企业工作台](public/demo/1.png)

**业务流程（在线办事）**：流程定义、流程分类、表单设计、业务报表入口，背后是 Flowable 引擎与流程定义管理。

![业务流程](public/demo/2.png)

**应用市场**：24 个应用按行政 / 业务 / 人事 / 财务分组，开通与授权记录落本仓的应用授权表。

![应用市场](public/demo/4.png)

**信息平台**：通知公告 / 内部新闻 / 公司新闻 / 人事信息四栏并列，发布与阅读走本仓内容接口。

![信息平台](public/demo/17.png)

### 流程与审批

**流程审批**：待我办理 / 我已办理 / 我的申请 / 抄送，加签、委托、收回、催办都落本仓的审批任务表。

![流程审批](public/demo/9.png)

**审批业务报表**：发起量、办结率、超时率、当前积压，按流程与部门维度聚合。

![审批业务报表](public/demo/10.png)

**流程节点配置**：意见框、样式、可见性、限时与超时提醒，逐节点配置后写入流程模型。

![流程节点配置](public/demo/11.png)

**流程图编辑器**：开始事件 → 申请 → 部门审核 → 分管领导 → 总经理 → 人事归档 → 结束，保存为 Flowable 流程模型。

![流程图编辑器](public/demo/12.png)

**政务办事大厅模板**：一网通办门户与高频事项宫格，卡片直接复用同一套流程定义。

![政务办事大厅模板](public/demo/14.png)

### 协同与文档

**文件管理**：左侧文件夹树、右侧文件列表，下载 / 分享 / 回收站齐备，文件权限由本仓判定。

![文件管理](public/demo/5.png)

**文库系统**：业务资料 / 规章制度 / 合同模板分类归档，全文检索与在线预览。

![文库系统](public/demo/7.png)

**ERM 伙伴管理**：伙伴台账、准入审核、资质临期提醒，供应商与经销商关系统一在一处。

![ERM 伙伴管理](public/demo/6.png)

### 专业应用

**OKR 目标管理**：五维健康雷达配跨周期趋势，目标、关键结果与复盘串成一条链。

![OKR 目标管理](public/demo/15.png)

**指标监测**：指标总量、接入率与关键指标趋势，异常指标带标记。

![指标监测](public/demo/16.png)

**考试管理**：题库 → 组卷 → 考试 → 阅卷 → 成绩 → 证书，六步走完一场内部考试。

![考试管理](public/demo/18.png)

**WorkAi 智能体**：对话式入口，问数据、查流程、办事都在一个对话框里完成，问答背后是本仓的检索与业务接口。

![WorkAi 智能体](public/demo/3.png)

### 桌面客户端内效果

**客户端工作台**：`ddsoft-oa-desktop` 的 Tauri 外壳，顶部 40px 工具栏与标签条由客户端自绘，图中展开的是页签右键菜单。

![客户端工作台](public/demo/workbench.png)

**客户端日程**：月视图日程，图中展开的是主页 `⌂` 右侧下拉（后退 / 前进 / 刷新 / 清理全部缓存）。

![客户端日程](public/demo/calendar.png)

**客户端即时通讯**：消息 / 通讯录 / 待办 / 工作台四个分区，右侧是成员资料卡与本月任务类别占比。

![客户端即时通讯](public/demo/im.png)

---

## 目录

- [项目定位](#项目定位)
- [许可与使用规范](#许可与使用规范)
- [快速开始](#快速开始)
- [架构与模块](#架构与模块)
- [配置说明](#配置说明)
- [构建与部署](#构建与部署)
- [新模块准入检查清单](#新模块准入检查清单)
- [贡献](#贡献)
- [安全披露](#安全披露)
- [相关文档](#相关文档)

---

## 项目定位

| 维度   | 说明                                                    |
| ---- | ----------------------------------------------------- |
| 架构形态 | **单体模块化（Modulith）**：一次部署，Maven 模块按需启用/禁用              |
| 架构理论 | DDD + Clean Architecture + Hexagonal 组合落地             |
| 流程引擎 | **Flowable 8.0.0**（核心工作流引擎）以后可能面向全自研，符合国产化全自主需求       |
| 运行环境 | JDK 25 LTS + Spring Boot 4.1.2                        |
| 权限模型 | Sa-Token + RBAC + 数据权限 + 多租户隔离                        |
| 前端   | Vue 3 + TypeScript + Soybean Admin（独立仓库 `ddsoft-web`） |

**核心特性**

- **模块化 DDD**：业务模块统一为「聚合 POM + `*-domain / *-infrastructure / *-application / *-api` 四件套平铺」布局，包名遵循 `org.flowengine.{module}.{layer}` 规范。
- **CQRS 调度框架**：`flowengine-cqrs` 提供 Dispatcher、拦截器链、异步/批量/调度执行器与 Actuator 监控端点。
- **可插拔 AutoConfiguration**：业务模块通过 `@ConditionalOnProperty` + `AutoConfiguration.imports` 实现可选装配。
- **架构守护**：ArchUnit 架构测试强制依赖规则，防止分层腐化。
- **多租户**：租户隔离、租户套餐、按租户初始化系统数据（本系统主动弱化多租户功能）。

---

## 许可与使用规范

本项目采用 **GNU AGPL-3.0**（`SPDX-License-Identifier: AGPL-3.0-only`），全文见根目录 [`LICENSE`](./LICENSE)（GNU 官方文本，未做任何修改）。

**用可以随便用，改可以随便改；但分发出去或对外提供服务时，源码要跟着开源。** 除此之外没有任何附加条件——不要求保留任何界面标识、不限制商用、不限制对外服务、不做人数或规模限制。

### 一、可以自由做的事（无需付费、无需登记、无需申请）

- 使用、复制、修改、合并本软件，用于任何目的，包括商业使用、内部运营、交付第三方；
- 以源码或二进制分发，前提是随附完整对应源码并同样以 AGPL-3.0 授权；
- 以网络服务形式对外提供（SaaS / 托管），**未修改**时无需额外义务；
- 自行定制、二次开发，无需报备。

### 二、必须履行的两条义务

1. **分发即开源**（第 5、6 条）：分发修改后的版本时，必须把整个作品按 AGPL-3.0 授权，
   随附完整"对应源码"，并显著说明你修改过及修改日期。
2. **网络服务也开源**（第 13 条）：修改后以网络服务形式对外提供时，必须向所有通过该服务
   与之交互的用户提供获取修改版对应源码的途径，且不额外收费。

这两条是 AGPL 与 GPL 的唯一实质差别——GPL 只管"分发"，AGPL 把"跑在服务器上给别人用"也算进来。OA 这类系统最常见的白嫖方式就是拿去部署成 SaaS，第 13 条正是针对它。

### 三、需要闭源时：商业许可

闭源分发、嵌入自有产品、白标 / OEM、SaaS 但不愿公开修改版源码的，可另行取得商业许可，
条件见 [`COMMERCIAL.md`](./COMMERCIAL.md)。商业许可与 AGPL 是两条并行轨道：社区版永远是
AGPL，商业客户按授权书闭源使用。

### 四、关于启动横幅与「技术支持」

本软件启动成功时会向标准输出打印一段信息块，包含著作权人、许可协议、源码仓库与联系方式。
它的作用是履行 AGPL 的版权声明与源码告知义务，**不是**许可条件：修改版可以调整它，但必须
遵守第 5 条（声明修改、保留许可声明、继续提供源码）。

「技术支持」「DDSOFT」「思软」等名称与标识的使用规则见 [`TRADEMARK.md`](./TRADEMARK.md)，
那是名称使用说明，不构成许可附加条件——AGPL-3.0 第 7 条也不允许附加此类限制。

### 五、许可相关文件

| 文件 | 内容 |
| --- | --- |
| [`LICENSE`](./LICENSE) | GNU AGPL-3.0 官方全文（唯一作准的许可文本） |
| [`NOTICE`](./NOTICE) | 版权声明、AGPL 义务提示、第三方组件概览 |
| [`COMMERCIAL.md`](./COMMERCIAL.md) | 商业许可：何时需要、覆盖范围、申请流程 |
| [`TRADEMARK.md`](./TRADEMARK.md) | 名称与标识使用说明 3.0（非许可条件） |
| [`CLA.md`](./CLA.md) | 贡献者许可协议 3.0（双轨授权所需） |
| [`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md) | 第三方组件许可清单 |
| [`SECURITY.md`](./SECURITY.md) | 安全政策与漏洞报告 |
| [`LICENSE.en.md`](./LICENSE.en.md) | 历史文件：旧英文译本，已失效，仅兼容旧链接 |
| [`EULA.md`](./EULA.md) | 历史文件：旧用户协议，已废止 |

> 本软件基于 RuoYi-Vue-Plus（MIT, © 2024 xlsea）和其他第三方开源项目构建并自主研发而成。上游部分仍遵循其原始 MIT 许可；第三方组件按其各自许可处理，不受本项目 AGPL 许可约束（见 [`NOTICE`](./NOTICE)）。注意：把本项目代码并入更宽松许可的项目，会使该项目整体受 AGPL 约束。

---

## 快速开始

### 环境要求

| 软件         | 版本     | 说明                                               |
| ---------- | ------ | ------------------------------------------------ |
| JDK        | 25 LTS | 必需，`pom.xml` 中 `<java.version>25</java.version>` |
| Maven      | 3.9.x  | 推荐 3.9.11 或 3.9.14；也可用 `dev/` 内置 mvnd            |
| PostgreSQL | 18     | 主数据库（推荐）                                         |
| MySQL      | 8.0+   | 备选                                               |
| Redis      | 6.0+   | 缓存                                               |
| Node.js    | 22 LTS | 仅前端需要                                            |
| Git        | 2.40+  | 版本控制                                             |

### 5 分钟上手

> ⚠️ **本步骤仅用于本地开发验证，禁止照此直接上生产。** 生产部署须使用 `prod` profile、
> 注入全部密钥类环境变量（默认 fail-fast，缺配置会拒绝启动），见
> [`PRODUCTION-SECURITY.md`](./PRODUCTION-SECURITY.md)。

```bash
# 1. 克隆仓库（克隆目录名与仓库名一致）
git clone https://github.com/llm52283/ddsoft-oa-service.git
cd ddsoft-oa-service

# 2. 取基线 dump 并初始化数据库
#    基线不在仓库内（10MB 二进制 + 演示数据），用脚本从 Release 下载，自带 SHA256 校验
./script/ddl/postgresql/baseline/fetch-baseline.sh          # Windows: .\fetch-baseline.ps1
#    migrations 里只有增量迁移，空库直接跑 Flyway 只能建出约 640/1236 张表，必须先还原基线
pg_restore -h 127.0.0.1 -U postgres -d postgres --no-owner --no-acl -j 4 \
  script/ddl/postgresql/baseline/flowengine_baseline_20261201.dump
#    细节与校验口径见 script/ddl/postgresql/baseline/README.md

# 3. 修改数据库连接
# 编辑 flowengine-server/src/main/resources/application-dev.yml
#   数据源 / Redis 密码按本机环境调整

# 4. 编译安装（用仓库自带 wrapper，锁定 Maven 3.9.x，本机不必装 Maven）
#    -am 会一并构建上游模块，这一步必须 install，否则第 5 步取不到依赖
./mvnw -pl flowengine-server -am -DskipTests install          # Windows: .\mvnw.cmd ...

# 5. 启动应用（端口 8083）
# dev profile 默认放行弱密钥自检，无需额外设置环境变量
java -jar flowengine-server/target/flowengine-server.jar
```

> 需要热重载调试时也可用 `./mvnw -pl flowengine-server spring-boot:run`，前提是第 4 步已经
> `install` 过（否则单模块解析不到上游依赖）。更多构建/部署细节见[构建与部署](#构建与部署)。

### 验证安装

| 地址                               | 说明                           |
| -------------------------------- | ---------------------------- |
| <http://localhost:8083>          | 主应用（开发默认账号 admin / admin123） |
| <http://localhost:8083/doc.html> | Knife4j API 文档               |

---

## 架构与模块

### 架构分层

```
┌──────────────────────────────────────────────────────────────┐
│ 启动入口   flowengine-server（唯一可运行主应用，端口 8083）      │
├──────────────────────────────────────────────────────────────┤
│ 管理端     flowengine-admin（聚合）· flowengine-app-admin       │
├──────────────────────────────────────────────────────────────┤
│ 业务模块   标准四件套（33）/ 部分层（4）/ 单 jar（4）             │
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

项目基线要求业务模块统一为**标准 DDD 四件套**（以 `flowengine-wiki` 为模板）：

```
flowengine-wiki/                      # 聚合 POM（packaging=pom，无 src）
├── pom.xml                           # <modules> 平铺引用四件套
flowengine-wiki-domain/               # 领域层：实体 / 聚合根 / 值对象 / 仓储接口 / 领域服务
flowengine-wiki-infrastructure/       # 基础设施层：PO / Mapper / 仓储实现 / 缓存
flowengine-wiki-application/          # 应用层：应用服务 / DTO / 用例编排
flowengine-wiki-api/                  # Web/接口层：Controller + 对外 DTO
```

包名 `org.flowengine.{name}.{layer}`，子模块 parent 直挂根 pom（`relativePath ../pom.xml`）。

### 项目结构

```
oa-service/                             # 后端主仓库
├── pom.xml                             # 根 POM（revision=6.0.0，聚合顶层模块）
├── LICENSE                             # GNU AGPL-3.0 官方全文（唯一作准的许可文本）
├── LICENSE.en.md                       # 历史文件：旧英文译本，已失效
├── COMMERCIAL.md                       # 商业许可说明（AGPL 之外的闭源/白标授权）
├── EULA.md                             # 已废止的旧版用户协议（兼容旧链接）
│
├── flowengine-server/                   # 【Web 入口】唯一可运行应用（DromaraApplication，端口 8083）
├── flowengine-admin/                    # 【管理端】管理后台聚合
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
│   # —— 业务模块：标准 DDD 四件套（聚合 pom + 四件套子模块平铺于根目录）——
│
├── flowengine-wiki/  +  -domain/-infrastructure/-application/-api    # Wiki 知识库（标准模板）
├── flowengine-form/  +  -domain/-infrastructure/-application/-api    # 表单设计
├── flowengine-im/    +  -domain/-infrastructure/-application/-api    # 即时通讯
├── flowengine-workflow/ + -domain/-infrastructure/-application/-api  # 工作流（Flowable）
├── flowengine-community/ + -domain/-infrastructure/-application/-api # 社区论坛
├── flowengine-report/ + -domain/-infrastructure/-application/-api    # 报表
├── flowengine-filemanager/ + ...                                      # 文件管理
├── flowengine-market/ + ...                                           # 应用市场
├── flowengine-notice/ + ...                                           # 通知公告
├── flowengine-service/ + ...                                          # 服务管理（工单/主题/套餐）
├── flowengine-oaproject/ + ...                                        # OA 项目/任务/会议管理
├── flowengine-crm/ + ...                                              # CRM 客户/商机/合同子域
├── flowengine-okr/ + ...                                              # OKR 目标管理
├── flowengine-studio/ + ...                                           # 低代码设计器
│   # （其余标准四件套模块见下方模块现状）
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
│
├── dev/                                # 开发工具（mvnd + 快捷构建脚本）
├── docs/ doc/                          # 维护者内部文档（不入库，见 .gitignore）
└── script/                             # 运维脚本（Docker 等）
```

前端为独立仓库 **`ddsoft-web`**（Vue 3 + TypeScript + Soybean Admin），与本仓库分开管理。

### 模块现状

| 形态                                                 | 数量     | 模块                                                                                                                                                                                                                                                                             |
| -------------------------------------------------- | ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 标准四件套（domain / infrastructure / application / api） | **33** | wiki、form、report、im、community、workflow、formanalysis、questionnaire、ebook、attendance、newscollect、note、filemanager、market、notice、service、tool、formtabledocument、dynamic、configuration、carousel、vote、search、topic、portal、oaproject、avue、crm、okr、reservation、studio、super-form、home |
| 部分层（迭代中补全四件套）                                      | 4      | library（3 层）、cms（2 层）、business（聚合 + 3 层）、monitor（3 层）                                                                                                                                                                                                                          |
| 单 jar                                              | 4      | panel、database、bi、app-admin                                                                                                                                                                                                                                                    |
| 核心层 / 聚合                                           | 多      | common、domain、infrastructure、application、application-oa、cqrs、adapter、modules、admin、server、application-business、application-monitor 等                                                                                                                                           |


要点：

- 启动入口为 `flowengine-server`（端口 8083），唯一可运行进程；监控用主进程的 Actuator 端点（见[构建与部署](#构建与部署)），独立 SBA 服务端已下线。
- 合同管理（contract）不是独立模块，而是 `flowengine-application-oa` 下的业务子域；日历协作属 OA 应用层与预约（reservation）范畴，均无独立模块。
- 已下线模块：代码生成器（RuoYi 6.X 起能力下线）、定时任务调度（由 SnailJob 接管）、独立监控进程 `flowengine-monitor-admin`（改由主进程 Actuator 承担）。
- 各模块代码量、Controller 数与标准化状态的完整清单属维护者内部文档（`docs/` 不随仓库分发），模块清单以上表为准。

### 技术栈

| 组件           | 版本         | 说明                                         |
| ------------ | ---------- | ------------------------------------------ |
| Java / JDK   | 25 LTS     | Virtual Threads、ZGC                        |
| Spring Boot  | 4.1.2      | 基础框架                                       |
| Flowable     | 8.0.0      | 工作流引擎（引擎 + Starter + DMN + Event Registry） |
| MyBatis-Plus | 3.5.18.1   | 增强 ORM                                     |
| Sa-Token     | 1.46.0     | 身份认证与授权                                    |
| GraalJS      | 25.4.4.1.1 | 报表公式求值（JSR-223 脚本引擎）                       |

数据与存储：

| 组件                         | 版本     | 说明                  |
| -------------------------- | ------ | ------------------- |
| PostgreSQL                 | 18     | 主数据库（推荐）            |
| MySQL / Oracle / SQLServer | -      | 兼容多数据库              |
| Redis                      | 7.x    | 缓存 / 分布式锁（Redisson） |
| Redisson                   | 4.8.0  | Redis 客户端 / 分布式锁    |
| Caffeine                   | 3.3.1  | 本地缓存（L1）            |
| AWS SDK v2                 | 2.58.0 | S3 / MinIO 对象存储     |

工具与中间件：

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

安全与质量：

| 组件                               | 版本         | 用途      |
| -------------------------------- | ---------- | ------- |
| OWASP Java HTML Sanitizer        | 20261110.1 | XSS 防护  |
| BouncyCastle                     | 1.87       | 加密算法    |
| Testcontainers                   | 1.20.6     | 集成测试容器化 |
| ArchUnit                         | 1.5.1      | 架构测试    |
| JUnit 5 / Mockito / Rest Assured | -          | 测试框架    |

### 开发规范要点

1. **DDD 四层结构**：已完成标准化的业务模块按 `flowengine-XXX-{domain,infrastructure,application,api}` 四子模块切分，依赖方向 `api → application → domain ← infrastructure`，反向依赖由 ArchUnit 门禁拦截。
2. **注释只写原因**：中文注释说明「为什么这么写」，不留作者、日期等流水标签。
3. **不排除模块**：根 pom 中被注释的 `<module>` 段不接受「暂不可用」作为长期状态——要么修好，要么删除。
4. **架构门禁**：`flowengine-archtest` 模块执行 R1–R5 五条规则；新增模块后须确认规则未被破坏。
5. **数据库变更走 Flyway**：新增建表 / 改表一律写 `script/ddl/postgresql/migrations` 迁移脚本；已应用的迁移禁止修改内容（Flyway 按全文 checksum 校验），新结构用新版本号。
6. **手工执行的 SQL 必须回收**：在开发库直接跑过的 DDL/DML（`sql/` 下的临时脚本、psql 手敲、`docker exec` 执行）一律要补一份幂等迁移进 Flyway 目录。否则升级路径有、新环境没有——表现为「本机好、新部署 500」。
7. **改过已应用的迁移要 repair**：dev 的 `validate-on-migrate=false` 会掩盖 checksum 漂移，生产（`true`）会直接启动失败。动过历史迁移后跑 `node script/tools/flyway-checksum-audit.mjs`，不一致就用 `script/tools/FlywayRepair.java` 刷 checksum、再用 `script/tools/FlywayValidate.java` 确认 `Successfully validated`。每换一个目标库（生产、新环境）都要单独做一遍。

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

> 打包策略：`flowengine-*` 模块在 `flowengine-server` 中默认打包进应用，可通过 Maven Profile 排除。

### 安全配置（生产前必读）

敏感配置（数据库口令、JWT 密钥等）务必通过环境变量注入，不要硬编码在配置文件中；随源码分发的默认值一律视为已公开，不得用于生产。密钥自检默认 fail-fast（prod 等 profile），dev profile 为本地开箱用默认放行；要在 dev 验证严格模式设 `FLOWENGINE_ENFORCE_SECRETS=true`。完整环境变量清单、密钥生成方式与加固开关见 [`PRODUCTION-SECURITY.md`](./PRODUCTION-SECURITY.md)，漏洞披露渠道见 [`SECURITY.md`](./SECURITY.md)。

```yaml
spring:
  datasource:
    password: ${DB_PASSWORD}
sa-token:
  jwt-secret-key: ${JWT_SECRET}
```

---

## 构建与部署

### Maven 构建

```bash
# 全量构建（跳过测试）
./mvnw clean install -DskipTests

# 增量编译（日常开发，避免每次 clean）
./mvnw -pl flowengine-server -am install -DskipTests

# 构建指定模块及其依赖闭包
./mvnw -pl <module> -am install -DskipTests
```

> Windows 用 `mvnw.cmd`（PowerShell 里写成 `.\mvnw.cmd`）。已装 Maven 3.9.x 的机器也可以把 `./mvnw` 换成 `mvn`，两者等价。

`dev/` 目录提供 `build-fast.sh` / `build-all.bat` 等快捷脚本，使用相对路径，需本机 `JAVA_HOME` 指向 JDK 25。

### 打包启动

```bash
# 业务主进程（默认端口 8083），产物名由 <finalName> 固定，不带版本号
./mvnw -pl flowengine-server -am -DskipTests install
java -jar flowengine-server/target/flowengine-server.jar
```

监控走主进程自带的 Actuator 端点（默认只暴露 `health`，用 `ACTUATOR_ENDPOINTS` 放开，
并用 `ACTUATOR_BASIC_USERNAME` / `ACTUATOR_BASIC_PASSWORD` 做 Basic 鉴权）：

```bash
ACTUATOR_ENDPOINTS=health,info,metrics,prometheus ACTUATOR_BASIC_PASSWORD=改成强口令 \
  java -jar flowengine-server/target/flowengine-server.jar
# 验证：curl -u actuator:改成强口令 http://localhost:8083/actuator/health
```

> 仓库内**没有**独立的 Spring Boot Admin 服务端进程（历史上的 `flowengine-monitor-admin` 已下线）。
> `flowengine-server` 只保留 `spring-boot-admin-starter-client`，需要 SBA 面板时自行部署服务端，
> 并用 `spring.boot.admin.client.url` 指向它。

业务进程启动后会自动向 Admin Server 注册；多实例场景下所有 `flowengine-server` 会显示在同一个 Admin UI 列表里。

### 编译注意事项

- **增量优先**：日常开发用 `./mvnw -pl flowengine-server -am install -DskipTests`，不要每次 `clean install`（会全量重编）。
- **Windows 并行构建**：使用 `-T 1C` 时可能随机遇到 `Could not acquire lock` / `Error while storing the mojo status` / `AccessDeniedException`（多模块文件竞态）。重试一次通常可通过；频繁失败时改用 `-T 4` 或串行 `-T 1`。编译前可用 `tasklist | findstr java` 检查并清理残留 Java 进程。
- **Maven 版本影响默认插件版本**：不同小版本默认 `maven-jar-plugin` 版本不同（3.9.11 → 3.4.1，3.9.14 → 3.5.0）。若遇到 `You have to use a classifier to attach supplemental artifacts`，在根 pom 的 `<pluginManagement>` 中显式锁定插件版本。
- **加大 JVM 内存**：`export MAVEN_OPTS="-Xmx4g -Xms1g -XX:+UseG1GC"`；依赖已缓存时加 `-o` 离线跳过网络检查。

| 常见报错                                  | 原因                           | 解决                                    |
| ------------------------------------- | ---------------------------- | ------------------------------------- |
| `Could not extract version from ""`   | fork 编译找不到 javac（PATH 缺 JDK） | 移除 `<fork>true</fork>`，或把 JDK 加入 PATH |
| `You have to use a classifier...`     | 空 jar 模块 / Maven 默认插件版本漂移    | 移除空模块，或锁定 `maven-jar-plugin` 版本       |
| `Could not acquire lock`              | Windows 并行构建锁冲突              | 重试，或降并行度 `-T 4` / `-T 1`              |
| `Error while storing the mojo status` | 并行写入 target 状态文件冲突           | 清理 `target/maven-status`，降并行度重试       |

### Docker 部署

仓库根目录的 `Dockerfile` 是自包含的多阶段构建（构建阶段自带 Maven 与 JDK 25，运行阶段只有 JRE 25），
镜像内已装 `fontconfig` + `fonts-noto-cjk`，流程图中文开箱可用。

```bash
# 1. 构建镜像（在仓库根目录执行）
docker build -t ddsoft-oa-service:6.0.0 .

# 2. 准备环境变量文件：prod profile 缺任何密钥都会 fail-fast 拒绝启动
#    必需项（数据源、Redis、JWT、OnlyOffice、Actuator 等）见 PRODUCTION-SECURITY.md，
#    写成 KEY=VALUE 一行一项（UTF-8、LF），切勿提交到仓库

# 3. 运行（PostgreSQL / Redis 需另行准备，连接串在 env 文件里指定）
docker run -d --name oa-service \
  -p 8083:8083 -p 28083:28083 \
  -v oa-uploads:/opt/flowengine/uploads \
  --env-file my-prod.env \
  ddsoft-oa-service:6.0.0

# 4. 验证
curl -fsS http://127.0.0.1:8083/actuator/health
```

> 仓库不再内置 `script/docker/docker-compose.yml`：依赖中间件（PostgreSQL 18 / Redis / OnlyOffice /
> kkFileView）的编排属于部署环境资产，各环境差异大（宿主机路径、证书、内网地址），请按
> [`PRODUCTION-SECURITY.md`](./PRODUCTION-SECURITY.md) 自行维护 compose 或 K8s 清单。

### 生产环境建议

1. 反向代理：Nginx 统一入口。
2. 集群部署：单实例即可起步；并发压力较大时至少 2 个应用实例 + 负载均衡。
3. 数据库主从、Redis Sentinel / Cluster。
4. 配置中心：敏感配置通过环境变量注入。
5. 监控告警：主进程 Actuator（`health`/`metrics`/`prometheus`）+ Prometheus + Grafana；需要统一面板时再自建 Spring Boot Admin 服务端。

---

## 新模块准入检查清单

> 新增业务模块 `flowengine-{name}` 在合并至 `main` / 发布前，须逐条自检并通过架构评审。本清单以标准模块模板（基线 `flowengine-wiki`）为依据，由 ArchUnit 架构测试兜底。新模块一律从零达标，不允许历史例外。

### A. 命名与结构（强制）

- [ ] 模块名 `flowengine-{name}`；聚合 POM `packaging=pom` 且**无 `src/`**；四件套子模块 `-domain / -infrastructure / -application / -api` **平铺于仓库根目录**（非嵌套在聚合目录内）
- [ ] 子模块 parent 直挂根 POM：`relativePath ../pom.xml`；版本统一由根 POM `<dependencyManagement>` 管理，**子模块 pom 不写死版本号**
- [ ] 包名 `org.flowengine.{name}.{layer}`，与模块名、目录一一对应，无拼写漂移
- [ ] 确属纯接口型、无需四层的轻量模块，须注明理由并经架构负责人批准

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

- [ ] 不与现有模块功能重叠（先查上文[模块现状](#模块现状)清单）；确有交集须**复用而非新建**
- [ ] 不属于「应在 `flowengine-admin` 管理端实现」的既有管理功能，避免与 `community-api` / `market-api` / `oaproject-api` 等已存在的管理接口重复

### E. 质量与文档（准入门槛）

- [ ] 模块根目录有 `README.md`（定位、功能、关键表、接口范围），或在仓库模块清单中登记
- [ ] 编译通过（`mvn -pl flowengine-{name}-api -am compile` 或全量），不引入新的编译告警
- [ ] 若涉及架构规则，补充 / 更新 ArchUnit 测试，CI 通过
- [ ] 在根 `pom.xml` `<modules>` 登记，并在本 README「项目结构」章节补充条目

---

## 贡献

贡献流程、开发环境约定与代码规范见 [`CONTRIBUTING.md`](./CONTRIBUTING.md)；贡献者协议见 [`CLA.md`](./CLA.md)。

问题与功能建议请通过 GitHub Issues 提交：<https://github.com/llm52283/ddsoft-oa-service/issues>

---

## 安全披露

请勿通过公开 Issue 报告安全漏洞。私有披露渠道与响应承诺见 [`SECURITY.md`](./SECURITY.md)。

---


## 相关文档

仓库内可直接阅读：

- 生产部署安全指南：[`PRODUCTION-SECURITY.md`](./PRODUCTION-SECURITY.md)
- 贡献流程与规范：[`CONTRIBUTING.md`](./CONTRIBUTING.md)
- 安全政策与漏洞披露：[`SECURITY.md`](./SECURITY.md)
- 第三方组件许可：[`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md)
- 许可与授权：[`LICENSE`](./LICENSE)（AGPL-3.0 全文）、[`NOTICE`](./NOTICE)、[`COMMERCIAL.md`](./COMMERCIAL.md)（商业许可）、[`TRADEMARK.md`](./TRADEMARK.md)、[`CLA.md`](./CLA.md)
- 数据库基线与初始化：[`script/ddl/postgresql/baseline/README.md`](./script/ddl/postgresql/baseline/README.md)
- 项目编码规范：[`20261006-项目编码规范-定制版.md`](./20261006-项目编码规范-定制版.md)、[`20261107-开发执行规范-问题报告与实现取舍.md`](./20261107-开发执行规范-问题报告与实现取舍.md)
- 架构债务台账：[`arch-debt.md`](./arch-debt.md)（由 `scripts/arch/check_arch_debt.py --report` 生成，勿手工编辑表格）
- 许可切换说明：[`20261201-许可切换为AGPL-3.0.md`](./20261201-许可切换为AGPL-3.0.md)

架构决策记录（ADR）、模块架构说明书、历史质量评估报告等属于维护者内部文档，
**不随仓库分发**（`.gitignore` 已整体排除 `doc/`、`docs/`）。需要其中某一篇的对外版本，
请在本仓库提 Issue 说明用途。

---

## 交流群

QQ 群扫码加入。**每人最多加 2 个群，多加会被移出**，请按需选择；二维码如遇过期，在 Issue 里提醒一声即可更新。

| 群 | 加入 | 群 | 加入 |
| --- | --- | --- | --- |
| **用户交流群**<br>使用答疑、需求建议、经验分享 | <img src="public/qr/group-user.jpg" width="200" alt="用户交流群"> | **产品功能发布群**<br>新版本与功能上线通知 | <img src="public/qr/group-release.jpg" width="200" alt="产品功能发布群"> |
| **体验频道功能预览群**<br>抢先体验未发布功能 | <img src="public/qr/group-preview.jpg" width="200" alt="体验频道功能预览群"> | **前端开发群**<br>Vue / 前端实现交流 | <img src="public/qr/group-frontend.jpg" width="200" alt="前端开发群"> |
| **后端开发群**<br>Spring Boot / Flowable / 部署交流 | <img src="public/qr/group-backend.jpg" width="200" alt="后端开发群"> | **桌面客户端开发群**<br>Tauri / Electron 客户端 | <img src="public/qr/group-desktop.jpg" width="200" alt="桌面客户端开发群"> |
| **测试频道交流群**<br>缺陷反馈、测试版本 | <img src="public/qr/group-testing.jpg" width="200" alt="测试频道交流群"> | | |

## 请作者喝茶

如果这套系统帮你省了时间，可以扫码请作者喝杯茶，金额随意，纯属心意。赞助是鼓励不是购买：需要闭源使用、白标交付的，仍按 `COMMERCIAL.md` 取得商业许可，赞助不改变任何许可条款。

| 微信支付 | 支付宝 |
| --- | --- |
| <img src="public/qr/tip-wechat.png" width="240" alt="微信支付赞赏码"> | <img src="public/qr/tip-alipay.png" width="240" alt="支付宝赞赏码"> |



&nbsp;

&nbsp;

本页面所有解释权归作者所有
