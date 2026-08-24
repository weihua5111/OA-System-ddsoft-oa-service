-- ============================================================
-- FlowEngine IM Custom List Tables (PostgreSQL)
-- ============================================================
-- Version: v1.0
-- Date: 2026-05-10
-- Author: FlowEngine
-- Description: Custom contact list DDL
-- ============================================================

-- Drop existing tables if needed (in reverse dependency order)
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_custom_list_user') THEN
        DROP TABLE im_custom_list_user CASCADE;
    END IF;
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_custom_list') THEN
        DROP TABLE im_custom_list CASCADE;
    END IF;
END $$;

-- ==================== 1. Custom List Table ====================

CREATE TABLE im_custom_list (
    custom_list_id   VARCHAR(64) PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    list_name       VARCHAR(100) NOT NULL,
    list_icon       VARCHAR(500),
    list_color      VARCHAR(20),
    list_order      INTEGER DEFAULT 0,
    is_public       BOOLEAN DEFAULT FALSE,
    allow_search    BOOLEAN DEFAULT FALSE,
    max_members     INTEGER DEFAULT 100,
    member_count    INTEGER DEFAULT 0,
    create_time     TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP WITH TIME ZONE,
    create_by       VARCHAR(64),
    update_by       VARCHAR(64),
    del_flag        VARCHAR(1) DEFAULT '0',
    remark          VARCHAR(500)
);

-- ==================== 2. Custom List User Member Table ====================

CREATE TABLE im_custom_list_user (
    id              BIGSERIAL PRIMARY KEY,
    custom_list_id  VARCHAR(64) NOT NULL,
    user_id         BIGINT NOT NULL,
    user_name       VARCHAR(100),
    user_avatar     VARCHAR(500),
    nick_name       VARCHAR(100),
    remark          VARCHAR(200),
    member_order    INTEGER DEFAULT 0,
    add_time        TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    create_by       VARCHAR(64),
    create_time     TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP WITH TIME ZONE,
    del_flag        VARCHAR(1) DEFAULT '0',
    CONSTRAINT uk_custom_list_user UNIQUE (custom_list_id, user_id)
);

-- ==================== 3. Indexes ====================

CREATE INDEX idx_custom_list_owner ON im_custom_list(user_id);
CREATE INDEX idx_custom_list_user_list ON im_custom_list_user(custom_list_id);
CREATE INDEX idx_custom_list_user_member ON im_custom_list_user(user_id);
CREATE INDEX idx_custom_list_name ON im_custom_list(user_id, list_name);

-- ==================== 4. Comments ====================

COMMENT ON TABLE im_custom_list IS 'IM Custom List Table';
COMMENT ON COLUMN im_custom_list.custom_list_id IS 'Custom List ID';
COMMENT ON COLUMN im_custom_list.user_id IS 'Owner User ID';
COMMENT ON COLUMN im_custom_list.list_name IS 'List Name';
COMMENT ON COLUMN im_custom_list.list_icon IS 'List Icon URL';
COMMENT ON COLUMN im_custom_list.list_color IS 'List Color';
COMMENT ON COLUMN im_custom_list.list_order IS 'Sort Order';
COMMENT ON COLUMN im_custom_list.is_public IS 'Is Public List';
COMMENT ON COLUMN im_custom_list.allow_search IS 'Allow Search';
COMMENT ON COLUMN im_custom_list.max_members IS 'Maximum Members';
COMMENT ON COLUMN im_custom_list.member_count IS 'Current Member Count';
COMMENT ON COLUMN im_custom_list.create_time IS 'Create Time';
COMMENT ON COLUMN im_custom_list.update_time IS 'Update Time';
COMMENT ON COLUMN im_custom_list.del_flag IS 'Delete Flag';

COMMENT ON TABLE im_custom_list_user IS 'IM Custom List Member Table';
COMMENT ON COLUMN im_custom_list_user.id IS 'Member ID';
COMMENT ON COLUMN im_custom_list_user.custom_list_id IS 'Custom List ID';
COMMENT ON COLUMN im_custom_list_user.user_id IS 'User ID';
COMMENT ON COLUMN im_custom_list_user.user_name IS 'User Name';
COMMENT ON COLUMN im_custom_list_user.user_avatar IS 'User Avatar URL';
COMMENT ON COLUMN im_custom_list_user.nick_name IS 'Nickname in List';
COMMENT ON COLUMN im_custom_list_user.remark IS 'Remark';
COMMENT ON COLUMN im_custom_list_user.member_order IS 'Member Order';
COMMENT ON COLUMN im_custom_list_user.add_time IS 'Add Time';
COMMENT ON COLUMN im_custom_list_user.del_flag IS 'Delete Flag';

-- ==================== 5. Analyze ====================

ANALYZE im_custom_list;
ANALYZE im_custom_list_user;
