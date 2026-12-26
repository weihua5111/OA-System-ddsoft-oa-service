-- GS-02 WP-2 Model Decision Trail
-- 为 /model-gateway/invoke 的每次返回（成功 / stub / 失败降级）落一条不可变决策留痕，
-- 支撑按 correlationId 只读回放（读取当时落库的摘要，不重调上游模型）。
-- 列类型对齐既有表（V20270117_01__model_gateway.sql）：tenant_id varchar(20)、status varchar(24)、
-- endpoint_code varchar(64)、provider varchar(64)、model varchar(128)、correlation_id varchar(128)、
-- created_at timestamp DEFAULT now()。
--
-- 索引选择：非唯一索引 idx_model_decision_corr (tenant_id, correlation_id, decision_id DESC)，
-- 不使用 UNIQUE(tenant_id, correlation_id)。原因：correlationId 为可选字段（允许 NULL，唯一约束下
-- 多行 NULL 虽可共存），且客户端重试/同 trace 重复调用可能复用同一 correlationId；唯一约束会让
-- 后续 invoke 的留痕写入失败（静默丢弃），而非唯一索引可保留全部留痕，回放按 decision_id DESC 取最新一条。
CREATE TABLE IF NOT EXISTS sys_model_decision (
    decision_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    correlation_id varchar(128) NOT NULL,
    endpoint_code varchar(64),
    provider varchar(64),
    model varchar(128),
    status varchar(24),
    intent varchar(64),
    selected_action varchar(128),
    requires_human boolean,
    output_digest char(64),
    decision_digest char(64),
    prompt_audit_hash char(64),
    created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_model_decision_corr
    ON sys_model_decision(tenant_id, correlation_id, decision_id DESC);
