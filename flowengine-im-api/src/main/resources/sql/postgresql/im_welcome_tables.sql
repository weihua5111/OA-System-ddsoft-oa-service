-- IM Auto Welcome Tables for PostgreSQL
-- Version: 1.0.0
-- Date: 2026-05-10

-- ============================================
-- Table: im_auto_welcome
-- Description: Auto welcome message configuration
-- ============================================
CREATE TABLE IF NOT EXISTS im_auto_welcome (
    welcome_id VARCHAR(64) PRIMARY KEY,
    welcome_name VARCHAR(100),
    welcome_type VARCHAR(20),
    trigger_type VARCHAR(20),
    welcome_content TEXT,
    welcome_picture VARCHAR(500),
    welcome_audio VARCHAR(500),
    is_enabled BOOLEAN DEFAULT TRUE,
    priority INTEGER DEFAULT 0,
    create_by VARCHAR(64),
    create_time TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP WITH TIME ZONE,
    del_flag INTEGER DEFAULT 0,
    remark VARCHAR(500)
);

COMMENT ON TABLE im_auto_welcome IS 'IM auto welcome message configuration';
COMMENT ON COLUMN im_auto_welcome.welcome_id IS 'Welcome ID';
COMMENT ON COLUMN im_auto_welcome.welcome_name IS 'Welcome name';
COMMENT ON COLUMN im_auto_welcome.welcome_type IS 'Welcome type: text/image/audio/rich_text';
COMMENT ON COLUMN im_auto_welcome.trigger_type IS 'Trigger type: join_group/first_login/add_friend/daily';
COMMENT ON COLUMN im_auto_welcome.welcome_content IS 'Welcome content';
COMMENT ON COLUMN im_auto_welcome.welcome_picture IS 'Welcome picture URL';
COMMENT ON COLUMN im_auto_welcome.welcome_audio IS 'Welcome audio URL';
COMMENT ON COLUMN im_auto_welcome.is_enabled IS 'Is enabled: true/false';
COMMENT ON COLUMN im_auto_welcome.priority IS 'Priority, higher first';
COMMENT ON COLUMN im_auto_welcome.create_by IS 'Creator';
COMMENT ON COLUMN im_auto_welcome.create_time IS 'Create time';
COMMENT ON COLUMN im_auto_welcome.update_by IS 'Updater';
COMMENT ON COLUMN im_auto_welcome.update_time IS 'Update time';
COMMENT ON COLUMN im_auto_welcome.del_flag IS 'Delete flag: 0-normal, 1-deleted';
COMMENT ON COLUMN im_auto_welcome.remark IS 'Remark';

-- ============================================
-- Table: im_auto_welcome_user_log
-- Description: Welcome message send log
-- ============================================
CREATE TABLE IF NOT EXISTS im_auto_welcome_user_log (
    log_id BIGSERIAL PRIMARY KEY,
    welcome_id VARCHAR(64),
    user_id BIGINT,
    to_user_id BIGINT,
    group_id VARCHAR(32),
    session_id VARCHAR(32),
    welcome_content TEXT,
    send_time TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    is_read BOOLEAN DEFAULT FALSE,
    read_time TIMESTAMP WITH TIME ZONE,
    create_time TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE im_auto_welcome_user_log IS 'IM auto welcome message send log';
COMMENT ON COLUMN im_auto_welcome_user_log.log_id IS 'Log ID';
COMMENT ON COLUMN im_auto_welcome_user_log.welcome_id IS 'Welcome ID';
COMMENT ON COLUMN im_auto_welcome_user_log.user_id IS 'User ID who received the welcome';
COMMENT ON COLUMN im_auto_welcome_user_log.to_user_id IS 'To user ID';
COMMENT ON COLUMN im_auto_welcome_user_log.group_id IS 'Group ID';
COMMENT ON COLUMN im_auto_welcome_user_log.session_id IS 'Session ID';
COMMENT ON COLUMN im_auto_welcome_user_log.welcome_content IS 'Welcome content';
COMMENT ON COLUMN im_auto_welcome_user_log.send_time IS 'Send time';
COMMENT ON COLUMN im_auto_welcome_user_log.is_read IS 'Is read: true/false';
COMMENT ON COLUMN im_auto_welcome_user_log.read_time IS 'Read time';
COMMENT ON COLUMN im_auto_welcome_user_log.create_time IS 'Create time';

-- ============================================
-- Indexes
-- ============================================
CREATE INDEX IF NOT EXISTS idx_welcome_trigger_type ON im_auto_welcome(trigger_type);
CREATE INDEX IF NOT EXISTS idx_welcome_enabled ON im_auto_welcome(is_enabled);
CREATE INDEX IF NOT EXISTS idx_welcome_del_flag ON im_auto_welcome(del_flag);
CREATE INDEX IF NOT EXISTS idx_welcome_priority ON im_auto_welcome(priority DESC);

CREATE INDEX IF NOT EXISTS idx_welcome_log_user_id ON im_auto_welcome_user_log(user_id);
CREATE INDEX IF NOT EXISTS idx_welcome_log_welcome_id ON im_auto_welcome_user_log(welcome_id);
CREATE INDEX IF NOT EXISTS idx_welcome_log_group_id ON im_auto_welcome_user_log(group_id);
CREATE INDEX IF NOT EXISTS idx_welcome_log_send_time ON im_auto_welcome_user_log(send_time DESC);
CREATE INDEX IF NOT EXISTS idx_welcome_log_is_read ON im_auto_welcome_user_log(is_read);

-- ============================================
-- Sample Data
-- ============================================
INSERT INTO im_auto_welcome (welcome_id, welcome_name, welcome_type, trigger_type, welcome_content, is_enabled, priority, create_by)
VALUES
    ('welcome-001', 'Group Join Welcome', 'text', 'join_group', 'Welcome to the group! Feel free to introduce yourself.', true, 100, 'system'),
    ('welcome-002', 'First Login Welcome', 'text', 'first_login', 'Welcome! This is your first time here. Let us know if you need any help.', true, 90, 'system'),
    ('welcome-003', 'Friend Add Welcome', 'text', 'add_friend', 'Hi! Thanks for adding me as a friend.', true, 80, 'system');
