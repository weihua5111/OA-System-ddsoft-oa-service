-- rollback for V20270131_16 (D0 production hardening: jsonb→text 对齐与客户端发布唯一键)
DROP INDEX IF EXISTS uk_client_release_tenant_version;
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint
                 WHERE conname = 'sys_client_release_client_id_version_key'
                   AND conrelid = 'sys_client_release'::regclass) THEN
    ALTER TABLE sys_client_release
      ADD CONSTRAINT sys_client_release_client_id_version_key UNIQUE (client_id, version);
  END IF;
END $$;

ALTER TABLE sys_notice_event ALTER COLUMN payload TYPE jsonb USING payload::jsonb;
ALTER TABLE sys_ops_action_event ALTER COLUMN detail TYPE jsonb USING detail::jsonb;
ALTER TABLE sys_webhook_dead_letter ALTER COLUMN payload TYPE jsonb USING payload::jsonb;
ALTER TABLE sys_event_outbox ALTER COLUMN payload TYPE jsonb USING payload::jsonb;

ALTER TABLE mt_meeting ALTER COLUMN notice_channels DROP DEFAULT,
    ALTER COLUMN notice_channels TYPE jsonb USING notice_channels::jsonb,
    ALTER COLUMN notice_channels SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_agenda ALTER COLUMN files DROP DEFAULT,
    ALTER COLUMN files TYPE jsonb USING files::jsonb,
    ALTER COLUMN files SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_minutes ALTER COLUMN attachments DROP DEFAULT,
    ALTER COLUMN attachments TYPE jsonb USING attachments::jsonb,
    ALTER COLUMN attachments SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_reservation ALTER COLUMN services DROP DEFAULT,
    ALTER COLUMN services TYPE jsonb USING services::jsonb,
    ALTER COLUMN services SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_room ALTER COLUMN devices DROP DEFAULT,
    ALTER COLUMN devices TYPE jsonb USING devices::jsonb,
    ALTER COLUMN devices SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_room ALTER COLUMN images DROP DEFAULT,
    ALTER COLUMN images TYPE jsonb USING images::jsonb,
    ALTER COLUMN images SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_room ALTER COLUMN open_days DROP DEFAULT,
    ALTER COLUMN open_days TYPE jsonb USING open_days::jsonb,
    ALTER COLUMN open_days SET DEFAULT '[]'::jsonb;
ALTER TABLE mt_room ALTER COLUMN services DROP DEFAULT,
    ALTER COLUMN services TYPE jsonb USING services::jsonb,
    ALTER COLUMN services SET DEFAULT '[]'::jsonb;
