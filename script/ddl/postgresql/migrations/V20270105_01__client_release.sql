-- D0-07-01 client release governance (additive)
CREATE TABLE IF NOT EXISTS sys_client_release (
    release_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    client_id varchar(64) NOT NULL,
    version varchar(64) NOT NULL,
    download_url varchar(512),
    sha256 varchar(128),
    gray_percent int DEFAULT 0,
    status varchar(20) DEFAULT 'DRAFT',
    previous_release_id bigint,
    created_by bigint,
    created_at timestamp DEFAULT now(),
    published_at timestamp,
    UNIQUE (client_id, version)
);
