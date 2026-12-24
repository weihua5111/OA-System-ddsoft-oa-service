-- D8-03-01 问答治理：AI 回答草稿标识、重复检测与悬赏单次结算
CREATE TABLE IF NOT EXISTS sys_d8_qa_governance (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    question_id bigint NOT NULL,
    answer_id bigint,
    action varchar(32) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    bounty_points int NOT NULL DEFAULT 0,
    ai_generated boolean NOT NULL DEFAULT false,
    ai_label varchar(64),
    duplicate_score numeric(4,3) NOT NULL DEFAULT 0,
    content text,
    request_key varchar(128),
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_qa_req
    ON sys_d8_qa_governance(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_qa_settle
    ON sys_d8_qa_governance(tenant_id, question_id) WHERE status = 'SETTLED';
CREATE INDEX IF NOT EXISTS idx_d8_qa_question
    ON sys_d8_qa_governance(tenant_id, question_id, status, created_at DESC);
