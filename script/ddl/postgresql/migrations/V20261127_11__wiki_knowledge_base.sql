-- 20261127-chenweihua 企业百科重构：fe_wiki_ 表族（空间 → 目录树 → 文档 三层模型）
-- 【为什么另起 fe_ 前缀】旧的 market_wiki_entry 是集市模块的单表词条，无空间/目录/版本/权限概念，
--   与本次「企业百科」不是同一模型，故整族重建并另行下线旧表（见 V20261127_12）。
--
-- 约定（与 qa_ 表族 V20261126_01 对齐）：
--   · 主键 bigint 雪花，审计列 create_by/create_time/update_by/update_time；
--   · 逻辑删除统一 del_flag char(1) '0' 存在 / '1' 删除；
--   · 多租户列 tenant_id 默认 '000000'（租户拦截器要求）；
--   · 计数字段（阅读/点赞/收藏）原子自增，不做外部维护；
--   · 「文章数」不做冗余列：空间/目录上的数量由聚合查询实时算出，避免发布/撤回/移动分类后漂移。
--
-- pg_trgm 容错（照 V20261126_01 先例）：dev 库为 Navicat 导出还原库，pg_trgm 的函数/操作符类
-- 以裸对象存在但 pg_extension 未登记，直接 CREATE EXTENSION IF NOT EXISTS 会报
-- "function set_limit already exists"。故 DO 块容错安装；trgm 索引按 gin_trgm_ops 是否可用判定。
DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pg_trgm;
EXCEPTION WHEN OTHERS THEN
    RAISE NOTICE 'pg_trgm 扩展登记失败（%），若 gin_trgm_ops 已存在则索引照建', SQLERRM;
END
$$;

