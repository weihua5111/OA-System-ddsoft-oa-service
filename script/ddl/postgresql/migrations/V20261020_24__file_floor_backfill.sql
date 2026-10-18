-- 20261005-陈伟华-A-3：修复 fe_file_manager 的 file_floor / file_parent_path 派生字段
--
-- 背景：
--   file_floor / file_parent_path 均可由 file_parent_id 链推导，但历史写入点一律取
--   「parentId == null ? 0 : 1」，任意深度的子节点都被记成第 1 层；
--   file_parent_path 则从未写入（填充率 0）。由此 FeFileAuthService 的父目录权限
--   递归在第 2 层即终止，三层以上父目录授权从未真正生效。
--
-- 口径（与 FileOperationHelper.resolvePlacement 一致）：
--   file_floor       根目录为 0，子节点 = 父层级 + 1
--   file_parent_path 父节点的完整路径（不含自身文件名），根目录为 '/'
--
-- 幂等：可重复执行，每次都从 file_parent_id 链重新推导，不依赖上一次结果。
-- 环保护：递归 CTE 加深度上限，file_parent_id 成环的行不会被更新。

BEGIN;

-- ---------------------------------------------------------------------
-- 1. file_floor 回填
-- 从根节点（file_parent_id IS NULL）出发按父链下钻，逐层 +1
-- ---------------------------------------------------------------------
WITH RECURSIVE tree AS (
    -- 锚点：没有有效父节点的行。file_parent_id 指向不存在/已删除节点的脏数据同样归入锚点，
    -- 否则这类行会既展开不了、也回填不到，保持 NULL 会让排序与递归继续失真。
    -- 注意：不能用「未被任何人引用」做锚点——根节点必然被其子节点引用，那样会漏掉整棵树。
    SELECT m.id,
           m.file_parent_id,
           0 AS depth
    FROM fe_file_manager m
    WHERE m.del_flag = '0'
      AND NOT EXISTS (SELECT 1 FROM fe_file_manager p
                      WHERE p.id = m.file_parent_id AND p.del_flag = '0')

    UNION ALL

    SELECT c.id,
           c.file_parent_id,
           t.depth + 1
    FROM fe_file_manager c
    JOIN tree t ON c.file_parent_id = t.id
    WHERE c.del_flag = '0'
      AND t.depth < 64   -- 环保护：超过 64 层即停止展开
)
UPDATE fe_file_manager m
SET file_floor = t.depth
FROM tree t
WHERE m.id = t.id
  AND m.file_floor IS DISTINCT FROM t.depth;

-- ---------------------------------------------------------------------
-- 2. file_parent_path 回填
-- 自底向上拼接：先算每个节点的完整路径，再取父节点的路径作为本节点的 file_parent_path。
-- 用 file_name 递归拼接，字符串长度随深度线性增长，无需重复查询。
-- ---------------------------------------------------------------------
WITH RECURSIVE chain AS (
    -- 锚点与file_floor 回填保持同一口径，两次推导结果必须一致
    SELECT m.id,
           m.file_parent_id,
           '/' || m.file_name AS full_path,
           0 AS depth
    FROM fe_file_manager m
    WHERE m.del_flag = '0'
      AND NOT EXISTS (SELECT 1 FROM fe_file_manager p
                      WHERE p.id = m.file_parent_id AND p.del_flag = '0')

    UNION ALL

    SELECT c.id,
           c.file_parent_id,
           t.full_path || '/' || c.file_name,
           t.depth + 1
    FROM fe_file_manager c
    JOIN chain t ON c.file_parent_id = t.id
    WHERE c.del_flag = '0'
      AND t.depth < 64
)
-- 父节点的完整路径 = 本节点完整路径去掉最后一段「/名称」
UPDATE fe_file_manager m
SET file_parent_path = CASE
        WHEN t.file_parent_id IS NULL THEN '/'
        ELSE regexp_replace(t.full_path, '/[^/]*$', '')
    END
FROM chain t
WHERE m.id = t.id
  AND m.file_parent_path IS DISTINCT FROM (
        CASE
            WHEN t.file_parent_id IS NULL THEN '/'
            ELSE regexp_replace(t.full_path, '/[^/]*$', '')
        END);

COMMIT;

-- ---------------------------------------------------------------------
-- 3. 校验（修复后应满足：层级分布 0/1/2/3 对应真实深度，parent_path 无 NULL）
-- ---------------------------------------------------------------------
-- SELECT file_floor, count(*) FROM fe_file_manager WHERE del_flag='0' GROUP BY file_floor ORDER BY file_floor;
-- SELECT count(*) AS parent_path_null FROM fe_file_manager WHERE del_flag='0' AND (file_parent_path IS NULL OR file_parent_path = '');
-- SELECT id, file_name, file_parent_id, file_floor, file_parent_path FROM fe_file_manager
--  WHERE id IN (91,92,93,94,95) ORDER BY id;