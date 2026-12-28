-- 20261227-chenweihua STUDIO-AI-08 Studio AI 生成编排 run 记录（studio_ai_generation）
-- 说明：字段按规划文档 §6.3 草案落地（tenant_id 沿用既有 Studio 表口径 varchar(20)）；
--       额外增加 run_id（SSE v2 协议 runId，供 findByRun 查询与租户内幂等关联）。
--       run 记录只存摘要（阶段/模型/token/耗时/修复次数/错误码/差异统计），不落密钥与敏感原文。
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / COMMENT ON 均可重复执行。

CREATE TABLE IF NOT EXISTS studio_ai_generation (
    id                bigserial PRIMARY KEY,
    run_id            varchar(64)  NOT NULL,
    tenant_id         varchar(20)  NOT NULL DEFAULT '000000',
    project_id        bigint,
    page_id           bigint,
    draft_id          bigint,
    session_id        varchar(64),
    workai_run_id     varchar(64),
    user_id           varchar(64)  NOT NULL,
    intent            varchar(32)  NOT NULL,
    status            varchar(24)  NOT NULL DEFAULT 'RUNNING',
    model_key         varchar(128),
    reference_type    varchar(16),
    reference_ref     varchar(512),
    fidelity          jsonb,
    prompt_tokens     integer      NOT NULL DEFAULT 0,
    completion_tokens integer      NOT NULL DEFAULT 0,
    latency_ms        integer      NOT NULL DEFAULT 0,
    repair_count      smallint     NOT NULL DEFAULT 0,
    error_code        varchar(64),
    request_summary   jsonb,
    result_summary    jsonb,
    created_by        varchar(64)  NOT NULL,
    create_time       timestamp    NOT NULL DEFAULT now(),
    update_time       timestamp    NOT NULL DEFAULT now(),
    del_flag          smallint     NOT NULL DEFAULT 0
);

-- 查询路径：按 runId 精确定位（租户内唯一）
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_ai_generation_run
    ON studio_ai_generation (tenant_id, run_id);
-- 查询路径：(tenant_id, project_id, create_time) 列表
CREATE INDEX IF NOT EXISTS idx_studio_ai_generation_project
    ON studio_ai_generation (tenant_id, project_id, create_time DESC);
-- 查询路径：按 draft_id 回溯
CREATE INDEX IF NOT EXISTS idx_studio_ai_generation_draft
    ON studio_ai_generation (draft_id);
-- 查询路径：按状态筛选（RUNNING/FAILED/CANCELLED 运维巡检）
CREATE INDEX IF NOT EXISTS idx_studio_ai_generation_status
    ON studio_ai_generation (status);

COMMENT ON TABLE studio_ai_generation IS 'Studio AI 生成 run 记录：一次生成/修复/多轮调用的运行摘要（阶段/模型/token/耗时/修复次数/错误码）';
COMMENT ON COLUMN studio_ai_generation.run_id IS '运行ID（UUID，SSE v2 runId；租户内唯一）';
COMMENT ON COLUMN studio_ai_generation.draft_id IS '关联 studio_ai_draft.id；取消/超时/失败时为空';
COMMENT ON COLUMN studio_ai_generation.workai_run_id IS '关联 WorkAi run/trace（如有）';
COMMENT ON COLUMN studio_ai_generation.intent IS 'CREATE_PROJECT/CREATE_PAGE/EDIT_PAGE/REPAIR/CLONE_IMAGE/CLONE_URL';
COMMENT ON COLUMN studio_ai_generation.status IS 'RUNNING/SUCCEEDED/FAILED/CANCELLED';
COMMENT ON COLUMN studio_ai_generation.reference_ref IS '受管资产 id 或 URL 摘要（脱敏）';
COMMENT ON COLUMN studio_ai_generation.fidelity IS '视觉保真指标（组件映射/文本/结构/SSIM/收敛轮数）；文本流为 NULL';
COMMENT ON COLUMN studio_ai_generation.request_summary IS '请求摘要（不含密钥/敏感原文）';
COMMENT ON COLUMN studio_ai_generation.result_summary IS '阶段/校验/差异摘要';
