-- 20261126-chenweihua 问答系统重构：qa_ 表族（设计书 20261126-问答系统重构设计说明书.md §3）
-- pg_trgm 容错（照 V20261115_04 先例）：dev 库为 Navicat 导出还原库，pg_trgm 的
-- 函数/操作符类以裸对象存在但 pg_extension 未登记，直接 CREATE EXTENSION IF NOT EXISTS
-- 会报 "function set_limit already exists"。故 DO 块容错安装；trgm 索引按
-- gin_trgm_ops 操作符类是否可用判定（本库裸对象可用，索引照建）。
DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pg_trgm;
EXCEPTION WHEN OTHERS THEN
    RAISE NOTICE 'pg_trgm 扩展登记失败（%），若 gin_trgm_ops 已存在则索引照建', SQLERRM;
END
$$;

CREATE TABLE IF NOT EXISTS qa_category (
  id bigint PRIMARY KEY,
  name varchar(50) NOT NULL,
  sort int NOT NULL DEFAULT 0,
  status char(1) NOT NULL DEFAULT '0',
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
COMMENT ON TABLE qa_category IS '问答分类';

CREATE TABLE IF NOT EXISTS qa_tag (
  id bigint PRIMARY KEY,
  name varchar(20) NOT NULL,
  use_count int NOT NULL DEFAULT 0,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_qa_tag_name ON qa_tag(name) WHERE del_flag='0';

CREATE TABLE IF NOT EXISTS qa_question (
  id bigint PRIMARY KEY,
  title varchar(200) NOT NULL,
  content text NOT NULL,
  content_text text NOT NULL DEFAULT '',
  category_id bigint NOT NULL,
  author_id bigint NOT NULL,
  status varchar(10) NOT NULL DEFAULT 'open',
  view_count int NOT NULL DEFAULT 0,
  answer_count int NOT NULL DEFAULT 0,
  like_count int NOT NULL DEFAULT 0,
  collect_count int NOT NULL DEFAULT 0,
  bounty_points int NOT NULL DEFAULT 0,
  bounty_status varchar(10) NOT NULL DEFAULT 'none',
  bounty_deadline timestamp,
  accepted_answer_id bigint,
  is_top char(1) NOT NULL DEFAULT '0',
  attachments text NOT NULL DEFAULT '[]',
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE INDEX IF NOT EXISTS idx_qa_question_status_time ON qa_question(status, create_time DESC) WHERE del_flag='0';
CREATE INDEX IF NOT EXISTS idx_qa_question_category ON qa_question(category_id) WHERE del_flag='0';
CREATE INDEX IF NOT EXISTS idx_qa_question_author ON qa_question(author_id) WHERE del_flag='0';
CREATE INDEX IF NOT EXISTS idx_qa_question_bounty ON qa_question(bounty_status, bounty_deadline) WHERE del_flag='0';
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_opclass WHERE opcname = 'gin_trgm_ops') THEN
        CREATE INDEX IF NOT EXISTS idx_qa_question_title_trgm ON qa_question USING gin (title gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_qa_question_text_trgm ON qa_question USING gin (content_text gin_trgm_ops);
    ELSE
        RAISE NOTICE 'gin_trgm_ops 不可用，跳过 qa_question trgm 索引（检索退化为 ILIKE）';
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS qa_question_tag (
  id bigint PRIMARY KEY,
  question_id bigint NOT NULL,
  tag_id bigint NOT NULL,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_qa_question_tag ON qa_question_tag(question_id, tag_id) WHERE del_flag='0';

CREATE TABLE IF NOT EXISTS qa_answer (
  id bigint PRIMARY KEY,
  question_id bigint NOT NULL,
  content text NOT NULL,
  content_text text NOT NULL DEFAULT '',
  author_id bigint NOT NULL,
  like_count int NOT NULL DEFAULT 0,
  is_accepted char(1) NOT NULL DEFAULT '0',
  attachments text NOT NULL DEFAULT '[]',
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE INDEX IF NOT EXISTS idx_qa_answer_question ON qa_answer(question_id, create_time) WHERE del_flag='0';

CREATE TABLE IF NOT EXISTS qa_comment (
  id bigint PRIMARY KEY,
  target_type varchar(10) NOT NULL,
  target_id bigint NOT NULL,
  content varchar(1000) NOT NULL,
  author_id bigint NOT NULL,
  reply_to_id bigint,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE INDEX IF NOT EXISTS idx_qa_comment_target ON qa_comment(target_type, target_id, create_time) WHERE del_flag='0';

CREATE TABLE IF NOT EXISTS qa_like (
  id bigint PRIMARY KEY,
  user_id bigint NOT NULL,
  target_type varchar(10) NOT NULL,
  target_id bigint NOT NULL,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_qa_like ON qa_like(user_id, target_type, target_id) WHERE del_flag='0';

CREATE TABLE IF NOT EXISTS qa_collect (
  id bigint PRIMARY KEY,
  user_id bigint NOT NULL,
  question_id bigint NOT NULL,
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_qa_collect ON qa_collect(user_id, question_id) WHERE del_flag='0';

CREATE TABLE IF NOT EXISTS qa_invite (
  id bigint PRIMARY KEY,
  question_id bigint NOT NULL,
  inviter_id bigint NOT NULL,
  invitee_id bigint NOT NULL,
  status varchar(10) NOT NULL DEFAULT 'pending',
  tenant_id varchar(20) NOT NULL DEFAULT '000000',
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_qa_invite ON qa_invite(question_id, invitee_id) WHERE del_flag='0';
CREATE INDEX IF NOT EXISTS idx_qa_invite_invitee ON qa_invite(invitee_id, status) WHERE del_flag='0';

-- 种子分类（幂等）
INSERT INTO qa_category(id, name, sort, status, create_time)
SELECT v.id, v.name, v.sort, '0', now()
FROM (VALUES (1990000000000000001::bigint,'行政人事',1),(1990000000000000002::bigint,'财务报销',2),
             (1990000000000000003::bigint,'IT支持',3),(1990000000000000004::bigint,'业务流程',4),
             (1990000000000000005::bigint,'其他',5)) AS v(id,name,sort)
WHERE NOT EXISTS (SELECT 1 FROM qa_category c WHERE c.name = v.name AND c.del_flag='0');

-- ----------------------------------------------------------------------------
-- 20261126-chenweihua 问答菜单种子（照 V20261117_02__hr_core_menu.sql /
-- V20261116_34__ct_seed.sql 形态：WHERE NOT EXISTS by perms 幂等；
-- menu_id 19900000000000001xx 段固定值，实测活库该段空闲；
-- 不含 BEGIN/COMMIT——由 Flyway/验证脚本外层事务包裹）
-- 页面：问答（path=answer，component=_business/answer/index，对应前端
--   src/views/_business/answer/index.vue）；问答管理（path=answer_admin，
--   component=_business/answer/admin，对应 Task 18 admin.vue）。
-- perms 逐字等于后续 Controller @SaCheckPermission 字符串：
--   answer:question:list / answer:question:publish / answer:answer:publish /
--   answer:admin:list / answer:admin:edit
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1990000000000000101, '问答', 0, 'answer', '_business/answer/index', '1', '0', 'C', '0', '0', 'answer:question:list', '#', 1, NOW(), '问答系统重构（20261126 设计书）', 95, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'answer:question:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1990000000000000102, '问答管理', 0, 'answer_admin', '_business/answer/admin', '1', '0', 'C', '0', '0', 'answer:admin:list', '#', 1, NOW(), '问答系统重构（20261126 设计书）', 96, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'answer:admin:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1990000000000000111, '问答-提问发布', 1990000000000000101, '', NULL, '1', '0', 'F', '0', '0', 'answer:question:publish', '#', 1, NOW(), '问答权限点（提问/编辑/关闭自己的问题）', 1, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'answer:question:publish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1990000000000000112, '问答-回答发布', 1990000000000000101, '', NULL, '1', '0', 'F', '0', '0', 'answer:answer:publish', '#', 1, NOW(), '问答权限点（回答/评论/点赞/收藏/邀请）', 2, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'answer:answer:publish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1990000000000000113, '问答-管理编辑', 1990000000000000102, '', NULL, '1', '0', 'F', '0', '0', 'answer:admin:edit', '#', 1, NOW(), '问答权限点（分类/标签/问题治理）', 1, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'answer:admin:edit');

-- 超级管理员 role_id=1 绑定本批（照 V20261117_02 形态，若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (1990000000000000101, 1990000000000000102, 1990000000000000111, 1990000000000000112, 1990000000000000113)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);