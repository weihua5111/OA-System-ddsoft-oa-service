# 重构前备份与还原

2026-12-11 建立。用户授权「功能不变前提下可重构整个项目，先备份好，出问题可还原」。
本目录是**可复现的备份工具**，备份产物放在仓库外（`D:\dev\_backup\<日期>\`），不入库。

## 备份产物清单

| 文件 | 内容 |
|---|---|
| `oa-service.bundle` | 后端完整 git 历史（`git bundle verify` 报 complete history） |
| `oa-web.bundle` | 前端完整 git 历史 |
| `db/schema.sql` | 1236 张表的 CREATE TABLE（类型取自 `pg_catalog.format_type`） |
| `db/sequences.sql` | 549 个序列定义 |
| `db/sequence_values.sql` | 序列当前值（`setval`），**必须在建表之后执行** |
| `db/indexes.sql` | 索引定义 |
| `db/data/<表名>.csv` | 472 张非空表的数据，共 209,264 行，COPY CSV 格式 |
| `db/manifest.csv` | 每表行数清单（含空表），用于还原后对账 |
| `db/flyway_schema_history.csv` | 迁移历史 339 条，还原后迁移状态才对得上 |

代码侧另打了 tag `refactor-baseline-20261211`（两个仓库都有）。

**tag 只保已提交内容**：当时工作区有并行会话的未提交改动（后端 23 项、前端 310 项），
tag 与 bundle 都不含它们。要保那部分需另行处理。

## 生成备份

```bash
# 代码（在各自仓库根执行）
git tag -a refactor-baseline-<日期> -m "重构前基线"
git bundle create <备份目录>/oa-service.bundle --all
git bundle verify <备份目录>/oa-service.bundle

# 数据库（只读，不改库）
PGPW=<口令> java -cp <postgresql-jdbc.jar> scripts/backup/DbBackup.java <备份目录>/db
```

口令只从环境变量传，**不写进任何文件**。

## 还原顺序（顺序错了会大面积失败）

1. `sequences.sql` —— 序列定义
2. `schema.sql` —— 建表（列默认值引用 `nextval`，所以序列必须先建）
3. `sequence_values.sql` —— 序列当前值（identity 序列随表创建，所以必须在建表后）
4. `indexes.sql`
5. `data/*.csv` —— `COPY <表> FROM STDIN WITH (FORMAT csv, HEADER true)`
6. `flyway_schema_history.csv` —— 否则 Flyway 会认为迁移没跑过而重复执行

## 还原验证（已实测，不是纸面步骤）

`VerifyRestore.java` 在**隔离 schema** `zz_restore_verify` 里重建并比对行数，然后删除该 schema，
不碰 `public`。2026-12-11 实测结果：

- 序列定义 548 成功 / 0 失败
- 建表 **1234 成功 / 1 失败**
- 序列赋值 548 成功 / 28 失败
- 抽样 12 张表（含 `collab_task` 900 行、`sys_menu` 1563 行、`fe_frm_fd_1_v1`、
  `attendance_*`、`hr_*`、`form_design`、`fe_oa_notice`、`sys_user`）**行数全部一致，0 不一致**
- 隔离 schema 删除后残留 0

### 已知缺口

剩余 1 张建表失败与 28 个 `setval` 失败都指向 Flowable 的 identity 序列
（如 `act_evt_log_log_nr__seq`）——这类序列由表列的 identity 属性隐式拥有，
`CREATE SEQUENCE IF NOT EXISTS` 与 `setval` 的时机对不上。
还原 Flowable 相关表时需单独处理其 identity 列。

### 两个踩过的坑（工具里已修，别再犯）

1. **漏序列**：首版只导表与索引，还原时 **438/1235 条建表语句失败**，
   报 `relation "xxx_id_seq" does not exist`——列默认值引用了没导出的序列。
2. **类型手工映射**：`information_schema` 对数组只报 `ARRAY`，手工 switch 必然漏。
   改用 `pg_catalog.format_type(atttypid, atttypmod)` 后建表失败从 3 降到 1。
3. **一次 DROP SCHEMA CASCADE 删 1200+ 张表**会超 `max_locks_per_transaction`，
   报 `out of shared memory` 并**留下残留 schema**。工具改为每批 80 张表分批删。

**所以「备份完成」必须用还原验证证明，不能只看导出没报错。**