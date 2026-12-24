-- D0 production hardening:
-- 1) Align D0 jsonb payload columns with MyBatis StringTypeHandler (same fix as D1 migrations).
-- 2) Make client release uniqueness tenant-scoped to avoid cross-tenant collisions.
ALTER TABLE sys_notice_event ALTER COLUMN payload TYPE text USING payload::text;
ALTER TABLE sys_ops_action_event ALTER COLUMN detail TYPE text USING detail::text;
ALTER TABLE sys_webhook_dead_letter ALTER COLUMN payload TYPE text USING payload::text;

ALTER TABLE sys_client_release DROP CONSTRAINT IF EXISTS sys_client_release_client_id_version_key;
CREATE UNIQUE INDEX IF NOT EXISTS uk_client_release_tenant_version
    ON sys_client_release(tenant_id, client_id, version);