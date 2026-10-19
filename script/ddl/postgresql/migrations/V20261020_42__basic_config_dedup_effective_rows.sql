-- ============================================================================
-- 20261020-chenweihua system_basic_config 脏行停用与同用户重复行收敛
-- 背景：历史缺陷（客户端把 effective_user 传成空串覆盖查找键）导致表中堆积
--   86 行 effective_user='' 的「实时保存配置」垃圾行；用户1亦有 3 行 enabled=1
--   （id 7/85/90）。后果链：save-or-update 的 selectOne 不带 LIMIT，多行命中
--   抛 TooManyResultsException → 保存接口整体 500；get-current 的 LIMIT 1 不带
--   ORDER BY，可能命中空旧行 id=7 → 换电脑/换浏览器读到空配置，表现为
--   「这边改了那边看不到」——写到一行、读到另一行。
-- 影响：仅改状态位 enabled，不删任何数据、可随时回滚恢复：
--   ①无归属（effective_user 空/NULL）的 enabled=1 行全部停用；
--   ②有归属行每个 effective_user 只保留 id 最大的一行，其余旧重复行停用。
-- 口径：所有读写路径（upsert 查找/get-current/get-matched）均以 enabled=1 过滤，
--   停用行自动从配置链路排除；管理页列表仍可见（enabled 列显示停用状态）。
-- 幂等：可重复执行，第二次起匹配 0 行。
-- ============================================================================

-- ① 无归串行：历史洗空 bug 产生的垃圾行，全部停用
UPDATE system_basic_config
SET enabled = 0
WHERE enabled = 1
  AND (effective_user IS NULL OR effective_user = '');

-- ② 有归串行：同一 effective_user 仅保留最新一行（max id），更早重复行停用。
--   单条语句内谓词基于同一数据快照求值，MAX 子查询不会因逐行更新而漂移
UPDATE system_basic_config t
SET enabled = 0
WHERE t.enabled = 1
  AND t.id <> (
      SELECT MAX(s.id)
      FROM system_basic_config s
      WHERE s.enabled = 1
        AND s.effective_user = t.effective_user
  );
