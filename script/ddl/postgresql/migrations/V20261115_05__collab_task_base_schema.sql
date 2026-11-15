-- ============================================================================
-- 20261115-chenweihua：collab_task 基线建表脚本（P3-11，反向自 dev 库 information_schema）
-- 幂等：CREATE TABLE IF NOT EXISTS。已有库执行无副作用；新环境可一次性重建全部表。
-- 索引/增量列见 V20261115_03 / V20261115_04（本脚本仅表结构基线）。
-- ============================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS collab_task (
    id bigserial PRIMARY KEY,
    task_no varchar(64),
    title varchar(255) NOT NULL,
    description text,
    type varchar(32),
    category varchar(64),
    status integer DEFAULT 1 NOT NULL,
    priority integer DEFAULT 2 NOT NULL,
    parent_id bigint,
    root_id bigint,
    level integer DEFAULT 1 NOT NULL,
    owner_id bigint,
    creator_id bigint,
    participant_ids text,
    cc_ids text,
    assignee_type varchar(16) DEFAULT 'single'::character varying,
    dept_id bigint,
    project_id bigint,
    module_id bigint,
    plan_start timestamp,
    plan_end timestamp,
    actual_start timestamp,
    actual_end timestamp,
    due_date timestamp,
    complete_time timestamp,
    est_hours integer DEFAULT 0,
    actual_hours integer DEFAULT 0,
    weight integer DEFAULT 1,
    progress integer DEFAULT 0 NOT NULL,
    risk_level integer DEFAULT 0,
    acceptance_criteria text,
    tags text,
    watchers text,
    read_flag smallint DEFAULT 0 NOT NULL,
    sort_order integer DEFAULT 0,
    version integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    delete_by bigint,
    delete_time timestamp,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL,
    goal_ids text,
    project_ids text,
    monitor_ids text,
    custom_fields jsonb,
    set_id bigint
);

