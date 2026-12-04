# 数据库基线（Baseline）

这个目录存放**能直接起库的完整基线**，解决"仓库里只有增量迁移、没有建库脚本，clone 下来跑不起来"的问题。

## 为什么需要它

- `script/ddl/postgresql/migrations/` 里是 306 个**增量**迁移，最早的一个是 `V1.0.2__fe_wf_timing_submit.sql`，它本身就假设 `fe_wf_*` 表已经存在。
- 库里 `flyway_schema_history` 的第 1 条是 `version=0 / type=BASELINE`（2026-07-28），说明 1255 张表的初始结构历来是外部导入，从未由本仓生成。
- 迁移里**没有** `create table sys_user / sys_menu / sys_role / sys_dept` 这类 RuoYi 基础表，`1236` 张表里只有约 640 张能由迁移创建。
- `application.yml` 配了 `baseline-on-migrate: true` + `baseline-version: 0`，所以空库只会被"打基线 → 跑增量"，跑完仍然缺一半表。

## 基线内容

`flowengine_baseline_20261201.dump`

- 格式：`pg_dump -Fc -Z 9`（PostgreSQL 自定义格式，需 `pg_restore` 还原）
- 来源：2026-12-01 本地开发库（`postgres` 库，PostgreSQL 18.6 的 `postgres:18.6` 容器）
- 内容：**结构 + 全部种子数据 + `flyway_schema_history`**
  - 1255 张表、240 MB 数据、压完 10.11 MB
  - `flyway` 最高版本 `20261130.09`，后续增量从它之后继续跑
  - 含已修复的菜单树（见 `V20261201_01__fix_menu_tree.sql`），新库不会再回到脏状态
- SHA256：`1A0075C0800E5C662E13A5A8403C379FF87EAFD14C75497DB3038210290338A7`

> 注意：基线里含演示数据（`admin/admin123` 等账号）。正式对外部署前必须改口令、清演示数据。

## 获取基线文件（2026-12-04 起不在仓库内）

`flowengine_baseline_20261201.dump` 是 10MB 二进制且含演示账号数据，**已移出版本库**
（见仓库 `.gitignore` 末段）。它作为 Release 附件分发，用目录下的脚本下载并自动校验 SHA256：

```bash
# Linux / macOS / Git Bash
./fetch-baseline.sh

# Windows PowerShell
.\fetch-baseline.ps1

# 走内网制品库（默认地址拿不到时）
BASELINE_URL=https://内网地址/baseline ./fetch-baseline.sh
```

脚本会把文件落到本目录，并使用下方 SHA256 校验；校验不过会保留文件并报错，不会静默继续。

## 新环境初始化步骤

```bash
# 1. 起一个空库
docker run -d --name oa-postgres -p 5432:5432 \
  -e POSTGRES_PASSWORD=你的密码 -e POSTGRES_DB=postgres \
  postgres:18.6

# 2. 还原基线（-O -x 忽略属主与权限，避免账号不匹配报错）
pg_restore -h 127.0.0.1 -U postgres -d postgres \
  --no-owner --no-acl -j 4 \
  script/ddl/postgresql/baseline/flowengine_baseline_20261201.dump

# 3. 校验：表数、flyway 版本
psql -h 127.0.0.1 -U postgres -d postgres -tAc \
  "select (select count(*) from information_schema.tables where table_schema='public'),
          (select max(version) from flyway_schema_history)"
# 期望：1255|20261130.09

# 4. 启动服务，Flyway 自动跑 baseline 之后的新增量
```

## 维护约定

- 基线**不随时更新**。只有当出现"必须重建全新库"的场景，或增量数量多到初始化太慢时，才重新出一版，命名用 `flowengine_baseline_YYYYMMDD.dump`，旧版本保留并在此 README 里标为废弃。
- 每次更新基线，同步更新上面的 SHA256、表数、flyway 版本三行。
- 结构变更仍然**只走 migrations**，基线不是变更通道。

## 与备份脚本的区别

`../_backup/` 下是历史排障时留的临时 SQL 片段（索引清理、历史表快照），不是可还原的基线；需要起库时只认本目录的 dump。
