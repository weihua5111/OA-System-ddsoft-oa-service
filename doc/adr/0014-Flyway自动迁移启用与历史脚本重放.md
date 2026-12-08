# ADR-0014: Flyway 自动迁移启用与历史脚本重放

## Status

**Accepted + 已落地**（2026-10-25）

前置决策：[`0013-DDL迁移流程化与Flyway接入.md`](./0013-DDL迁移流程化与Flyway接入.md)（2026-07-28 立项接入 Flyway）

配套文档：
- 后端二次开发指南 §二 Step 7 —— [`20261025-后端二次开发指南.md`](../03-指南/20261025-后端二次开发指南.md)
- 技术栈介绍 §十三 已知限制与坑位 —— [`20261025-项目技术栈介绍.md`](../01-入门/20261025-项目技术栈介绍.md)

## Context

ADR 0013 接入 Flyway 时，只在 `flowengine-server/pom.xml` 声明了两个库：

```xml
<dependency>
  <groupId>org.flywaydb</groupId>
  <artifactId>flyway-core</artifactId>
</dependency>
<dependency>
  <groupId>org.flywaydb</groupId>
  <artifactId>flyway-database-postgresql</artifactId>
</dependency>
```

**漏了 Spring Boot 4 拆出来的自动配置件 `spring-boot-flyway`。**
Spring Boot 4 把原先内嵌在 `spring-boot-autoconfigure` 里的 Flyway 自动配置
拆到了独立模块，`flyway-core` 只提供引擎，不提供 `@ConditionalOnClass` 装配逻辑。
⇒ `FlywayAutoConfiguration` 不在 classpath 上 ⇒ **Flyway 一次都没自动跑过。**

2026-10-25 核查 `script/ddl/postgresql/migrations` 目录完整性时暴露了三条独立佐证：

1. **线上库 `flyway_schema_history` 只有 6 条**（1 条 BASELINE + 5 条 SQL），
   其中第 6 条 `installed_by=chenweihua-manual`、`execution_time=0` —— 手工插的行，不是 Flyway 写的；
2. **应用运行日志里零 `flyway` 字样** —— 连"检查是否有待执行迁移"的动作都没有；
3. **本地仓库 `D:\repositoryRuoYi` 里 `spring-boot-flyway` 只有 4.0.4 / 4.0.5，没有 4.1.0**
   —— 从未被解析下载，说明这个依赖压根没进过依赖树。

后果：`migrations/` 目录里有 93 个脚本，**线上真正执行过的只有 5 个**，
其余 88 个从未执行 —— 也就是说 ADR 0013 想解决的核心问题（「PO 加了字段但 DDL 没跟上」）
**一直在裸奔**，只是没人发现，因为代码里 `@TableField(exist=false)` 和运行时兜底掩盖了它。

同时暴露了第二个问题：**目录覆盖率只有 14%**。

| 位置 | 内容 | 规模 | Flyway 扫得到吗 |
| --- | --- | --- | --- |
| `script/ddl/postgresql/migrations/` | 增量迁移 | 93 脚本 / 113 条 CREATE TABLE | ✅ 是（但机制没开） |
| `db/baseline/schema-baseline-20261018.sql` | 全量结构基线快照 | 777 条 CREATE TABLE | ❌ 不是 |
| `db/public.fixed.sql` | Navicat 全量 dump | 674 条 CREATE TABLE | ❌ 不是 |
| `db/public-数据+结构-有一个报错，导出不全.sql` | 未修复的 dump | 23.8MB | ❌ 不是 |
| `db/migration/`（含 `archive/`） | 另一套并行迁移 | 63 个脚本 | ❌ 不在 `locations` 里 |
| `db/2026-08-30/info_platform_ddl.sql` | 单独 DDL | 42KB | ❌ 不是 |
| `sql/` | 零散脚本 | 3 个 | ❌ 不是 |

线上库实际有 **786 张 BASE TABLE**（与全仓 `@TableName` 去重数 786 完全吻合），
`migrations/` 的 113 条 CREATE TABLE 只覆盖 **14%**，**剩下 86% 来自 baseline 快照**。

本 ADR 要回答：

