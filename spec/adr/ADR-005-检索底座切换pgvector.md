# ADR-005 检索底座切换 pgvector：前置不满足，先定基础设施方案

- 状态：**基础设施已就绪（决策项 1 已解决），应用层迁移未实施**（2026-12-24 更新）
- 评估日期：2026-12-24
- 关联：v5.2 任务卡 W0-04（检索底座换 pgvector）；门禁 `scripts/ai-native/wave0_gate.py`
- 编号说明：`ADR-004` 已被 `ADR-004-D1-03-遗留Controller债务清单.md` 占用（且 `scripts/ai-native/verify_d10303.py` 强校验该路径），本文件顺延为 ADR-005。

## 结论（先说结果）

**基础设施前置已解除**：目标库镜像已换成 `pgvector/pgvector:pg18`，PostgreSQL 18.7 上 `vector 1.0.0` 可装（详见文末「决策落地记录」）。
**但应用层检索底座尚未迁移**：`AiKnowledgeRetriever` 仍是 `embedding` text + 应用层余弦、每库最多扫描 3000 块，无 ANN 索引；迁移脚本未写，因为回填与检索质量验证需要真实 embedding 模型（5 个 `WORKAI_AI_*` 当前为空）。
因此 W0-04 的「检索底座换 pgvector」**仍不能打勾**：只完成了底座切换，未完成检索切换。

## 现状证据

### 检索实现

- `script/ddl/postgresql/migrations/V20261226_01__ai_platform_schema.sql:336-349`：`fe_ai_knowledge_chunk.embedding` 为 **text**（存 JSON 数组）。
- `flowengine-workai-infrastructure/.../AiKnowledgeRetriever.java:28-37`：`MAX_CHUNKS_PER_KB=3000`、`MAX_FINAL_HITS=8`、`MAX_PER_DOC=4`。
- `AiKnowledgeRetriever.java:433-460`：应用层逐块解析 + 余弦 + 关键词融合；`:457-459` 处 embedding 失败被静默吞掉。
- `JdbcAiContentRepository.java:183-193` 回写 JSON 字符串；`:196-202` 按 `doc_id DESC, seq ASC LIMIT 3000` 取块。

### 数据库实测（2026-12-24，只读 SELECT，已独立复核）

| 检查项 | 实测结果 |
| --- | --- |
| `pg_available_extensions` 中 `vector` | **0 行（不可装）** |
| `pg_available_extensions` 中 `pg_trgm` | 1 行（可装） |
| `pg_extension` 已安装 | 仅 `plpgsql`、`btree_gist` |
| `fe_ai_knowledge_chunk` 行数 | **0** |
| `fe_ai_knowledge` 行数 | 4（4 个 `SMOKE-KB-*`，`embedding_model_id` 全空） |
| `fe_ai_model` 中 EMBEDDING 类型 | **0 个**（且无 `dimension` 字段） |

**pg_trgm 半安装态仍在**：`public` 下存在 `gtrgm` 类型、29 个相关函数与 `gin_trgm_ops` opclass、23 个 trgm 索引，
但 `pg_extension` 未登记 `pg_trgm`——与历史上「`CREATE EXTENSION` 撞名」的坑一致。装 pgvector 前必须做残留预检。

当前角色为超级用户（`rolsuper=t`），权限不是障碍；障碍是**扩展文件不存在**（容器为官方 `postgres:18.6` 镜像）。

## 方案（前置满足后执行）

1. **前置**：换用含 pgvector 的 PG18 镜像（pgvector ≥ 0.8.1 才支持 PG 18）或由 DBA 预装；装之前先查 `pg_type/pg_class/pg_proc`
   是否已有 `vector` 残留，避免重演 pg_trgm 撞名。扩展安装建议作为运维前置步骤，不放进应用迁移。
2. **结构**：新增列 `embedding_vec vector(N)`，保留 `embedding text` 作回退；**不改已执行的 Flyway 脚本**，只新增迁移
   （建议 `V20270107_01__…`，排在当前最新 `20270106.01` 之后）。
3. **维度**：现在没有 EMBEDDING 模型、没有向量数据、没有 `dimension` 字段——**必须先定维度并登记到模型配置**；
   固定维度列不支持模型混用，换模型需重嵌入或版本化新列。
4. **索引**：HNSW + `vector_cosine_ops`（数据量为 0，IVFFlat 无训练样本，故不选）。
5. **迁移步骤**：加列 → 回填（当前 0 行，回填是空操作）→ 建 HNSW 索引（大表用 `CREATE INDEX CONCURRENTLY`）→
   双写 → 双读对比 → 开关切读路径 → 保留回滚（切回 text 余弦）。
6. **租户隔离**：检索 SQL 始终带 `tenant_id` 与 `kb_id`；注意 HNSW 后置过滤在租户/库选择性高时可能召回不足，
   需 `iterative scan` 或调 `ef_search` 补偿。
7. **关系表 JOIN**：`chunk JOIN doc` 下推 `del_flag` 与元数据过滤（当前在应用层 `metadataMatches`），可再 JOIN 知识库做 scope 过滤。

## 现状风险（与是否切换无关，已存在）

