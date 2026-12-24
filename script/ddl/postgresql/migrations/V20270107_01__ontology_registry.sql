-- D1-01-01 ontology registry (additive)
CREATE TABLE IF NOT EXISTS sys_ontology_definition (
    definition_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    kind varchar(20) NOT NULL,
    code varchar(128) NOT NULL,
    version varchar(32) NOT NULL,
    display_name varchar(255),
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    schema_json text NOT NULL,
    checksum varchar(64) NOT NULL,
    created_by bigint,
    created_at timestamp DEFAULT now(),
    activated_at timestamp,
    UNIQUE (tenant_id, kind, code, version)
);
CREATE INDEX IF NOT EXISTS idx_ontology_def_kind_code ON sys_ontology_definition(tenant_id, kind, code);
CREATE INDEX IF NOT EXISTS idx_ontology_def_status ON sys_ontology_definition(tenant_id, status);