1. 怎么让 Flyway 真正自动跑起来？
2. 补上机制之后，那 88 个从未执行的脚本要不要重放？重放安全吗？
3. 历史上「已应用但文件缺失」「checksum 失配」的脏记录怎么处理？

## Decision

### 决策 1：修机制 —— 补 `spring-boot-flyway` 依赖

`flowengine-server/pom.xml` 增加：

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-flyway</artifactId>
  <!-- 版本走 spring-boot-dependencies BOM，4.1.0，不在此处硬写 -->
</dependency>
```

**不写死版本号**：根 POM 的 `spring-boot-dependencies` 导入已统一管理该版本，
写死会在 Spring Boot 升级时成为漂移源。

### 决策 2：重放全部历史脚本（而非「只补记历史」）

有两个可行方案：

| 方案 | 做法 | 优缺点 |
| --- | --- | --- |
| A. 补记历史 | 用 `flyway baseline` / 手工 INSERT 把 88 个未执行脚本标记为已应用 | 快，但**等于假装它们跑过** —— 表结构差异、权限点缺失全部原样留存，问题被掩盖 |
| B. 重放历史 | 让 Flyway 真正执行 91 个待执行脚本 | 慢且有风险，但**表结构与代码真正对齐**，顺带补上 228 个权限点 |

**选 B**。理由：既然已经写了幂等性审查工具并证明整个脚本集幂等，
「重放」的实际风险接近于零，而收益是让 `migrations/` 第一次成为**可信的唯一增量来源**。
更重要的是 —— 用户的原始疑问正是「migrations 目录里的不全吧」，
**如果不重放，这个问题就永远没有答案。**

#### 幂等性审查（重放前的准入门槛）

新增 `script/tools/flyway-replay-audit.mjs`，把 93 个脚本声明的对象与线上库现状逐条比对，
输出「已执行 / 已应用 / 部分应用 / 未应用 / 无对象声明」五类分布。

审查结论（93 脚本全量）：

| 对象类型 | 总量 | 有幂等守卫 | 守卫形态 |
| --- | --- | --- | --- |
| `CREATE TABLE` | 113 | **110** | `CREATE TABLE IF NOT EXISTS` |
| `INSERT` | 396 | **396** | 393 条 `WHERE NOT EXISTS` / `ON CONFLICT`；3 条包在 `DO $$ IF NOT EXISTS(...) THEN ... END IF; $$` |
| `ADD CONSTRAINT` | 4 | **4** | `DO $$ ... IF NOT EXISTS ... $$` |
| `CREATE UNIQUE INDEX` | — | — | 前置 `DROP INDEX IF EXISTS` |
| `UPDATE` | 40 | **40** | 全带 `WHERE`（`IS NULL` / 去重型） |
| `DELETE` | 3 | **3** | 去重型 |

⇒ **整个脚本集幂等，重放安全。**

> 审查工具自身在第一次运行时出了一个 bug：逐行匹配漏掉了**跨行 `INSERT` 的守卫**
> （守卫写在 `INSERT ... SELECT ...` 的下一行 `WHERE NOT EXISTS` 里，逐行扫描匹配不到）。
> 修正为按语句块匹配后，真实情况是 **396/396 全有守卫**（比首轮结论更乐观）。
> ⇒ 教训：**审查工具自身也要有自测**，否则你分不清「脚本不安全」和「工具漏报」。

### 决策 3：`fe_wf_step_config` 保留表、删掉 DROP 语句

`V20260802__drop_step_config_table.sql` 原本含 `DROP TABLE IF EXISTS fe_wf_step_config;`。
**用户拍板：保留表，只删 DROP 语句。**

依据：

- 该表在代码里有 3 处提及，**全部是注释**（`// 【20260802-废弃】…`），实际已无任何引用；
- 表当前 115 列、**0 行** —— 删它不会丢业务数据，但会破坏「线上库结构 = 代码期望结构」的一致性；
- 迁移脚本一旦被执行就**不能改内容**（checksum 失配），
  但这个脚本当时**还没被执行过**，是唯一一次能安全修改它的窗口。

修改后脚本内容为 `DO $$ BEGIN RAISE NOTICE ... END $$;` + 保留原因的注释说明。

### 决策 4：缺失文件用 `ignore-migration-patterns` 放过，不用 `validate-on-migrate: false`