CREATE TABLE IF NOT EXISTS collab_task_acceptance (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    mode varchar(16) DEFAULT 'single'::character varying NOT NULL,
    acceptance_items text,
    result integer DEFAULT 0 NOT NULL,
    score integer,
    comment varchar(1000),
    approver_id bigint,
    approver_name varchar(100),
    pass_count integer DEFAULT 0 NOT NULL,
    required_count integer DEFAULT 1 NOT NULL,
    approve_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_attachment (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    file_id bigint,
    file_name varchar(255),
    file_url varchar(1000),
    file_size bigint DEFAULT 0,
    file_type varchar(50),
    permission varchar(16) DEFAULT 'download'::character varying,
    upload_by bigint,
    upload_by_name varchar(100),
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_automation (
    id bigserial PRIMARY KEY,
    name varchar(128) NOT NULL,
    project_id bigint,
    trigger_type varchar(32) NOT NULL,
    trigger_config jsonb,
    action_type varchar(32) NOT NULL,
    action_config jsonb,
    enabled integer DEFAULT 1,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_automation_log (
    id bigserial PRIMARY KEY,
    rule_id bigint NOT NULL,
    task_id bigint,
    result varchar(16) NOT NULL,
    message varchar(500),
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_baseline (
    id bigserial PRIMARY KEY,
    name varchar(200) NOT NULL,
    project_id bigint,
    snapshot text NOT NULL,
    version integer DEFAULT 1 NOT NULL,
    is_current integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_check_record (
    id bigserial PRIMARY KEY,
    check_item_id bigint NOT NULL,
    task_id bigint NOT NULL,
    sub_task_id bigint,
    check_date date NOT NULL,
    result text,
    finished smallint DEFAULT 0 NOT NULL,
    check_by bigint,
    check_by_name varchar(100),
    create_time timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_checklist (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    title varchar(255) NOT NULL,
    checked smallint DEFAULT 0 NOT NULL,
    sort_order integer DEFAULT 0,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL,
    sub_task_id bigint,
    check_cycle varchar(16) DEFAULT 'WEEKLY'::character varying NOT NULL,
    next_check_date date,
    due_date date,
    assignee_id bigint
);

CREATE TABLE IF NOT EXISTS collab_task_claim (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    claimer_id bigint,
    claimer_name varchar(100),
    status integer DEFAULT 1,
    claim_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_comment (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    parent_id bigint,
    type varchar(8) DEFAULT '1'::character varying,
    scope varchar(8) DEFAULT 'inner'::character varying,
    content text,
    at_users text,
    like_count integer DEFAULT 0 NOT NULL,
    user_id bigint,
    user_name varchar(100),
    user_photo varchar(500),
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_cost (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    cost_type varchar(16) NOT NULL,
    amount numeric(18,2) DEFAULT 0,
    est_amount numeric(18,2) DEFAULT 0,
    currency varchar(8) DEFAULT 'CNY'::character varying,
    description varchar(1000),
    cost_date date,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_dependency (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    target_task_id bigint NOT NULL,
    dep_type varchar(3) DEFAULT 'FS'::character varying NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL,
    lag_days integer DEFAULT 0
);

CREATE TABLE IF NOT EXISTS collab_task_favorite (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_field_def (
    id bigserial PRIMARY KEY,
    project_id bigint,
    field_key varchar(64) NOT NULL,
    field_name varchar(128) NOT NULL,
    field_type varchar(20) DEFAULT 'text'::character varying NOT NULL,
    required integer DEFAULT 0,
    options jsonb,
    sort_order integer DEFAULT 0,
    enabled integer DEFAULT 1,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_file_version (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    attachment_id bigint,
    version_no integer DEFAULT 1 NOT NULL,
    file_name varchar(255),
    file_url varchar(500),
    file_size bigint DEFAULT 0,
    file_type varchar(64),
    hash_code varchar(128),
    upload_by bigint,
    upload_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_form (
    id bigserial PRIMARY KEY,
    name varchar(128) NOT NULL,
    token varchar(64) NOT NULL,
    project_id bigint,
    field_mapping jsonb,
    enabled integer DEFAULT 1,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_log (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    action_type varchar(32),
    action_desc varchar(500),
    before_value text,
    after_value text,
    operator_id bigint,
    operator_name varchar(100),
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_member (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    user_name varchar(100),
    role_type varchar(16) DEFAULT 'teamworker'::character varying,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_metric_daily (
    id bigserial PRIMARY KEY,
    stat_date date NOT NULL,
    project_id bigint DEFAULT 0 NOT NULL,
    total integer DEFAULT 0,
    done integer DEFAULT 0,
    in_progress integer DEFAULT 0,
    overdue integer DEFAULT 0,
    created integer DEFAULT 0,
    remaining_hours numeric(12,1) DEFAULT 0,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_notify (
    id bigserial PRIMARY KEY,
    user_id bigint NOT NULL,
    task_id bigint,
    channel varchar(16) DEFAULT 'system'::character varying,
    title varchar(200) NOT NULL,
    content varchar(2000),
    level integer DEFAULT 1,
    biz_type varchar(32),
    biz_id bigint,
    merge_key varchar(64),
    read_flag integer DEFAULT 0,
    read_time timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_notify_rule (
    id bigserial PRIMARY KEY,
    user_id bigint NOT NULL,
    channel varchar(16) DEFAULT 'system'::character varying,
    dnd_start time without time zone,
    dnd_end time without time zone,
    advance_days integer DEFAULT 0,
    merge_flag integer DEFAULT 1,
    enabled integer DEFAULT 1,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_read (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    read_flag integer DEFAULT 0,
    read_time timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_recurrence (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    freq varchar(16) NOT NULL,
    interval_num integer DEFAULT 1,
    day_of_week varchar(20),
    day_of_month integer,
    start_date date,
    end_date date,
    rule_json text,
    enabled integer DEFAULT 1,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL,
    last_gen_date date
);

CREATE TABLE IF NOT EXISTS collab_task_relation (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    target_task_id bigint,
    target_type varchar(16) DEFAULT 'task'::character varying,
    external_no varchar(100),
    external_type varchar(32),
    relation_type varchar(16) NOT NULL,
    remark varchar(500),
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_report (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    report_type varchar(16) DEFAULT 'daily'::character varying NOT NULL,
    content text,
    work_date varchar(32),
    review_status integer DEFAULT 0 NOT NULL,
    review_comment varchar(1000),
    reviewer_id bigint,
    reviewer_name varchar(100),
    review_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL,
    report_category varchar(16) DEFAULT 'MEMBER'::character varying NOT NULL,
    work_items text,
    finished smallint,
    finish_progress integer,
    actual_hours integer,
    problems text,
    solutions text,
    supports text,
    next_plan text,
    review_approved smallint,
    submitter_name varchar(100)
);

CREATE TABLE IF NOT EXISTS collab_task_report_def (
    id bigserial PRIMARY KEY,
    name varchar(200) NOT NULL,
    config_json text,
    scope varchar(32) DEFAULT 'all'::character varying,
    project_id bigint,
    creator_id bigint,
    schedule_cron varchar(64),
    enabled integer DEFAULT 1,
    last_generate_time timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_review_action (
    id bigserial PRIMARY KEY,
    report_id bigint NOT NULL,
    task_id bigint NOT NULL,
    action_type varchar(16) DEFAULT 'checklist'::character varying NOT NULL,
    target_id bigint,
    content varchar(1000),
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_risk (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    task_title varchar(500),
    root_id bigint,
    risk_type varchar(20) NOT NULL,
    risk_level integer DEFAULT 2 NOT NULL,
    description varchar(1000),
    status integer DEFAULT 0 NOT NULL,
    overdue_days integer,
    scan_time timestamp,
    urge_by bigint,
    urge_name varchar(100),
    urge_comment varchar(500),
    urge_time timestamp,
    solve_by bigint,
    solve_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_segment (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    name varchar(200),
    start_time timestamp,
    end_time timestamp,
    progress integer DEFAULT 0,
    sort_order integer DEFAULT 0,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_set (
    id bigserial PRIMARY KEY,
    project_id bigint NOT NULL,
    name varchar(128) NOT NULL,
    sort_order integer DEFAULT 0,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_share (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    token varchar(64) NOT NULL,
    creator_id bigint,
    permission varchar(16) DEFAULT 'view'::character varying,
    password varchar(128),
    expire_time timestamp,
    watermark integer DEFAULT 0,
    status integer DEFAULT 1,
    view_count integer DEFAULT 0,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_share_log (
    id bigserial PRIMARY KEY,
    share_id bigint NOT NULL,
    visitor_name varchar(100),
    visitor_ip varchar(64),
    visitor_ua varchar(500),
    action varchar(16),
    access_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_skill_tag (
    id bigserial PRIMARY KEY,
    user_id bigint,
    task_id bigint,
    tag varchar(50) NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_status_config (
    id bigserial PRIMARY KEY,
    project_id bigint DEFAULT 0 NOT NULL,
    status_code integer NOT NULL,
    status_name varchar(64) NOT NULL,
    sort_order integer DEFAULT 0,
    transitions varchar(255),
    enabled integer DEFAULT 1,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_submit_audit (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    submit_note text,
    deliverable_list text,
    check_result integer DEFAULT 0 NOT NULL,
    check_detail text,
    snapshot text,
    audit_trajectory text,
    submitter_id bigint,
    submitter_name varchar(100),
    submit_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

CREATE TABLE IF NOT EXISTS collab_task_tag (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    tag_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_template (
    id bigserial PRIMARY KEY,
    name varchar(128) NOT NULL,
    description varchar(500),
    project_id bigint,
    snapshot jsonb NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_view (
    id bigserial PRIMARY KEY,
    user_id bigint NOT NULL,
    name varchar(128) NOT NULL,
    query jsonb NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp,
    del_flag integer DEFAULT 0,
    tenant_id varchar(20) DEFAULT '000000'::character varying
);

CREATE TABLE IF NOT EXISTS collab_task_worklog (
    id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    work_date date NOT NULL,
    hours integer DEFAULT 0 NOT NULL,
    content varchar(1000),
    status integer DEFAULT 0 NOT NULL,
    abnormal_flag integer DEFAULT 0 NOT NULL,
    audit_user_id bigint,
    audit_user_name varchar(100),
    audit_comment varchar(500),
    audit_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000'::character varying NOT NULL
);

COMMIT;
