-- 20261227-chenweihua STUDIO-AI-10 Studio AI 多轮编辑会话（studio_ai_session）
-- 说明：Q9 结论——WorkAi fe_ai_* 表面向通用对话（agent_id/agent_version_id、user_id bigint），
--       无 pageId/selection/baseRevision/patch 历史字段，且 studio 模块不依赖 workai 模块；
--       故 Studio 自建轻量会话表，仅存会话上下文摘要（选区/最近补丁/历史轮次），租户列口径
--       tenant_id varchar(20) 与 Studio 既有表一致，租户隔离由全局租户插件统一处理。
--       会话表不存密钥与页面完整内容（历史只存指令摘要与补丁结果 id 列表）。
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / COMMENT ON 均可重复执行。

CREATE TABLE IF NOT EXISTS studio_ai_session (
    id                bigserial PRIMARY KEY,
    session_id        varchar(64)  NOT NULL,
    tenant_id         varchar(20)  NOT NULL DEFAULT '000000',
    project_id        bigint,
    page_id           bigint,
    user_id           varchar(64)  NOT NULL,
    title             varchar(200),
    selected_node_ids jsonb,
    selection         jsonb,
    base_revision     integer,
    last_draft_id     bigint,
    last_patch        jsonb,
    history           jsonb,
    turn_count        integer      NOT NULL DEFAULT 0,
    status            varchar(16)  NOT NULL DEFAULT 'ACTIVE',
    last_error_code   varchar(64),
    created_by        varchar(64)  NOT NULL,
    create_time       timestamp    NOT NULL DEFAULT now(),
    update_time       timestamp    NOT NULL DEFAULT now(),
    del_flag          smallint     NOT NULL DEFAULT 0
);

-- 查询路径：按 sessionId 精确定位（租户内唯一）
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_ai_session_sid
    ON studio_ai_session (tenant_id, session_id);
-- 查询路径：(tenant_id, page_id, update_time) 页面会话列表
CREATE INDEX IF NOT EXISTS idx_studio_ai_session_page
    ON studio_ai_session (tenant_id, page_id, update_time DESC);
-- 查询路径：(tenant_id, user_id, update_time) 用户会话列表
CREATE INDEX IF NOT EXISTS idx_studio_ai_session_user
    ON studio_ai_session (tenant_id, user_id, update_time DESC);

COMMENT ON TABLE studio_ai_session IS 'Studio AI 多轮编辑会话：按元素 id 多轮 Patch 的会话上下文（选区/最近补丁/历史轮次/最近草稿），不存密钥与页面完整内容';
COMMENT ON COLUMN studio_ai_session.session_id IS '会话ID（客户端提供或服务端生成；租户内唯一）';
COMMENT ON COLUMN studio_ai_session.page_id IS '绑定的目标页面ID（会话内多轮编辑须为同一页面）';
COMMENT ON COLUMN studio_ai_session.selected_node_ids IS '最近一次选中的节点 id 列表（jsonb 字符串数组）';
COMMENT ON COLUMN studio_ai_session.selection IS '最近一次选区上下文（白名单字段：nodeIds/bounds/left/top/width/height）';
COMMENT ON COLUMN studio_ai_session.base_revision IS '最近一次成功生成补丁草稿时的页面 revision';
COMMENT ON COLUMN studio_ai_session.last_draft_id IS '最近一次成功生成的 studio_ai_draft.id（冲突/失败不覆盖）';
COMMENT ON COLUMN studio_ai_session.last_patch IS '最近一次补丁摘要（ops/变更 id 列表/added/updated/removed）';
COMMENT ON COLUMN studio_ai_session.history IS '多轮历史轮次（jsonb 数组，最多保留最近 20 轮；仅指令摘要与补丁结果 id 列表）';
COMMENT ON COLUMN studio_ai_session.turn_count IS '累计成功轮次计数（reset 后归零）';
COMMENT ON COLUMN studio_ai_session.status IS '会话状态：ACTIVE';
COMMENT ON COLUMN studio_ai_session.last_error_code IS '最近一次失败错误码（REVISION_CONFLICT 等；成功或 reset 后清空）';
