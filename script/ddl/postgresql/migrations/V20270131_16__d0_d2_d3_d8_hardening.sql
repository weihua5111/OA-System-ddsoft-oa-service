-- D0 production hardening:
-- 1) Align D0 jsonb payload columns with MyBatis StringTypeHandler (same fix as D1 migrations).
-- 2) Make client release uniqueness tenant-scoped to avoid cross-tenant collisions.
ALTER TABLE sys_notice_event ALTER COLUMN payload TYPE text USING payload::text;
ALTER TABLE sys_ops_action_event ALTER COLUMN detail TYPE text USING detail::text;
ALTER TABLE sys_webhook_dead_letter ALTER COLUMN payload TYPE text USING payload::text;
-- 历史库 sys_event_outbox.payload 为 jsonb，D2/D8 走 MyBatis StringTypeHandler 写入；当前迁移契约为 text。
ALTER TABLE sys_event_outbox ALTER COLUMN payload TYPE text USING payload::text;

-- 会议模块（D2 跨模块委派链）持久化对象以 String 承载 JSON 数组，历史 jsonb 列统一对齐为 text。
ALTER TABLE mt_meeting ALTER COLUMN notice_channels DROP DEFAULT,
    ALTER COLUMN notice_channels TYPE text USING notice_channels::text,
    ALTER COLUMN notice_channels SET DEFAULT '[]';
ALTER TABLE mt_agenda ALTER COLUMN files DROP DEFAULT,
    ALTER COLUMN files TYPE text USING files::text,
    ALTER COLUMN files SET DEFAULT '[]';
ALTER TABLE mt_minutes ALTER COLUMN attachments DROP DEFAULT,
    ALTER COLUMN attachments TYPE text USING attachments::text,
    ALTER COLUMN attachments SET DEFAULT '[]';
ALTER TABLE mt_reservation ALTER COLUMN services DROP DEFAULT,
    ALTER COLUMN services TYPE text USING services::text,
    ALTER COLUMN services SET DEFAULT '[]';
ALTER TABLE mt_room ALTER COLUMN devices DROP DEFAULT,
    ALTER COLUMN devices TYPE text USING devices::text,
    ALTER COLUMN devices SET DEFAULT '[]';
ALTER TABLE mt_room ALTER COLUMN images DROP DEFAULT,
    ALTER COLUMN images TYPE text USING images::text,
    ALTER COLUMN images SET DEFAULT '[]';
ALTER TABLE mt_room ALTER COLUMN open_days DROP DEFAULT,
    ALTER COLUMN open_days TYPE text USING open_days::text,
    ALTER COLUMN open_days SET DEFAULT '[]';
ALTER TABLE mt_room ALTER COLUMN services DROP DEFAULT,
    ALTER COLUMN services TYPE text USING services::text,
    ALTER COLUMN services SET DEFAULT '[]';

ALTER TABLE sys_client_release DROP CONSTRAINT IF EXISTS sys_client_release_client_id_version_key;
CREATE UNIQUE INDEX IF NOT EXISTS uk_client_release_tenant_version
    ON sys_client_release(tenant_id, client_id, version);