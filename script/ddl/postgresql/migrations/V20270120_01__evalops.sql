-- D1-14-01/02 EvalOps, shadow/gray/rollback, self-evolution approval
CREATE TABLE IF NOT EXISTS sys_eval_suite (
    suite_id bigserial PRIMARY KEY, tenant_id varchar(20) DEFAULT '000000', code varchar(64) NOT NULL, name varchar(128),
    target_type varchar(24) NOT NULL, target_version varchar(32), cases_json text NOT NULL, gate_threshold numeric(5,4) NOT NULL DEFAULT 0.9,
    created_at timestamp DEFAULT now(), UNIQUE (tenant_id, code)
);
CREATE TABLE IF NOT EXISTS sys_eval_run (
    run_id bigserial PRIMARY KEY, tenant_id varchar(20), suite_code varchar(64) NOT NULL, target_type varchar(24), target_version varchar(32),
    status varchar(16) NOT NULL, score numeric(5,4), gate_passed boolean NOT NULL DEFAULT false, report_json text, failures_json text,
    trace_ref varchar(128), replay_of bigint, created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_eval_run_lookup ON sys_eval_run(tenant_id, target_type, target_version, created_at DESC);
CREATE TABLE IF NOT EXISTS sys_release_plan (
    plan_id bigserial PRIMARY KEY, tenant_id varchar(20), target_type varchar(24), target_code varchar(64), baseline_version varchar(32), candidate_version varchar(32),
    status varchar(24) NOT NULL DEFAULT 'SHADOW', shadow_percent int NOT NULL DEFAULT 10, gray_percent int NOT NULL DEFAULT 0,
    baseline_metrics text, candidate_metrics text, auto_rollback_threshold numeric(8,4) NOT NULL DEFAULT 0.1,
    rollback_due_at timestamp, rolled_back_reason varchar(255), created_at timestamp DEFAULT now(), updated_at timestamp DEFAULT now()
);
CREATE TABLE IF NOT EXISTS sys_evolution_proposal (
    proposal_id bigserial PRIMARY KEY, tenant_id varchar(20), target_type varchar(24) NOT NULL, target_code varchar(64) NOT NULL,
    proposal_json text NOT NULL, eval_run_id bigint, security_policy_touched boolean NOT NULL DEFAULT false,
    status varchar(24) NOT NULL DEFAULT 'PENDING', approver bigint, reject_reason varchar(255), created_at timestamp DEFAULT now(), updated_at timestamp DEFAULT now()
);
