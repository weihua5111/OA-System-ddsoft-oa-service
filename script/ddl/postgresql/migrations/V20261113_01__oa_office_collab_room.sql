-- 20261113-chenweihua：oa-office 协同房间快照表。relay 压实写回、后端持久化，
-- 供 relay 重启/换机恢复房间；room 为主键（office:<fileId>），仅按主键读写。
CREATE TABLE IF NOT EXISTS oa_office_collab_room (
    room        VARCHAR(64)  PRIMARY KEY,
    file_id     BIGINT       NOT NULL,
    snapshot    BYTEA,
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);
COMMENT ON TABLE oa_office_collab_room IS 'oa-office 协同房间 Yjs 快照';