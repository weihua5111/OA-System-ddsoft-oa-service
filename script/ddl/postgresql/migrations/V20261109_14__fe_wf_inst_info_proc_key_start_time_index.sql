-- 20261109-chenweihua 应用配置-业务表格查询性能索引
--
-- 背景：
--   应用配置「预览业务表格」按流程实例分页（AppBusinessQueryService#queryPage），
--   核心查询形状为：
--       WHERE i.proc_key = :procKey AND COALESCE(i.del_flag, 0) = 0
--       ORDER BY i.start_time DESC NULLS LAST, i.id DESC
--       LIMIT :limit OFFSET :offset
--   命中行还要按步骤条再过滤 current_step_id / status。
--
--   库中原有 idx_inst_proc_key 只有 proc_key 单列：能定位到本流程的全部实例，
--   但排序列 start_time / id 用不上，命中行仍要整段排序后取前 N 行，
--   流程实例越多排序成本越高（深分页尤其明显）。
--   本索引把等值列 proc_key 放前、排序列按查询里完全一致的顺序与方向放后，
--   使「定位 + 有序取数 + LIMIT」可以直接沿索引扫描，不再单独排序。
--
-- 方向与 NULL 位置的细节（容易被忽略，写错就完全用不上）：
--   1. 查询是 start_time DESC NULLS LAST；PostgreSQL 的 DESC 默认 NULLS FIRST，
--      因此索引里必须显式写 DESC NULLS LAST，否则排序方向不匹配，索引用不上。
--   2. 第二排序列 id DESC 也要显式声明，才能让索引顺序完整覆盖 ORDER BY。
--
-- 影响面：
--   CREATE INDEX IF NOT EXISTS，可重复执行。首次执行会在建索引期间持 SHARE 锁阻塞该表写入；
--   生产库表较大时，可先手工执行同等的 CREATE INDEX CONCURRENTLY（语句完全相同，仅多 CONCURRENTLY），
--   之后本迁移再跑会因索引已存在而变成 no-op。

CREATE INDEX IF NOT EXISTS idx_inst_info_proc_key_start_time
    ON fe_wf_inst_info(proc_key, start_time DESC NULLS LAST, id DESC);

COMMENT ON INDEX idx_inst_info_proc_key_start_time IS
    '业务表格/流程实例列表：按 proc_key 定位并直接按 start_time DESC NULLS LAST, id DESC 有序取数，避免整段排序';
