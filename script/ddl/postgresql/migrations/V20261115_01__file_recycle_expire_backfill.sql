-- 20261115-chenweihua：P0-01 回收站生命周期修复
-- 背景：moveToRecycle 历史实现不写 expire_time，存量回收站记录全部为 NULL，
-- 清理任务的 WHERE expire_time < now 永远不命中，磁盘永不回收。
-- 本迁移把存量 NULL 到期时间按「删除时间 + 30 天」回填，与代码侧保留期常量一致。
-- 幂等：仅更新 expire_time IS NULL 的行，重跑结果不变。

UPDATE fe_file_manager_recycle
SET expire_time = recycle_time + INTERVAL '30 days'
WHERE expire_time IS NULL
  AND recycle_time IS NOT NULL;

-- recycle_time 也为 NULL 的极端脏数据：按当前时间兜底，避免继续永不过期
UPDATE fe_file_manager_recycle
SET expire_time = CURRENT_TIMESTAMP + INTERVAL '30 days'
WHERE expire_time IS NULL;