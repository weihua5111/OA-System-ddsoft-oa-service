-- D9-03-01 支付/对账/退款治理：订单幂等、回调签名留痕、人工审批与对账差异
CREATE TABLE IF NOT EXISTS sys_d9_payment_order (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    order_no varchar(64) NOT NULL,
    amount_cents bigint NOT NULL,
    currency varchar(8) NOT NULL DEFAULT 'CNY',
    channel varchar(32) NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'CREATED',
    hitl_required boolean NOT NULL DEFAULT false,
    approval_status varchar(20),
    approved_by bigint,
    request_key varchar(128),
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_payment_order_req
    ON sys_d9_payment_order(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_payment_order_no
    ON sys_d9_payment_order(tenant_id, order_no);
CREATE INDEX IF NOT EXISTS idx_d9_payment_status
    ON sys_d9_payment_order(tenant_id, status, created_at DESC);

CREATE TABLE IF NOT EXISTS sys_d9_payment_callback (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    callback_id varchar(128) NOT NULL,
    order_no varchar(64) NOT NULL,
    event_type varchar(40) NOT NULL,
    payload text NOT NULL,
    signature varchar(128) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'PROCESSED',
    processed_at timestamp DEFAULT now(),
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_payment_callback_id
    ON sys_d9_payment_callback(tenant_id, callback_id);

CREATE TABLE IF NOT EXISTS sys_d9_reconciliation (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    batch_no varchar(64) NOT NULL,
    order_no varchar(64) NOT NULL,
    expected_cents bigint NOT NULL,
    actual_cents bigint NOT NULL,
    mismatch boolean NOT NULL DEFAULT false,
    status varchar(20) NOT NULL DEFAULT 'MATCHED',
    created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_d9_reconciliation_batch
    ON sys_d9_reconciliation(tenant_id, batch_no, order_no);
