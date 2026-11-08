-- ============================================================================
-- 20261107-chenweihua：OKR 目标协作人 + 目标回复
--
-- 背景：
--   「目标协作人」（多人协同、协作人可查看目标）与「目标回复」（内容/附件/完成情况/
--   相关目标，类似评论）在现有 OKR 表结构中完全不存在：
--   fe_okr_objective 只有 owner_id 单一负责人，10 张 fe_okr_* 表无回复实体。
--   本轮按用户确认做全栈落地，故新增两张独立关联表。
--
-- 设计取舍：
--   1. 协作人用独立关联表而不是给 fe_okr_objective 加 CSV 列：
--      协作人需要按 user_id 反查「我参与了哪些目标」（列表/树可见性），CSV 无法走索引；
--   2. 回复附件存 attach_json 文本列而不是建附件表：
--      OKR 域没有附件实体，任务附件表（fe_oa_task_attachment）属任务域，跨域写违反规范 §5.4；
--      回复附件不可变、无按附件反查需求，单 JSON 列最简且不引入新表；
--   3. 两张表都沿用 del_flag 逻辑删除，协作人唯一索引带 del_flag 条件，移除后可重新添加。
--
-- 约定（与 V20261010_01__okr_schema.sql 同风格）：
--   id 用雪花 bigint；主键约束显式命名；索引 IF NOT EXISTS 幂等；表和关键列带 COMMENT。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 目标协作人
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_okr_objective_collaborator (
    id           bigint      NOT NULL,
    objective_id bigint      NOT NULL,
    user_id      bigint      NOT NULL,
    del_flag     char(1)     NOT NULL DEFAULT '0',
    tenant_id    varchar(20) NOT NULL DEFAULT '000000',
    version      integer     NOT NULL DEFAULT 0,
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_fe_okr_objective_collaborator PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_objective_collaborator IS 'OKR 目标协作人（协作人可查看该目标）';
COMMENT ON COLUMN fe_okr_objective_collaborator.objective_id IS '目标 id，对齐 fe_okr_objective.id';
COMMENT ON COLUMN fe_okr_objective_collaborator.user_id IS '协作人用户 id，对齐 sys_user.user_id';

-- 目标 → 协作人（详情页/列表批量回填协作人名单）
CREATE INDEX IF NOT EXISTS idx_okr_collab_obj ON fe_okr_objective_collaborator (objective_id);
-- 用户 → 目标（数据权限收窄：我的协作目标集合）
CREATE INDEX IF NOT EXISTS idx_okr_collab_user ON fe_okr_objective_collaborator (user_id);
-- 同一目标同一用户不重复；del_flag 参与条件保证移除后可重新添加
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_collab_obj_user
    ON fe_okr_objective_collaborator (objective_id, user_id) WHERE del_flag = '0';

-- ----------------------------------------------------------------------------
-- 目标回复
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_okr_objective_reply (
    id                   bigint      NOT NULL,
    objective_id         bigint      NOT NULL,
    content              text        NOT NULL,
    attach_json          text,
    complete_status      varchar(32) NOT NULL DEFAULT 'not_started',
    related_objective_id bigint,
    del_flag             char(1)     NOT NULL DEFAULT '0',
    tenant_id            varchar(20) NOT NULL DEFAULT '000000',
    version              integer     NOT NULL DEFAULT 0,
    create_by            bigint,
    create_time          timestamp,
    update_by            bigint,
    update_time          timestamp,
    CONSTRAINT pk_fe_okr_objective_reply PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_objective_reply IS 'OKR 目标回复（内容/附件/完成情况/相关目标）';
COMMENT ON COLUMN fe_okr_objective_reply.attach_json IS '附件 JSON 数组：[{"name":"文件名","url":"访问路径"}]';
COMMENT ON COLUMN fe_okr_objective_reply.complete_status IS 'not_started 未开始 / in_progress 进行中 / overdue 已超时 / completed 已完成';
COMMENT ON COLUMN fe_okr_objective_reply.related_objective_id IS '相关目标 id，可空，对齐 fe_okr_objective.id';

-- 某目标的回复列表（按时间倒序分页/全量）
CREATE INDEX IF NOT EXISTS idx_okr_reply_obj ON fe_okr_objective_reply (objective_id, create_time);
-- 按相关目标反查（后续统计/跳转用）
CREATE INDEX IF NOT EXISTS idx_okr_reply_related ON fe_okr_objective_reply (related_objective_id);

COMMIT;
