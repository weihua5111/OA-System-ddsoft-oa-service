-- ============================================================================
-- FlowEngine IM Auto Reply Expand Setting Tables
-- PostgreSQL DDL Script
-- ============================================================================
-- Description:
--   Auto reply expansion rules with EXACT/FUZZY/REGEX keyword matching.
-- ============================================================================

-- Drop table if exists (for development)
DROP TABLE IF EXISTS fe_im_auto_reply_expand_setting CASCADE;

-- ============================================================================
-- Auto Reply Expand Setting Table
-- ============================================================================
CREATE TABLE fe_im_auto_reply_expand_setting (
    -- Primary key
    setting_id          VARCHAR(64) PRIMARY KEY,

    -- Basic info
    setting_name        VARCHAR(100),      -- Rule name
    assistant_id        VARCHAR(64),        -- Related AI assistant ID

    -- Keyword matching
    keyword             VARCHAR(200),       -- Trigger keyword
    keyword_type        VARCHAR(20) DEFAULT 'fuzzy',  -- EXACT/FUZZY/REGEX

    -- Reply content
    reply_content       TEXT,               -- Reply content (supports template variables)
    reply_type          VARCHAR(20) DEFAULT 'TEXT',    -- TEXT/IMAGE/FILE/CUSTOM
    media_url           VARCHAR(500),       -- Media file URL

    -- Priority and statistics
    priority            INTEGER DEFAULT 0, -- Priority (higher number = higher priority)
    match_count         INTEGER DEFAULT 0, -- Match count

    -- Status flags
    is_enabled          BOOLEAN DEFAULT TRUE,  -- Whether the rule is enabled
    is_system           BOOLEAN DEFAULT FALSE, -- Whether it's a system built-in rule

    -- Response config
    response_delay      INTEGER DEFAULT 0, -- Response delay in seconds

    -- Audit fields
    create_by           VARCHAR(64),
    create_time         TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64),
    update_time         TIMESTAMP WITH TIME ZONE,
    del_flag            VARCHAR(1) DEFAULT '0',

    -- Extended info
    remark              VARCHAR(500)
);

-- ============================================================================
-- Indexes for auto reply expand setting
-- ============================================================================

-- Index on keyword for matching queries
CREATE INDEX idx_reply_expand_keyword ON fe_im_auto_reply_expand_setting(keyword);

-- Index on assistant_id for assistant-specific queries
CREATE INDEX idx_reply_expand_assistant ON fe_im_auto_reply_expand_setting(assistant_id);

-- Index on is_enabled for filtering enabled rules
CREATE INDEX idx_reply_expand_enabled ON fe_im_auto_reply_expand_setting(is_enabled);

-- Composite index for priority-based queries
CREATE INDEX idx_reply_expand_priority ON fe_im_auto_reply_expand_setting(priority DESC);

-- Index for keyword type filtering
CREATE INDEX idx_reply_expand_keyword_type ON fe_im_auto_reply_expand_setting(keyword_type);

-- ============================================================================
-- Covering indexes for common query patterns
-- ============================================================================

-- Covering index for match query (keyword + is_enabled + priority)
CREATE INDEX idx_reply_expand_match_cover ON fe_im_auto_reply_expand_setting(is_enabled, priority DESC)
INCLUDE (setting_id, keyword, keyword_type, reply_content, reply_type, media_url, response_delay);

-- ============================================================================
-- Conditional indexes for performance optimization
-- ============================================================================

-- Index for active enabled rules only
CREATE INDEX idx_reply_expand_active ON fe_im_auto_reply_expand_setting(priority DESC)
WHERE del_flag = '0' AND is_enabled = TRUE;

-- ============================================================================
-- Comments
-- ============================================================================

COMMENT ON TABLE fe_im_auto_reply_expand_setting IS 'IM Auto Reply Expand Setting - Auto reply expansion rules';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.setting_id IS 'Primary key';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.setting_name IS 'Rule name';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.assistant_id IS 'Related AI assistant ID';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.keyword IS 'Trigger keyword';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.keyword_type IS 'EXACT-Exact match, FUZZY-Contains match, REGEX-Regular expression match';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.reply_content IS 'Reply content (supports template variables)';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.reply_type IS 'TEXT/IMAGE/FILE/CUSTOM';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.media_url IS 'Media file URL';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.priority IS 'Priority (higher number = higher priority)';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.match_count IS 'Number of times the rule has been matched';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.is_enabled IS 'Whether the rule is enabled';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.is_system IS 'Whether it is a system built-in rule';
COMMENT ON COLUMN fe_im_auto_reply_expand_setting.response_delay IS 'Response delay in seconds';

-- ============================================================================
-- Sample data for testing
-- ============================================================================

INSERT INTO fe_im_auto_reply_expand_setting (
    setting_id, setting_name, assistant_id, keyword, keyword_type,
    reply_content, reply_type, priority, is_enabled, is_system, create_by, del_flag
) VALUES
    -- System built-in rules
    ('system-001', 'System: Greeting', NULL, 'hello', 'fuzzy',
     'Hello! How can I help you today?', 'TEXT', 100, TRUE, TRUE, 'system', '0'),

    ('system-002', 'System: Thanks', NULL, 'thank', 'fuzzy',
     'You are welcome! Is there anything else I can help you with?', 'TEXT', 90, TRUE, TRUE, 'system', '0'),

    -- User custom rules
    ('user-001', 'Product Inquiry', NULL, 'product', 'fuzzy',
     'Our products include: 1. Enterprise Edition 2. Professional Edition 3. Community Edition', 'TEXT', 50, TRUE, FALSE, 'admin', '0'),

    ('user-002', 'Price Query', NULL, 'price', 'fuzzy',
     'For pricing information, please visit our website or contact our sales team.', 'TEXT', 40, TRUE, FALSE, 'admin', '0'),

    ('user-003', 'Support Keyword', NULL, 'support@example\\.com', 'regex',
     'Please contact our support team at support@example.com', 'TEXT', 30, TRUE, FALSE, 'admin', '0'),

    ('user-004', 'Office Hours', NULL, 'office hours', 'exact',
     'Our office hours are Monday to Friday, 9:00 AM to 6:00 PM.', 'TEXT', 20, TRUE, FALSE, 'admin', '0');

-- ============================================================================
-- End of script
-- ============================================================================
