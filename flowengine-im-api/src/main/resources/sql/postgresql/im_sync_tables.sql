-- ============================================================
-- FlowEngine IM Sync Module Database Table Script (PostgreSQL)
-- ============================================================
-- Version: v1.0
-- Date: 2026-05-10
-- Author: FlowEngine
-- Description: IM synchronization record and device table DDL
-- ============================================================

-- Drop existing tables if they exist
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_sync_record') THEN
        DROP TABLE im_sync_record CASCADE;
    END IF;
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_sync_device') THEN
        DROP TABLE im_sync_device CASCADE;
    END IF;
END $$;

-- ==================== 1. Synchronization Record Table ====================

CREATE TABLE im_sync_record (
    sync_id         BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    device_id       VARCHAR(64),
    session_type    VARCHAR(20),
    last_sync_msg_id VARCHAR(32),
    last_sync_time  TIMESTAMP WITH TIME ZONE,
    sync_status     VARCHAR(20) DEFAULT 'SUCCESS',
    sync_type       VARCHAR(20),
    sync_data       JSONB,
    error_message   VARCHAR(500),
    create_time     TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- ==================== 2. Synchronization Device Table ====================

CREATE TABLE im_sync_device (
    id              BIGSERIAL PRIMARY KEY,
    device_id       VARCHAR(64) NOT NULL UNIQUE,
    user_id         BIGINT NOT NULL,
    device_name     VARCHAR(100),
    device_type     VARCHAR(20),
    device_version  VARCHAR(50),
    last_active_time TIMESTAMP WITH TIME ZONE,
    last_sync_time  TIMESTAMP WITH TIME ZONE,
    is_online       BOOLEAN DEFAULT FALSE,
    client_ip       VARCHAR(50),
    os_version      VARCHAR(50),
    app_version     VARCHAR(50),
    create_time     TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP WITH TIME ZONE
);

-- ==================== 3. Create Indexes ====================

CREATE INDEX idx_sync_record_user ON im_sync_record(user_id);
CREATE INDEX idx_sync_record_device ON im_sync_record(device_id);
CREATE INDEX idx_sync_record_time ON im_sync_record(last_sync_time DESC);
CREATE INDEX idx_sync_record_user_device ON im_sync_record(user_id, device_id);
CREATE INDEX idx_sync_record_type ON im_sync_record(sync_type);
CREATE INDEX idx_sync_record_status ON im_sync_record(sync_status);

CREATE INDEX idx_sync_device_user ON im_sync_device(user_id);
CREATE INDEX idx_sync_device_active ON im_sync_device(last_active_time DESC);
CREATE INDEX idx_sync_device_online ON im_sync_device(is_online) WHERE is_online = TRUE;

-- ==================== 4. Add Comments ====================

COMMENT ON TABLE im_sync_record IS 'IM synchronization record table';
COMMENT ON COLUMN im_sync_record.sync_id IS 'Synchronization record ID';
COMMENT ON COLUMN im_sync_record.user_id IS 'User ID';
COMMENT ON COLUMN im_sync_record.device_id IS 'Device ID';
COMMENT ON COLUMN im_sync_record.session_type IS 'Session type: friend-private, group-group chat';
COMMENT ON COLUMN im_sync_record.last_sync_msg_id IS 'Last synchronized message ID';
COMMENT ON COLUMN im_sync_record.last_sync_time IS 'Last synchronization time';
COMMENT ON COLUMN im_sync_record.sync_status IS 'Synchronization status: SUCCESS/FAILED/PENDING';
COMMENT ON COLUMN im_sync_record.sync_type IS 'Synchronization type: MESSAGE/SESSION/CONTACT/SETTING';
COMMENT ON COLUMN im_sync_record.sync_data IS 'Synchronized detailed data';
COMMENT ON COLUMN im_sync_record.error_message IS 'Error message';
COMMENT ON COLUMN im_sync_record.create_time IS 'Create time';

COMMENT ON TABLE im_sync_device IS 'IM synchronization device table';
COMMENT ON COLUMN im_sync_device.id IS 'Primary key ID';
COMMENT ON COLUMN im_sync_device.device_id IS 'Device unique identifier';
COMMENT ON COLUMN im_sync_device.user_id IS 'User ID';
COMMENT ON COLUMN im_sync_device.device_name IS 'Device name';
COMMENT ON COLUMN im_sync_device.device_type IS 'Device type: WEB/MOBILE/PC';
COMMENT ON COLUMN im_sync_device.device_version IS 'Device version';
COMMENT ON COLUMN im_sync_device.last_active_time IS 'Last active time';
COMMENT ON COLUMN im_sync_device.last_sync_time IS 'Last synchronization time';
COMMENT ON COLUMN im_sync_device.is_online IS 'Is online';
COMMENT ON COLUMN im_sync_device.client_ip IS 'Client IP address';
COMMENT ON COLUMN im_sync_device.os_version IS 'Operating system version';
COMMENT ON COLUMN im_sync_device.app_version IS 'Application version';
COMMENT ON COLUMN im_sync_device.create_time IS 'Create time';
COMMENT ON COLUMN im_sync_device.update_time IS 'Update time';

-- ==================== 5. Analyze Tables ====================

ANALYZE im_sync_record;
ANALYZE im_sync_device;