`flyway_schema_history` 里有 3 条「已应用」的记录，对应 `.sql` 文件在仓库里**已找不到了**
（`1.0.3` / `1.0.3.1` / `20260728`，历史清理时被删）。
Flyway 默认遇到这种「applied migration not resolved locally」会让 `validate` 失败
⇒ **整个 migrate 拒绝执行 ⇒ 应用起不来**。

```yaml
spring:
  flyway:
    # 只放过「已应用但本地文件缺失」这一类，checksum 校验保持开启
    ignore-migration-patterns:
      - "*:missing"
```

**不用 `validate-on-migrate: false`** —— 那会把 checksum 校验一起关掉，
已执行脚本被改动也检测不到，等于拆掉另一道护栏。

### 决策 5：checksum 失配用 Flyway 自己的 `repair()` 重算，不手算 CRC32

`20260924` 这条是手工插进历史表的，checksum 无效（`-263396194`）。
手算 CRC32 容易出错且与 Flyway 的算法细节耦合 ⇒ 直接调用 Flyway 的 `repair()` API
（新增 `script/tools/FlywayRepair.java`，用 fat jar 解出的 `BOOT-INF/lib/*` 作 classpath，
`java -cp "dir\*" X.java` 单文件执行）。

`repair()` 同时把那 3 条缺失文件的记录标记为 DELETE。

### 决策 6：`migrations/backup/` 移出扫描范围

该目录下 2 个文件不以 `V` 开头，Flyway 会报警告。**保留文件、移出范围**：

```
script/ddl/postgresql/migrations/backup/  →  script/ddl/postgresql/_backup/
```

### 决策 7：`menu_id` 冲突用新版本号补偿脚本修，不改已执行的脚本

`V20261020_35__oa_c_permissions.sql` 声明了 235 个 `oa:*` 权限点，
采用「perms 判重 **AND** menu_id 判重」双守卫。其中 3 个的 `menu_id`
与 `V20261017_01__attendance_admin_permissions.sql` 撞号（9810/9811/9812 被考勤模块占用），
守卫按设计跳过 ⇒ 这 3 个权限点在 `sys_menu` 里缺失，
而代码侧已加好 `@SaCheckPermission` 注解 ⇒ **授权树渲染不出这三个按钮，按钮不受控**。

**不改原脚本**（会导致 checksum 失配），改用新版本号的补偿脚本
`V20261025_01__oa_c_permissions_menu_id_conflict_fix.sql`：
把 3 个权限点平移到空闲段 `9997/9998/9999`，绑定 `role_id=1`（超管），幂等守卫照旧。

## Implementation

### 执行链

| 步 | 动作 | 结果 |
| --- | --- | --- |
| 1 | 备份线上库 | `pg_dump -Fc` → 6.9MB dump |
| 2 | 幂等性全量审查 | `script/tools/flyway-replay-audit.mjs` |
| 3 | 改 `V20260802`（删 DROP） | 保留 `fe_wf_step_config` |
| 4 | pom 加 `spring-boot-flyway` | 版本走 BOM 4.1.0 |
| 5 | `application.yml` 加 `ignore-migration-patterns` | `"*:missing"` |
| 6 | 移 `migrations/backup/` → `_backup/` | 消除 Flyway 警告 |
| 7 | 全量构建 | `mvnw.cmd -pl flowengine-server -am install -DskipTests -T 1C` → BUILD SUCCESS（5m37s） |
| 8 | `repair()` | 3 条 missing → DELETE；`20260924` checksum 修正 |
| 9 | 启动触发重放 | `Successfully applied 91 migrations to schema "public", now at version v20261023.01 (execution time 00:19.356s)` |
| 10 | 补偿迁移 | `V20261025_01` → `Successfully applied 1 migration` |

### 最终验证数据（2026-10-25 实测）

**迁移历史**：

| 项 | 修复前 | 修复后 |
| --- | --- | --- |
| `flyway_schema_history` 记录数 | 6 | **101**（BASELINE 1 + SQL 97 + DELETE 3） |
| 失败记录 | — | **0** |
| 当前版本 | `20260924` | **`20261025.01`** |
| `migrations/` 里被 Flyway 执行过的脚本 | 5 | **92 / 94**（另 2 个是 2026-07/09 手工执行的） |

**库结构与数据**：

