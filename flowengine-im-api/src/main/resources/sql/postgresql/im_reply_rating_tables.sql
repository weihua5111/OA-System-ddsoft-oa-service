-- ============================================================
-- FlowEngine IM模块 回复评价表结构脚本（PostgreSQL）
-- ============================================================
-- Version: v1.0
-- Date: 2026-05-10
-- Author: ChenWeihua
-- Description: DDL for im_reply_rating table
-- ============================================================

-- Create im_reply_rating table
CREATE TABLE IF NOT EXISTS im_reply_rating (
    rating_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    rating_type INTEGER NOT NULL,
    rating_content VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (rating_id),
    CONSTRAINT uk_rating_user_target UNIQUE (user_id, target_type, target_id)
);

-- Create indexes
CREATE INDEX IF NOT EXISTS idx_reply_rating_user_id ON im_reply_rating(user_id);
CREATE INDEX IF NOT EXISTS idx_reply_rating_target ON im_reply_rating(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_reply_rating_del_flag ON im_reply_rating(del_flag);
CREATE INDEX IF NOT EXISTS idx_reply_rating_type ON im_reply_rating(rating_type);

-- Add comments
COMMENT ON TABLE im_reply_rating IS 'IM Reply Rating Table';
COMMENT ON COLUMN im_reply_rating.rating_id IS 'Rating ID';
COMMENT ON COLUMN im_reply_rating.user_id IS 'User ID';
COMMENT ON COLUMN im_reply_rating.target_type IS 'Target type: AUTO_REPLY/ASSISTANT/WELCOME';
COMMENT ON COLUMN im_reply_rating.target_id IS 'Target ID';
COMMENT ON COLUMN im_reply_rating.rating_type IS 'Rating type: 1-LIKE, 2-DISLIKE';
COMMENT ON COLUMN im_reply_rating.rating_content IS 'Rating content (optional)';
COMMENT ON COLUMN im_reply_rating.create_by IS 'Creator';
COMMENT ON COLUMN im_reply_rating.create_time IS 'Create time';
COMMENT ON COLUMN im_reply_rating.update_by IS 'Updater';
COMMENT ON COLUMN im_reply_rating.update_time IS 'Update time';
COMMENT ON COLUMN im_reply_rating.del_flag IS 'Delete flag: 0-normal, 1-deleted';

-- Analyze table
ANALYZE im_reply_rating;
