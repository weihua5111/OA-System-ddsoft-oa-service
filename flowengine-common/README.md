# flowengine-common

FlowEngine 的**技术横切公共库**。由若依（RuoYi）官方 `ruoyi-common-*` 模块改名合并而来，包名统一为 `org.flowengine.common.*`。

## 构成

23 个子模块，目录与 `pom.xml` 的 `<modules>` 一一对应，共 456 个 Java 源文件：

| 类别 | 子模块 | 源文件数 |
|---|---|---|
| 核心 | `core` / `result` / `exception` / `json` / `web` | 174 / 9 / 0 / 9 / 21 |
| 数据访问 | `mybatis` / `redis` | 41 / 10 |
| 鉴权 | `satoken` / `security` / `tenant` / `sensitive` | 14 / 5 / 12 / 4 |
| 接入能力 | `oss` / `sms` / `mail` / `social` / `sse` / `websocket` / `excel` | 8 / 5 / 4 / 14 / 7 / 18 / 21 |
| 治理 | `ratelimit` / `idempotent` / `log` / `monitor` / `translation` | 5 / 6 / 6 / 48 / 15 |

## 依赖方向：本模块是叶子

23 个子模块**没有任何一个**依赖非 `flowengine-common-*` 的 FlowEngine 模块——只依赖 Spring / MyBatis-Plus / Sa-Token / Lombok 等第三方件。

依赖它的下游（实测自各 `pom.xml`）：

- `flowengine-modules/flowengine-system`（原 ruoyi-system）→ 依赖 19 个 common 子模块
- `flowengine-admin/flowengine-admin-api`（原 ruoyi-admin）→ 依赖 6 个 common 子模块，另加 `flowengine-system` / `flowengine-application` / `flowengine-domain` / `flowengine-cqrs` / `flowengine-infrastructure` / community 与 workflow 的 infrastructure
- 各个 `flowengine-<域>-{api,application,infrastructure}` 业务模块

## 边界：业务模块不要往这里放

这个聚合器**只能装技术横切能力**。把业务模块（如 `flowengine-system`、`flowengine-admin-api`）挪进来会直接造成循环依赖——它们本来就依赖 common。

另外 `flowengine-archtest` 的 M1 / M2 / M3 三套门禁按 `flowengine-<domain>-<layer>` 目录名推导模块归属，把业务模块塞进 `flowengine-common` 会让归属判定失效，等于拆掉一块扫描面。

### 准入判据（三条同时成立）

1. 无业务语义——不含任何业务域的概念、实体、接口
2. 不依赖任何业务模块——只能依赖第三方件和其他 common 子模块
3. 被多个模块共同需要——只有一个调用方的东西应该待在那个模块里

## 已知情况

- **`flowengine-common-exception` 是空壳**：目录下只有 `pom.xml`，零 Java 源文件。它的 `description` 声称提供 `BusinessException`，但该类实际在 `flowengine-common-core`（`org.flowengine.common.core.exception.BusinessException`），全局异常处理在 `flowengine-common-web`（`GlobalExceptionHandler`）。
- **原 `ruoyi-common-bom` 已删除**，其版本管理合并进根 `pom.xml` 的 `dependencyManagement`。
- **代码生成器与定时任务调度模块已下线**：本仓库未保留历史源码，磁盘上无对应目录。SnailJob 客户端模块（原 `flowengine-common-job`）因无任何模块依赖、从未进入 classpath，已一并移除。如后续要接入定时任务，需重新引入 `snail-job-client-starter` 并新增装配模块。

## 来源与版本线索

- 根 `pom.xml` 记录基线为 **RuoYi 6.X**（原文：「原 RuoYi 6.X 的 generator / job 模块已废弃」）。
- 从模块构成看属于**若依 Plus 系**形态——Sa-Token 鉴权 + 多租户 + OSS / 短信 / 社交登录，而非原生 RuoYi-Vue 的 Spring Security + JWT（common 只有七八个子模块）。这一点是从模块清单推断的，仓库内没有直接写明来源发行版。
- 改造痕迹：`common-web` 与 `admin-api` 仍保留 `spring-security` 依赖，属混合状态。
