# ADR-0013: DDL 迁移流程化与 Flyway 接入

## Status
Proposed → **Accepted + 已落地**（2026-07-28，因 form_design 缺列事故立项，立即执行短期 SOP；Flyway 当日完成接入与 live 验证）

> ⚠️ **2026-10-25 补充**：本 ADR 的「阶段 2：pom 引入 Flyway」**只做了不完整的一半** ——
> 漏了 Spring Boot 4 拆出来的自动配置件 `spring-boot-flyway`，
> 导致 Flyway 一次都没自动跑过（`migrations/` 的 93 个脚本只执行过 5 个）。
> 修复与 91 个历史脚本重放见 [`0014-Flyway自动迁移启用与历史脚本重放.md`](./0014-Flyway自动迁移启用与历史脚本重放.md)。
> 另：本文写的 `ruoyi-admin/pom.xml` 在本仓库的实际位置是 **`flowengine-server/pom.xml`**。

落地报告：[`docs/20260728-Flyway接入报告.md`](../04-审计与分析/20260728-Flyway接入报告.md)
操作 SOP：[`docs/20260728-PO字段变更与DDL落地规范.md`](../02-规范/20260728-PO字段变更与DDL落地规范.md)

## Context

2026-07-28 出现一起运行时事故：

- 工程在 2026-04 给 `FormDesignPO` 加了 4 个字段（`status` / `publish_time` / `publish_by` / `publish_by_name`）。
- 配套 DDL `script/ddl/postgresql/V20260405_001_fe_form_design_lifecycle.sql` 在工程目录里存在，但**从未在 live PG 上执行过**。
- `FormDesignMapper` 走 `BaseMapper.selectList(...)`，MyBatis-Plus 自动用 PO 的非 `@TableField(exist=false)` 字段生成 SELECT 列表，生成的 SQL 末尾出现 `... del_flag, status, publish_time, publish_by, publish_by_name, remark FROM form_design ...`。
- live PG 报 `column "status" does not exist`，阻断 `/admin/formDesign/findFormList` 和"步骤设置"页加载。

根因复盘：

1. **PO 与 DDL 是隐性耦合**：PO 加字段但 DDL 没跟上，运行时立刻爆。
2. **没有自动迁移机制**：项目当前完全靠人手工跑 SQL，靠 PR review 提醒。
3. **没有静态检查**：CI 不会扫"PO 字段 vs DDL"是否一致。
4. **基础 DDL 与增量 DDL 混在同一个目录**：`script/ddl/postgresql/` 里有 `DROP TABLE IF EXISTS / CREATE TABLE` 风格的全量脚本（不能被 Flyway 重跑，会清空数据），也有 `ALTER TABLE ADD COLUMN IF NOT EXISTS` 风格的增量脚本。两类文件的"能不能被自动迁移"语义完全不同，必须分开。

事故已经通过补一个幂等迁移 `V20260728__form_design_lifecycle_columns.sql` 在 live 上手工跑过解决。本 ADR 要回答：

1. 短期靠什么机制防止类似事故再次发生？
2. 中长期要不要接入 Flyway？如果接入，分哪些阶段、有什么坑？

## Decision

### 短期（立即生效）：建立 PO 字段变更 SOP

落地的强制规范见 [`docs/20260728-PO字段变更与DDL落地规范.md`](../02-规范/20260728-PO字段变更与DDL落地规范.md)。核心要求：

- 任何 `*PO.java` 的字段新增 / 重命名 / 删除 / 类型变更都必须配套 `script/ddl/postgresql/V<YYYYMMDD>__*.sql` 幂等迁移。
- 同一 PR/commit 内必须在 live PG 跑一次，PR 描述贴 psql 输出。
- PR review checklist 显式覆盖"DDL 与 PO 是否 1:1 对得上"。
- 应急流程：代码已合并但 DDL 没跑 → 优先回滚代码，或立即在 live 上手工跑 + 补留痕脚本。

### 中长期（分阶段）：接入 Flyway

#### 阶段 1：拆分 DDL 目录（必须）

把现有 `script/ddl/postgresql/` 拆成两个语义不同的子目录：

```
script/ddl/postgresql/
├── baseline/                 # 基线 DDL（一次性，跑过就再也不跑）
│   ├── flowengine-form.sql
│   ├── flowengine_workflow.sql
│   ├── sys_extend_tables.sql
│   └── ...                  # 把现有 DROP/CREATE 风格的全量脚本挪进来
└── migrations/               # 增量迁移（幂等，Flyway 自动按版本顺序应用）
    ├── V20260405_001__fe_form_design_lifecycle_columns.sql
    └── V20260728__form_design_lifecycle_columns.sql
```

迁移：`git mv` 重命名到对应目录，加 README 说明两个目录的语义。

