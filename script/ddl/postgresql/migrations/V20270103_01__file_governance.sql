-- D0-05-01 file version / recycle governance (additive)
CREATE TABLE IF NOT EXISTS sys_oss_version (
    version_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    oss_id bigint NOT NULL,
    file_name varchar(255),
    original_name varchar(255),
    file_suffix varchar(20),
    url varchar(500),
    service varchar(50),
    module varchar(50),
    file_size bigint,
    content_type varchar(100),
    version_no integer NOT NULL DEFAULT 1,
    change_type varchar(20) NOT NULL,
    created_by bigint,
    created_at timestamp DEFAULT now()
);
CREATE TABLE IF NOT EXISTS sys_file_recycle (
    recycle_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    oss_id bigint NOT NULL,
    original_name varchar(255),
    url varchar(500),
    status varchar(20) NOT NULL DEFAULT 'RECYCLED',
    deleted_by bigint,
    deleted_at timestamp DEFAULT now(),
    restored_at timestamp,
    purged_at timestamp
);
CREATE INDEX IF NOT EXISTS idx_sys_oss_version_oss ON sys_oss_version(oss_id, version_no DESC);
CREATE INDEX IF NOT EXISTS idx_sys_file_recycle_oss ON sys_file_recycle(oss_id, status);