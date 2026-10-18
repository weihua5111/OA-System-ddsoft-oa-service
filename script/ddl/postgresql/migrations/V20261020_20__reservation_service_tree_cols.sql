-- 20261009-chenweihua：服务树（审计 P2-6）
-- fe_rsv_service 此前既无 parent_id 也无 category_path，服务只能平铺，
-- 后台无法把「体检 → 入职体检 / 年度体检」做成两级，前台也只能按场景横向分组。
--
-- 两个列各自的分工：
--   parent_id      —— 树的边，回答「父是谁」，用于逐级展开与改挂。
--   category_path  —— 冗余的祖先链，回答「祖先有谁」，用于一次前缀查完整棵子树。
-- 只加 parent_id 不加 category_path 也能工作，但查子树就得递归自连接，
-- 服务列表是每次进广场都要读的高频查询，用一列冗余换掉递归更划算。
--
-- 路径格式：'/1/12/120/'（首尾都带斜杠，段是 id）。
-- 用 id 而不是名称拼：名称会被运营改，一改存量行路径全错；id 不变，路径天然稳定。
-- 首尾都带斜杠是为了让前缀查询能直接 like '/1/12/%'——
-- 若写成 '1/12'，查 '/1' 会把 '/12' 也匹配进来（'12' 以 '1' 开头）。

ALTER TABLE fe_rsv_service ADD COLUMN IF NOT EXISTS parent_id bigint NOT NULL DEFAULT 0;
ALTER TABLE fe_rsv_service ADD COLUMN IF NOT EXISTS category_path varchar(500);

COMMENT ON COLUMN fe_rsv_service.parent_id IS '父服务ID，0 表示顶级服务';
COMMENT ON COLUMN fe_rsv_service.category_path IS '分类路径，形如 /1/12/，前缀匹配可一次查出整棵子树';

-- 逐级展开（listByParentId）与删除前查子节点（existsChild）都走 parent_id 等值过滤，
-- 服务量虽小，但没有这个索引时每次展开都要全表扫。
CREATE INDEX IF NOT EXISTS idx_rsv_service_parent ON fe_rsv_service (parent_id);

-- 前缀查子树（listByCategoryPrefix）走 category_path 右模糊。
-- 用 varchar_pattern_ops：默认 btree 索引在库的非 C 排序规则下无法用于 LIKE 前缀匹配，
-- 建了也用不上，这个算子族才是 LIKE 'xxx%' 能走索引的前提。
CREATE INDEX IF NOT EXISTS idx_rsv_service_category ON fe_rsv_service (category_path varchar_pattern_ops);

-- 存量数据回填：此前所有服务都是平铺的顶级服务，路径只有自身一段。
-- 放在这里而不是留给应用启动时补，是为了让 DDL 自己就完整——
-- 后端依赖这次迁移，但不能反过来要求「应用必须先启动一次」。
UPDATE fe_rsv_service
SET category_path = '/' || id || '/'
WHERE category_path IS NULL OR category_path = '';