这一步**不引入任何依赖**，纯工程目录调整。

#### 阶段 2：pom 引入 Flyway

在 `ruoyi-admin/pom.xml` 添加：

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
    <!-- Spring Boot 4.x BOM 自带 Flyway 11.x；不指定 version 走 BOM -->
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-database-postgresql</artifactId>
    <!-- PostgreSQL 适配器，Flyway 10+ 必加 -->
</dependency>
```

Spring Boot 4 的 `spring-boot-dependencies` BOM 已经管理 `flyway.version`，**不需要**显式指定版本。

#### 阶段 3：application.yml 配置

考虑项目用的是 `baomidou dynamic-datasource-spring-boot-starter`（多数据源），Flyway 必须显式指定"绑哪个数据源"。有两种方式：

**方案 A（推荐）**：Flyway 只对 master 数据源生效，并在 `baseline/` 标记 baseline 已应用。

```yaml
spring:
  flyway:
    enabled: true
    locations:
      - classpath:db/migration/baseline
      - classpath:db/migration/migrations
    baseline-on-migrate: true
    baseline-version: 1
    # 动态数据源场景：Flyway 在 dynamic-datasource 之前运行，
    # 需要确保 Flyway 用的是同一个 master URL。
```

但 `classpath:db/migration/...` 是把 DDL 放到 `src/main/resources/db/migration/...` 下，会跟工程里现有的 `script/ddl/postgresql/` 物理分开。要么物理复制 / 软链过去，要么用绝对路径配置：

```yaml
spring:
  flyway:
    locations:
      - filesystem:script/ddl/postgresql/migrations
      - filesystem:script/ddl/postgresql/baseline