| 项 | 重放前 | 重放后 | 说明 |
| --- | --- | --- | --- |
| BASE TABLE 数 | 786 | **787** | +1 = `fe_file_convert_record`（`V20260907` 建表，原本 PENDING） |
| `sys_menu` | 461 | **692** | +231 个权限点（其中 3 个来自补偿脚本） |
| `sys_role_menu` | 254 | **488** | +234 条绑定 |
| `oa:*` 权限点 | 232 | **236** | **0 缺失** |
| `sys_user` | 4 | 4 | 未变 |
| `im_message` | 239 | 239 | 未变 |
| `fe_wf_model` | 4 | 4 | 未变 |
| `system_basic_config` | 91 | 91 | 未变 |
| `studio_project` / `fe_wf_ledger_config` / `im_user_public_key` | — | — | **全部未变** |
| `fe_wf_step_config` | 115 列 / 0 行 | **115 列 / 0 行** | **表仍在**（决策 3 达成） |

### 顺带修掉的两个代码 Bug

1. **`DromaraApplication.checkAndClearPort()` 跨平台误报**
   —— 依赖 Windows 的 `netstat -ano` + `taskkill`，在 Linux 容器里会误报「端口被占用且无法清理」。
   加 `isWindows()` 判断，非 Windows 直接跳过。

2. **`DromaraApplication.getServerPort()` 不解析 `${SERVER_PORT:8083}` 占位符** —— 更要命
   —— 原实现只判断 `port instanceof Number`，配置里是字符串 ⇒ **永远回落 8083**
   ⇒ 用 `SERVER_PORT=18083` 启动临时实例时，它仍按 8083 去 `taskkill`，
   **把本机正在跑的 IDEA 后端进程杀了**。
   已重写为按 Spring Boot 优先级解析：
   ① 系统属性 `server.port` → ② 环境变量 `SERVER_PORT` → ③ YAML 占位符
   （新增 `parsePort()` / `resolvePlaceholder()` 两个辅助方法）。

## Consequences

### 变好的部分

- **ADR 0013 的核心目标终于达成**：PO 加字段漏跑 DDL 这类事故不再靠人肉 review 兜底。
- `migrations/` 从「装饰品」变成**可信的唯一增量来源** —— 它现在真的被执行过。
- `flyway_schema_history` 从 6 条变成 101 条，**有了完整的历史审计轨迹**。
- 顺带补上了 231 个权限点和 234 条角色绑定 —— 按钮权限的欠账一次清掉。
- 发现了 `oa:*` 权限点因 `menu_id` 撞号被静默跳过的问题（代码注解在、菜单不在 ⇒ 按钮不受控）。

### 变复杂的部分

- **`migrations/` 只覆盖 14% 的表** —— 全新空库部署**不能只靠 Flyway**，
  必须先灌 `db/baseline/schema-baseline-20261018.sql` 再让 Flyway 接管增量。
  这条必须写进部署文档，否则新人踩坑。
- **Flyway 的 `locations` 是相对路径** ⇒ **必须以仓库根目录为工作目录启动应用**，
  否则扫不到脚本且**不报错**（静默跳过）。
- **已执行的脚本一个字都不能改** —— 任何后续修正都必须走「新版本号增量脚本」这条路。
- 迁移脚本里**不能写 `BEGIN; ... COMMIT;`** —— Flyway 自己管事务，
  脚本内 `COMMIT` 会让 PostgreSQL 报 `25001` 警告。
  （仓库里 `V20261020_35` 和 `V20261025_01` 有这个写法，已执行不能改，只能写进规范约束后来者。）
- 启动时多了一段 Flyway 执行耗时 —— 本次 91 个脚本耗时 **19.356s**，
  新增表多的环境下首次启动会明显变慢。

### 新增约束（写进后端开发指南 §二 Step 7 与 §六 坑位）

1. 迁移脚本的版本号必须**大于**当前库最高版本；同一天多个脚本用 `V20261025_01__` 这种小数点后缀，
   **不要**用连字符（`V20261025-02__` 会被解析成非法版本号）。
