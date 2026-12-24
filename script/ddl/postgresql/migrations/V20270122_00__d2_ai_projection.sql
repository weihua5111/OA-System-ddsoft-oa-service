-- D2 真双轨 AI 侧投影：幂等键、业务对象引用与审计摘要；业务状态一律由既有领域服务承载
CREATE TABLE IF NOT EXISTS sys_d2_ai_projection (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    actor_id bigint NOT NULL,
    action varchar(64) NOT NULL,
    biz_ref varchar(128),
    status varchar(24) NOT NULL DEFAULT 'APPLIED',
    payload_json text NOT NULL DEFAULT '{}',
    request_key varchar(128),
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d2_ai_projection_req
    ON sys_d2_ai_projection(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS uk_d2_ai_projection_biz
    ON sys_d2_ai_projection(tenant_id, action, biz_ref);