```

**方案 B**：把 DDL 全量拷贝到 `src/main/resources/db/migration/`，靠 Maven resource 过滤。简单但有内容漂移风险。

**采用方案 A**，并要求 Flyway 只对 master 数据源生效；动态数据源场景下需要在 `ruoyi-admin` 启动顺序里确保 Flyway 比 dynamic-datasource 先初始化（Spring Boot 默认就是 Flyway 早于 DataSource bean）。

#### 阶段 4：基线（DROP/CREATE 脚本）一次性应用 + Flyway 历史表打点

最棘手的一点：**baseline/ 下的 `DROP TABLE / CREATE TABLE` 脚本对 Flyway 来说是非法的**——它们不是增量迁移，是重建。处理方式：

1. **首次接入 Flyway 时**，在 live 上手工跑一次 `baseline/` 全量脚本（这其实就是当前的生产部署流程）。
2. 跑完后 `INSERT INTO flyway_schema_history(version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES (1, '<< Flyway Baseline >>', 'BASELINE', '<< Flyway Baseline >>', NULL, 'currentUser', NOW(), 0, TRUE);`（这正是 `baseline-on-migrate: true` 的语义，Flyway 会自动做）。
3. 之后 Flyway 只扫 `migrations/`，跳过 `baseline/`。

#### 阶段 5：CI 加"DPO vs DDL"静态检查（锦上添花）

可在 CI 里加一条脚本：
- 提取本次 PR 修改的 `*PO.java` 中新增字段的列名 + 类型 + 默认值。
- 提取 `script/ddl/postgresql/migrations/V<date>__*.sql` 中新增的列。
- diff 二者，不一致就 fail。

实现成本低（一个 shell/python 脚本），但需要先有"PO 字段类型 → DDL 类型"的映射表。MVP 阶段先不上，靠 review 把关。

### 不引入 Flyway 的代价（为什么不选"啥都不做"）

如果不引入 Flyway，项目会持续暴露在"PO 加字段忘了跑 DDL"的风险下：

- 短期靠人肉 review，**一定会有遗漏**——本次事故就是反例。
- 没有迁移历史记录，"我前天跑了什么"全靠开发者记忆。
- 没有 `flyway_schema_history` 这样的应用级审计表，无法回答"live 数据库现在跑到了哪个版本"。
- 测试 / 预生产 / 生产 / UAT 多套环境部署时，靠 wiki + 口头同步，**部署失败的概率不为 0**。

## Consequences

### 变简单的部分

- 每次合并 PR 之后，"记得跑 SQL"不再依赖人。
- 新人入职第一次跑后端，**只需要 `mvn spring-boot:run`**，DB 自动迁移到位。
- 多环境部署（UAT / 预生产 / 生产）天然一致。
- 出现"PO 和 DB 不一致"这种低级错误的概率降为 0。

### 变复杂的部分

- 引入一个新的"运行时依赖"（Flyway），需要在所有部署环境里跟着升级。
- baseline/ 目录的 DDL 必须**保证幂等到能跨环境反复跑**——但当前很多 `DROP/CREATE` 脚本不是幂等的，需要重写或冻结。
- 失败回滚语义复杂：Flyway 默认无事务（PostgreSQL 是单事务，但若跨多语句且失败需要手动 `flyway repair`）。
- 与 dynamic-datasource 的初始化顺序需要测一遍。
- 引入新的"基础设施工具"，新人需要额外学习成本。

## Trade-offs

| 维度 | 当前（手工迁移） | 决策（Flyway + SOP） |
|---|---|---|
| 防 DDL 不同步 | 靠 review，**已漏 1 次** | Flyway 自动 + SOP 强制 checklist |
| 部署一致性 | 靠 wiki 同步 | 自动一致 |
| 引入成本 | 0 | ~1-2 人天工作量（拆分目录 + 加依赖 + 写 baseline + 接入测试） |
| 运维成本 | 每次部署都要查清单 | Spring Boot 启动自动跑 |
| 回滚能力 | 手工 rollback | Flyway `repair` / 手工 `flyway_schema_history` 标记 |
| 团队学习成本 | 0 | Flyway 版本控制概念 |

**净判断**：引入成本可控，长期收益显著大于成本。

## Alternatives Considered

### 替代 1：继续手工迁移 + 加强 review

**优点**：0 成本。
**缺点**：本次事故就是反例。人工 review 永远会有遗漏，特别是新成员或赶工时。
**结论**：仅作为短期过渡方案（已采纳，即 SOP），但中长期不可持续。

### 替代 2：Liquibase

**优点**：和 Flyway 同级方案，Spring Boot 也支持。Liquibase 用 XML/YAML 描述 schema，diff 能力更强（可以从现有 DB 反向生成 changelog）。
**缺点**：
- 项目里 DDL 已经写在 `.sql` 文件里，迁移到 Liquibase 的 XML/YAML 工作量大。
- Liquibase 的"声明式"对 PostgreSQL 特有语法（`COMMENT ON`、`DO $$ ... $$`）支持不如 Flyway 直接接受 `.sql` 文件来得顺。
- 工程里已经有"沿用 `.sql` 迁移"的目录和命名约定，Liquibase 破坏性更大。
**结论**：未采纳，迁移成本高、收益相当。

### 替代 3：用 GitOps / DBA 工具 / Atlas 等外部工具

**优点**：能跨语言、跨数据库。
**缺点**：引入新的中间件层，对单体工程来说过重。
**结论**：未采纳，单体工程不需要。

### 替代 4：在 MyBatis-Plus 侧禁用自动 SELECT（`select(...)` 显式指定字段）

**优点**：能解决"PO 加字段 SELECT 立刻炸"这一类问题（不再报语法错误，未映射的列会得到 null）。
**缺点**：
- 没解决根本问题：DDL 不同步 → INSERT/UPDATE 也会炸（虽然 MP 用字段反射 INSERT，能写出数据库不存在的列会抛异常）。
- 业务上每加一个字段都得在所有 `*Mapper.xml` 里改一次 SELECT 列表，工作量巨大且易遗漏。
**结论**：不可行，仅作为应急止血方案。

## Implementation Plan（建议分阶段上线）

| 阶段 | 工作量 | 负责人建议 | 风险点 |
|---|---|---|---|
| 1. 拆分 `script/ddl/postgresql/` 为 `baseline/` + `migrations/` | 0.5 人天 | 后端 | 历史 `.sql` 重命名需要关注 IDE 历史记录 |
| 2. pom 引入 Flyway + 在 dev 配置启用 | 0.5 人天 | 后端 | 与 dynamic-datasource 启动顺序的兼容 |
| 3. baseline 脚本加幂等 + 在本地 live 跑一次 | 1 人天 | 后端 + DBA 配合 | 脚本里有 `DROP TABLE`，需要 review |
| 4. Flyway 历史表打 baseline（首次部署时） | 0.5 人天 | 后端 | 灰度上线 |
| 5. 文档更新（CI 接入、Demo 演练、应急 SOP） | 0.5 人天 | 后端 | 文档滞后 |

合计 ~3 人天。建议在下一个 sprint 内完成。

## 相关文档

- 短期 SOP：[`docs/20260728-PO字段变更与DDL落地规范.md`](../02-规范/20260728-PO字段变更与DDL落地规范.md)
- 历史迁移脚本：`script/ddl/postgresql/V20260728__form_design_lifecycle_columns.sql`（本次事故补的幂等迁移）
- Spring Boot 4 Flyway 自动配置参考：https://docs.spring.io/spring-boot/docs/4.1.x/reference/html/data.html#data.sql.migration
- Flyway 11 文档：https://documentation.red-gate.com/fd

## Review Notes

> 在 Accepted 前，需要至少 1 位架构 owner 签字 + 1 位 DBA 签字（如果是单人小团队，可由同一人签字并在 Review Notes 里注明）。
> 签字：[_______] 日期：________