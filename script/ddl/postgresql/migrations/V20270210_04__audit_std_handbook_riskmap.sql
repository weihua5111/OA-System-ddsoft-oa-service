-- 20261225-chenweihua：内控审计子系统 W26 标准库（业务领域树 / 内控手册条目库 / 四级风险地图）
-- 范围：audit_std_biz_domain / audit_std_handbook / audit_std_handbook_item /
--       audit_std_handbook_item_rel / audit_std_risk_map；并扩展 audit_risk_category 三个溯源字段。
-- 约定：逻辑删除 is_deleted(0/1)，不做物理删除；公共字段 id/tenant_id/org_id/created_* /updated_* /version；
--       联合索引一律以 tenant_id 开头；逻辑删除表唯一性用部分唯一索引（WHERE is_deleted = 0）避免与已删行冲突。
-- 回滚：DROP TABLE IF EXISTS audit_std_handbook_item_rel, audit_std_handbook_item, audit_std_risk_map,
--                          audit_std_handbook, audit_std_biz_domain;
--       ALTER TABLE audit_risk_category DROP COLUMN IF EXISTS erm_level,
--                          DROP COLUMN IF EXISTS source, DROP COLUMN IF EXISTS biz_node_id;

CREATE TABLE IF NOT EXISTS audit_std_biz_domain (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    code varchar(64) NOT NULL,
    name varchar(200) NOT NULL,
    parent_id varchar(36) NOT NULL DEFAULT '0',
    path varchar(512) NOT NULL DEFAULT '',
    level integer NOT NULL DEFAULT 1,
    sort integer NOT NULL DEFAULT 0,
    domain_owner_id varchar(36),
    domain_owner_name varchar(64),
    status varchar(16) NOT NULL DEFAULT 'ENABLE',
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_std_biz_domain_code
    ON audit_std_biz_domain (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_std_biz_domain_parent
    ON audit_std_biz_domain (tenant_id, parent_id, sort);
CREATE INDEX IF NOT EXISTS idx_audit_std_biz_domain_path
    ON audit_std_biz_domain (tenant_id, path);

CREATE TABLE IF NOT EXISTS audit_std_handbook (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    year integer NOT NULL,
    version_no integer NOT NULL DEFAULT 1,
    title varchar(200) NOT NULL,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    published_at timestamp,
    signoff_json text,
    snapshot_hash varchar(64),
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_std_handbook_year_version
    ON audit_std_handbook (tenant_id, year, version_no) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_std_handbook_status
    ON audit_std_handbook (tenant_id, status);

CREATE TABLE IF NOT EXISTS audit_std_handbook_item (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    handbook_id varchar(36) NOT NULL,
    serial_no varchar(16),
    biz_node_id varchar(36),
    biz_node_name varchar(200),
    biz_path varchar(512),
    level1_biz varchar(200),
    level2_biz varchar(200),
    biz_item_name varchar(200),
    policy_rule_text text,
    ic_guideline_text text,
    compliance_text text,
    risk_category_text text,
    hidden_part_text text,
    requirement_text text,
    key_control_flag smallint NOT NULL DEFAULT 0,
    source_type varchar(32) NOT NULL DEFAULT 'STD_HANDBOOK',
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    snapshot_hash varchar(64),
    sort integer NOT NULL DEFAULT 0,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_std_handbook_item_handbook
    ON audit_std_handbook_item (tenant_id, handbook_id, sort) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_std_handbook_item_biznode
    ON audit_std_handbook_item (tenant_id, biz_node_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_std_handbook_item_status
    ON audit_std_handbook_item (tenant_id, status) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_std_handbook_item_rel (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    item_id varchar(36) NOT NULL,
    rel_type varchar(16) NOT NULL,
    rel_id varchar(36),
    rel_code varchar(64),
    rel_name varchar(200),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_std_item_rel_item
    ON audit_std_handbook_item_rel (tenant_id, item_id, rel_type);
CREATE INDEX IF NOT EXISTS idx_audit_std_item_rel_target
    ON audit_std_handbook_item_rel (tenant_id, rel_type, rel_id);

CREATE TABLE IF NOT EXISTS audit_std_risk_map (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    code varchar(64) NOT NULL,
    name varchar(200) NOT NULL,
    parent_id varchar(36) NOT NULL DEFAULT '0',
    path varchar(512) NOT NULL DEFAULT '',
    level integer NOT NULL DEFAULT 1,
    source_type varchar(32) NOT NULL DEFAULT 'STD_HANDBOOK',
    source_raw varchar(200),
    biz_node_id varchar(36),
    description text,
    risk_id varchar(36),
    status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    sort integer NOT NULL DEFAULT 0,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_std_risk_map_code
    ON audit_std_risk_map (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_std_risk_map_parent
    ON audit_std_risk_map (tenant_id, parent_id, sort);
CREATE INDEX IF NOT EXISTS idx_audit_std_risk_map_path
    ON audit_std_risk_map (tenant_id, path);
CREATE INDEX IF NOT EXISTS idx_audit_std_risk_map_biznode
    ON audit_std_risk_map (tenant_id, biz_node_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_std_risk_map_risk
    ON audit_std_risk_map (tenant_id, risk_id) WHERE is_deleted = 0;

-- W26-03：风险分类框架扩展 ERM 层级 / 来源 / 业务落点（仅追加列，不改既有结构与数据）
ALTER TABLE audit_risk_category ADD COLUMN IF NOT EXISTS erm_level varchar(32);
ALTER TABLE audit_risk_category ADD COLUMN IF NOT EXISTS source varchar(32);
ALTER TABLE audit_risk_category ADD COLUMN IF NOT EXISTS biz_node_id varchar(36);
