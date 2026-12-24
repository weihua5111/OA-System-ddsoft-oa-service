-- D1-08-01 digital employee manifest and lifecycle
CREATE TABLE IF NOT EXISTS sys_digital_employee (
    employee_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    code varchar(64) NOT NULL,
    name varchar(128) NOT NULL,
    owner varchar(64) NOT NULL,
    version varchar(32) NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    manifest_json text NOT NULL,
    previous_manifest_json text,
    previous_version varchar(32),
    kpis_json text,
    eval_suite varchar(128),
    permissions_json text,
    budget_json text,
    rollback_version varchar(32),
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, code)
);
CREATE INDEX IF NOT EXISTS idx_digital_emp_tenant_status ON sys_digital_employee(tenant_id, status);