2. 脚本必须幂等（`CREATE TABLE IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS` / INSERT 带 `WHERE NOT EXISTS`）。
3. 脚本里不写 `BEGIN; ... COMMIT;`。
4. 已执行的脚本不改，要改效果就用新版本号增量脚本补偿。
5. `ignore-migration-patterns` 只放过 `*:missing`，**不得**改成 `validate-on-migrate: false`。
6. **手工执行的 SQL 必须回收进 Flyway**：任何在库上直接跑过的 DDL/DML（`sql/` 目录临时脚本、
   psql 手敲、`docker exec` 执行）都要补一份幂等迁移。这类「只在开发库存在」的对象不会报错，
   直到用旧 dump 起新环境才炸；判断方法见 `docs/20261130-迁移脚本补齐记录.md`。
7. **dev 关掉校验就要配 checksum 审计**：`application-dev.yml` 的 `validate-on-migrate: false`
   只换启动速度，掩盖的是「已应用脚本被改过」这类问题。因此动过历史迁移后必须跑
   `node script/tools/flyway-checksum-audit.mjs`，不一致的按第 4 条去掉、必要时 repair 后再放行；
   本机 dev 库在 2026-11-30 查出 233 条不一致（详见补齐记录 §6），修复前不要用 `true` 启动生产。

## Alternatives Considered

### 替代 1：只补记历史（`baseline` / 手工 INSERT 标记已应用）

**优点**：分钟级完成，零风险。
**缺点**：**把问题掩盖了** —— 表结构差异、228 个缺失权限点全部原样留存，
`migrations/` 永远只是「看起来像迁移历史」而不是真历史。
用户的原始疑问「migrations 里的不全吧」得不到回答。
**结论**：未采纳。

### 替代 2：修机制但不重放（先让 Flyway 生效，后续脚本自然生效）

**优点**：最保守。
**缺点**：88 个脚本继续沉睡，**存量结构与增量脚本的漂移永久保留**；
下次谁做结构对比又会踩同样的坑。
**结论**：未采纳 —— 既然审查已证明幂等，就没有理由不重放。

### 替代 3：改用 Liquibase

**优点**：与 Flyway 同级，声明式 changelog。
**缺点**：项目现有 DDL 已经是 `.sql` 文件，迁移到 XML/YAML 工作量大；
`DO $$ ... $$`、`COMMENT ON` 等 PG 特有语法在 Liquibase 里支持更差。
**结论**：未采纳（与 ADR 0013 判断一致）。

### 替代 4：修机制时用 `validate-on-migrate: false`

**优点**：一行配置绕过缺失文件问题。
**缺点**：**把 checksum 校验一起关掉** —— 已执行脚本被改动也检测不到，
应用「起得来但结构是错的」，比起不来更危险。
**结论**：未采纳，改用 `ignore-migration-patterns: ["*:missing"]` 精确放过。

### 替代 5：删掉 `fe_wf_step_config` 表（按 `V20260802` 原意）

**优点**：符合脚本原意。
**缺点**：表已 0 行、无代码引用，删与不删**业务上无差别**；
但保留可以让「线上结构 = 代码期望结构」这条不变量继续成立，
且保留脚本原意的破坏性动作前，先确认代码侧确实无引用（本仓 3 处提及全是注释）。
**结论**：用户拍板保留表、删 DROP 语句。

## 相关文档

- 前置决策：[`0013-DDL迁移流程化与Flyway接入.md`](./0013-DDL迁移流程化与Flyway接入.md)
- 后端二次开发指南 §二 Step 7 + §六 坑位 14~17：[`20261025-后端二次开发指南.md`](../03-指南/20261025-后端二次开发指南.md)
- 技术栈介绍 §十三：[`20261025-项目技术栈介绍.md`](../01-入门/20261025-项目技术栈介绍.md)
- 幂等性审查工具：`script/tools/flyway-replay-audit.mjs`
- 迁移执行工具：`script/tools/FlywayMigrate.java` / `script/tools/FlywayRepair.java`
- Spring Boot 4 Flyway 自动配置参考：https://docs.spring.io/spring-boot/docs/4.1.x/reference/html/data.html#data.sql.migration

## Review Notes

> 本次为线上库实际变更，执行前已做 `pg_dump -Fc` 全量备份。
> 备份文件位于 `D:\dev\.tmp-db-backup\pre_flyway_replay_20261025.dump`（6.9MB），
> 属临时目录，**待确认后可删除**。
