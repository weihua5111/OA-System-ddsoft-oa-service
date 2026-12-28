# R3 运行层性能与 EXPLAIN 证据（ROOT-MERGE）

- 生成时间：2026-12-28T13:22:57+08:00
- 被测后端：http://127.0.0.1:8083

## 1. 只读动作并发压测
- 并发 8，总请求 640，耗时 37.56s，吞吐 17.04 req/s
- 成功 640 / 失败 0（成功率 1.0）
- 全量延迟 ms：avg=129.21 p50=76.42 p95=442.53 p99=830.3 max=1164.57

| 动作 | n | ok | avg(ms) | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|---|
| `app.list` | 80 | 80 | 84.7 | 76.09 | 201.29 | 226.75 | 236.12 |
| `org.user.query` | 80 | 80 | 85.53 | 60.6 | 233.65 | 298.52 | 447.13 |
| `org.user.search` | 80 | 80 | 86.6 | 65.23 | 187.89 | 272.61 | 358.03 |
| `org.dept.list` | 80 | 80 | 77.58 | 58.08 | 187.15 | 261.27 | 442.53 |
| `menu.node.list` | 80 | 80 | 438.4 | 420.51 | 854.41 | 1081.23 | 1164.57 |
| `org.role.query` | 80 | 80 | 90.65 | 69.43 | 173.43 | 374.73 | 422.48 |
| `carousel.list` | 80 | 80 | 84.43 | 58.28 | 190.65 | 293.98 | 401.78 |
| `settings.config.list` | 80 | 80 | 85.82 | 59.93 | 202.58 | 240.62 | 465.33 |

## 2. EXPLAIN (ANALYZE, BUFFERS)
| 查询 | 执行耗时(ms) | 规划(ms) | 顶层节点 | 顺序扫描 | 索引使用 |
|---|---|---|---|---|---|
| platform.tenant.query (tenant list + 实时 account_count 子查询) | 0.194 | 1.052 | Limit | Seq Scan | False |
| org.user.search (ILIKE keyword) | 0.107 | 0.862 | Limit | Seq Scan | False |
| org.user.query (user list join dept) | 0.166 | 1.504 | Limit | Seq Scan | True |
| menu.node.list (sys_menu del_flag=0) | 1.265 | 0.94 | Sort | Seq Scan | False |
| app.list (sys_app del_flag=0) | 0.098 | 1.054 | Limit | Seq Scan | False |
| carousel.detail (sys_carousel by id) | 0.066 | 0.352 | Seq Scan | Seq Scan | False |
| carousel.detail (sys_carousel_image by carousel_id) | 0.074 | 0.579 | Sort | Seq Scan | False |
| 权限码查询 (sys_menu perms IN) | 0.04 | 0.429 | Bitmap Heap Scan | - | True |
| settings.config.get (system_user_config by user/type) | 0.046 | 0.697 | Limit | - | True |
| role_menu 授权查询 (sys_role_menu join sys_menu) | 1.821 | 1.19 | Hash Join | Seq Scan | True |