-- ------------------------- 空间（知识库） -------------------------
CREATE TABLE IF NOT EXISTS fe_wiki_space (
  id bigint PRIMARY KEY,
  name varchar(50) NOT NULL,
  description varchar(500) NOT NULL DEFAULT '',
  icon varchar(100) NOT NULL DEFAULT '',
  sort int NOT NULL DEFAULT 0,
  status char(1) NOT NULL DEFAULT '0',
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
COMMENT ON TABLE fe_wiki_space IS '企业百科-空间';
COMMENT ON COLUMN fe_wiki_space.status IS '状态：0 正常 / 1 停用（停用后列表不可见，文章保留）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_wiki_space_name ON fe_wiki_space(name) WHERE del_flag = '0';

-- ------------------------- 目录（空间内多级树） -------------------------
CREATE TABLE IF NOT EXISTS fe_wiki_category (
  id bigint PRIMARY KEY,
  space_id bigint NOT NULL,
  parent_id bigint NOT NULL DEFAULT 0,
  name varchar(50) NOT NULL,
  sort int NOT NULL DEFAULT 0,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
COMMENT ON TABLE fe_wiki_category IS '企业百科-空间目录（parent_id=0 为一级目录）';
CREATE INDEX IF NOT EXISTS idx_fe_wiki_category_space ON fe_wiki_category(space_id) WHERE del_flag = '0';
-- 同一父节点下不允许重名（不同父节点可以重名，如两个部门下都有「制度」）
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_wiki_category_name
  ON fe_wiki_category(space_id, parent_id, name) WHERE del_flag = '0';

-- ------------------------- 文档 -------------------------
CREATE TABLE IF NOT EXISTS fe_wiki_article (
  id bigint PRIMARY KEY,
  space_id bigint NOT NULL,
  category_id bigint NOT NULL,
  title varchar(200) NOT NULL,
  summary varchar(500) NOT NULL DEFAULT '',
  content text NOT NULL DEFAULT '',
  content_text text NOT NULL DEFAULT '',
  tags text NOT NULL DEFAULT '[]',
  status varchar(20) NOT NULL DEFAULT 'draft',
  top_flag char(1) NOT NULL DEFAULT '0',
  essence_flag char(1) NOT NULL DEFAULT '0',
  version int NOT NULL DEFAULT 1,
  read_count int NOT NULL DEFAULT 0,
  like_count int NOT NULL DEFAULT 0,
  favorite_count int NOT NULL DEFAULT 0,
  author_id bigint NOT NULL,
  publish_time timestamp,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
COMMENT ON TABLE fe_wiki_article IS '企业百科-文档';
COMMENT ON COLUMN fe_wiki_article.status IS '状态：draft 草稿 / published 已发布 / archived 已归档';
COMMENT ON COLUMN fe_wiki_article.content IS '富文本 HTML 原文（入站已按白名单清洗）';
COMMENT ON COLUMN fe_wiki_article.content_text IS '去标签纯文本，供 ILIKE / pg_trgm 检索';
COMMENT ON COLUMN fe_wiki_article.tags IS '标签 JSON 数组字符串，如 ["报销","流程"]';
CREATE INDEX IF NOT EXISTS idx_fe_wiki_article_cate ON fe_wiki_article(space_id, category_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_wiki_article_author ON fe_wiki_article(author_id) WHERE del_flag = '0';
-- 空间首页/目录页的主排序：置顶优先 + 发布时间倒序
CREATE INDEX IF NOT EXISTS idx_fe_wiki_article_time
  ON fe_wiki_article(space_id, status, publish_time DESC) WHERE del_flag = '0';
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_opclass WHERE opcname = 'gin_trgm_ops') THEN
        CREATE INDEX IF NOT EXISTS idx_fe_wiki_article_title_trgm ON fe_wiki_article USING gin (title gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_fe_wiki_article_text_trgm ON fe_wiki_article USING gin (content_text gin_trgm_ops);
    ELSE
        RAISE NOTICE 'gin_trgm_ops 不可用，跳过 fe_wiki_article trgm 索引（检索退化为 ILIKE）';
    END IF;
END
$$;

-- ------------------------- 版本快照 -------------------------
CREATE TABLE IF NOT EXISTS fe_wiki_version (
  id bigint PRIMARY KEY,
  article_id bigint NOT NULL,
  version_no int NOT NULL,
  title varchar(200) NOT NULL,
  summary varchar(500) NOT NULL DEFAULT '',
  content text NOT NULL DEFAULT '',
  change_note varchar(200) NOT NULL DEFAULT '',
  editor_id bigint NOT NULL,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
COMMENT ON TABLE fe_wiki_version IS '企业百科-文档版本快照（每次发布/线上编辑落一条）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_wiki_version
  ON fe_wiki_version(article_id, version_no) WHERE del_flag = '0';

-- ------------------------- 收藏 / 点赞（局部唯一，软删后可再收藏） -------------------------
CREATE TABLE IF NOT EXISTS fe_wiki_favorite (
  id bigint PRIMARY KEY,
  user_id bigint NOT NULL,
  article_id bigint NOT NULL,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_wiki_favorite
  ON fe_wiki_favorite(user_id, article_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS fe_wiki_like (
  id bigint PRIMARY KEY,
  user_id bigint NOT NULL,
  article_id bigint NOT NULL,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_wiki_like
  ON fe_wiki_like(user_id, article_id) WHERE del_flag = '0';

-- ============================================================================
-- 种子数据（全部幂等）
-- ============================================================================

-- 默认空间与默认目录：开箱即可写第一篇文档，不出现「没有空间可用」的空转状态
INSERT INTO fe_wiki_space(id, name, description, icon, sort, status, create_time)
SELECT v.id, v.name, v.description, v.icon, v.sort, '0', now()
FROM (VALUES
        (1991000000000000001::bigint, '帮助中心', '产品使用说明、常见问题与操作手册', 'i-ant-design-question-circle-outlined', 1),
        (1991000000000000002::bigint, '公司制度', '行政、人事、财务等内部制度与流程', 'i-ant-design-solution-outlined', 2)
     ) AS v(id, name, description, icon, sort)
WHERE NOT EXISTS (SELECT 1 FROM fe_wiki_space s WHERE s.name = v.name AND s.del_flag = '0');

INSERT INTO fe_wiki_category(id, space_id, parent_id, name, sort, create_time)
SELECT v.id, v.space_id, 0, v.name, 1, now()
FROM (VALUES
        (1991000000000000101::bigint, 1991000000000000001::bigint, '默认目录'),
        (1991000000000000102::bigint, 1991000000000000002::bigint, '默认目录')
     ) AS v(id, space_id, name)
WHERE NOT EXISTS (
    SELECT 1 FROM fe_wiki_category c
    WHERE c.space_id = v.space_id AND c.parent_id = 0 AND c.name = v.name AND c.del_flag = '0'
);

-- ----------------------------------------------------------------------------
-- 百科治理权限点（wiki:article:edit=9984、wiki:category:edit=9985 已由
-- V20261020_38 种下，此处只补「治理」一码：置顶/精华/归档）。
-- menu_id 取 1991000000000000201 段（answer 用 19900000000000001xx，本段独立不冲突）；
-- perms 逐字等于 WikiArticleController 的 @SaCheckPermission。
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1991000000000000201, '百科-内容治理', 0, '', NULL, '1', '0', 'F', '0', '0',
       'wiki:admin:edit', '#', 1, NOW(), 'Wiki 置顶/精华/归档（写文章用 wiki:article:edit）', 1, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'wiki:admin:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 1991000000000000201);

-- 写文档权限默认发放给全部启用角色：百科属全员贡献型知识工具，
-- 开箱即可写；需要「编辑审核制」时在「系统管理-角色管理」里逐角色收回即可。
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.status = '0'
  AND r.del_flag = '0'
  AND m.status = '0'
  AND m.del_flag = '0'
  AND m.perms = 'wiki:article:edit'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu rm
      WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- 治理与空间/目录维护只给超级管理员（role_id=1）；其余角色按需在角色管理里勾选
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.perms IN ('wiki:admin:edit', 'wiki:category:edit')
  AND m.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu rm
      WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id
  );
