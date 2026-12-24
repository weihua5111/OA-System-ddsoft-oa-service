-- D8-04-01 考试治理：AI 辅助阅卷、人工复核发布与防作弊留痕
CREATE TABLE IF NOT EXISTS sys_d8_exam_governance (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    exam_id bigint NOT NULL,
    paper_id bigint,
    answer_sheet_id bigint,
    candidate_id bigint,
    action varchar(32) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    ai_score numeric(6,2),
    human_score numeric(6,2),
    score_delta numeric(6,2),
    anti_cheat_flag boolean NOT NULL DEFAULT false,
    reason varchar(500),
    request_key varchar(128),
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_exam_req
    ON sys_d8_exam_governance(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_exam_publish
    ON sys_d8_exam_governance(tenant_id, answer_sheet_id) WHERE status = 'PUBLISHED';
CREATE INDEX IF NOT EXISTS idx_d8_exam_sheet
    ON sys_d8_exam_governance(tenant_id, exam_id, answer_sheet_id, status, created_at DESC);
