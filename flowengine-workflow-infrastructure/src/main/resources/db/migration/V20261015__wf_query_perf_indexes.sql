-- 20261015-chenweihua 流程模块审计整改：补两条缺失的查询索引
--
-- 背景（审计报告 §4.1 / §4.2）：
--   1. fe_wf_step_sign_user 是流程引擎里增长最快的表（每个节点每个办理人一行，软删除不清理），
--      现有索引里独缺 task_id。审批热路径 TaskExecutionService 每次办件必调 selectByTaskId(taskId)，
--      updateByTaskIdAndUserId 也按 task_id 过滤 —— 每次办件都是全表扫描，
--      且表越大越慢，随运行时间线性放大。
--   2. fe_wf_inst_info 有 starter 索引却没有 status 索引。按状态筛选的统计与监控查询
--      （countByCriteria(status=...)）走全表扫描。
--
-- 索引列的取舍：
--   idx_inst_info_status 用 (status, create_time) 复合而不是单列 status。
--   依据：InstInfoMapper#selectByStatus 的形状是
--       WHERE status = ? AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT ? OFFSET ?
--   等值列在前、排序列在后，该索引可直接供这条查询做「定位 + 有序取数」，
--   同时以 status 前缀覆盖 countByCriteria 的等值统计；单列 status 反而要为排序再排一次。
--
-- 为什么用普通 CREATE INDEX 而不是 CONCURRENTLY：
--   Flyway 在事务里执行迁移，而 PostgreSQL 不允许 CREATE INDEX CONCURRENTLY 出现在事务中，
--   两者只能二选一。本文件走迁移以保证新环境/其他环境自动获得索引（可追溯、可重放）；
--   生产库的人工执行版本用 CONCURRENTLY 避免建索引期间长时间持有写锁，
--   两条语句等价（IF NOT EXISTS 保证重复执行安全）。

CREATE INDEX IF NOT EXISTS idx_sign_task_id
    ON fe_wf_step_sign_user(task_id);

CREATE INDEX IF NOT EXISTS idx_inst_info_status
    ON fe_wf_inst_info(status, create_time);

-- 20261015-chenweihua 自审补充：导出查询（InstInfoMapper#selectForExport）在带
-- 发起人范围时的形状是 starter IN (...) ORDER BY create_time DESC LIMIT ? OFFSET ?。
-- 现有 idx_inst_starter 只有 starter 单列，idx_inst_info_status 的前导列是 status
-- 而导出查询不带 status 条件，两条都用不上排序 —— 只能对命中行全量排序，
-- 深分页随 offset 线性劣化。这里用 (starter, create_time) 让等值列在前、排序列在后，
-- 同时供过滤与有序取数。
CREATE INDEX IF NOT EXISTS idx_inst_info_starter_time
    ON fe_wf_inst_info(starter, create_time);

COMMENT ON INDEX idx_sign_task_id IS
    '审批热路径：按 Flowable task_id 定位待办，20261015 审计整改补建';
COMMENT ON INDEX idx_inst_info_status IS
    '按状态筛选 + 按创建时间排序（统计与监控查询），20261015 审计整改补建';
COMMENT ON INDEX idx_inst_info_starter_time IS
    '导出查询：按发起人范围过滤 + 按创建时间排序，20261015 自审补建';