- **硬截断**：每库最多 3000 块且按 `doc_id DESC` 取，**超过 3000 块后旧文档的块永远进不了检索**。
- **静默降级**：embedding 未配置或失败时静默退化为纯关键词，语义召回归零，且失败不可见（`AiKnowledgeRetriever.java:457-459`）。
- **无重排**：只有短语加权 `rerankScore`，没有 cross-encoder 重排。
- **线性开销**：应用层全扫 + 逐块解析，多库查询线性叠加；`queryVector` 每次检索实时调用 embedding 网关且无缓存。
- **劣化规模**：单库约 500～1000 页（≈3000 块）开始出现截断型召回断崖。

## 建议的可观测指标

每库扫描块数与「是否触达 3000 截断」标志、向量覆盖率（non_empty/total）、hybrid 中向量命中占比、空结果率、
检索 p50/p95、每库/每租户块数、embedding 失败次数与耗时、golden set recall@k（纳入 `spec/evals` 与 CI）。

## 验收标准（前置满足后）

- `pg_available_extensions` 出现 `vector` 且 `pg_extension` 登记成功、无残留碰撞；
- `embedding_vec` 非空率 = 存量有 embedding 行的 100%；
- 与旧链路 golden set 对比 recall@k 不降；`EXPLAIN ANALYZE` 确认命中 HNSW 且扫描行数显著下降；
- 回滚开关实测可切回旧链路。

## 待决策项

1. **扩展交付方式**：换镜像重建 `oa-postgres`（有停机窗口、需镜像来源）／现容器加装（不持久）／DBA 预装。
2. **向量维度与模型策略**：维度取值、是否给 `fe_ai_model` 加 `dimension`、换模型时重嵌入还是版本化新列。
3. **列设计**：新增 `embedding_vec` 保留 text（推荐，可回滚）vs 就地类型转换。
4. **索引与过滤参数**：HNSW 的 `m`/`ef_construction`/`ef_search`/iterative scan 取值。
5. **`CREATE EXTENSION` 放哪**：Flyway 迁移内（dev 超管可行）还是 DBA 前置步骤（prod 应用账号可能非超管）。
6. **pg_trgm 半安装态**：本次是否顺手清理/登记（风险高，建议单独方案）。
7. **是否引入重排**：仅 ANN + 现有关键词融合，还是后续评估 cross-encoder rerank。
8. **可观测门槛**：召回率/延迟目标值与是否进 CI 门禁。

## 决策落地记录（2026-12-24）

### 决策项 1「扩展交付方式」——已解决：换镜像重建 `oa-postgres`

- **原阻塞**：`oa-postgres` 用 `postgres:18.6`，`pg_available_extensions` 中 `vector` 为 0 行，扩展不可装。
- **处置**：`D:\dev\oa-docker\docker-compose.yml` 的 `postgres.image` 改为
  `pgvector/pgvector:pg18@sha256:63e9cea029fb69c2afb405eadc3e39e40d0619028d7745d203c04fd3352d3f2d`
  （按摘要固定版本，可复现）；`docker compose up -d postgres` 重建，**复用原数据卷 `pg-data`**，端口/环境变量/健康检查不变。
- **结果**：PostgreSQL 18.7（Debian 18.7-1.pgdg13+5），`pg_available_extensions` 出现 `vector 1.0.0`，`pg_trgm 1.6` 仍可用。
- **数据校验**：5 个库（postgres / oa_e2e_gs01_20261223 / baby_naming / teable / market）的 public 表数与索引数与换镜像前**完全一致**
  （1350/5370、1341/5355、18/54、68/209、8/18）；后端 JDBC 连接已自动恢复（`pg_stat_activity` 23 条连接）。
- **备份与还原验证**：换镜像前做了 `pg_dumpall --globals-only` + 5 个库的 `pg_dump -Fc`，
  落在 `D:\dev\pg-backup\20261224-182604\`；并**在一次性 pgvector 容器里完整还原**，
  还原后各库表数/索引数与源库一致（体积差异来自重建后的空闲空间，属正常）。
- **不可逆点（重要）**：18.6 → 18.7 属同大版本小版本升级，**单向**。一旦以 18.7 启动过，
  数据目录不能再用 `postgres:18.6` 启动；回滚路径只有「用 `D:\dev\pg-backup\20261224-182604\` 还原」。
- **compose 备份**：改前副本 `D:\dev\oa-docker\docker-compose.yml.bak-20261224-182751`。

### 决策项 5「`CREATE EXTENSION` 放哪」——本次不做 ad-hoc 安装

本次**没有**在业务库里手工执行 `CREATE EXTENSION vector`：扩展已可装，但按「Flyway 是唯一 DDL 入口」的约定，
`CREATE EXTENSION IF NOT EXISTS vector` 应随检索底座迁移脚本一起落地，避免库内出现 Flyway 之外的漂移。
注意 `pg_trgm` 处于半安装态（对象在、登记缺），写迁移时须按 pg_opclass 判定用 DO 块，不能直接 `CREATE EXTENSION`。

### 仍未决策

决策项 2、3、4、6、7、8 保持待定；本 ADR 的「验收标准」尚未开始验证（需要真实 embedding 模型，
当前 5 个 `WORKAI_AI_*` 环境变量全空）。
