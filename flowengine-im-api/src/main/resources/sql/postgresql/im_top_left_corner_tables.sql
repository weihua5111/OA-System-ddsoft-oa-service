-- ============================================================
-- FlowEngine IM Corner UI Customization Table DDL (PostgreSQL)
-- ============================================================
-- Version: v1.0
-- Date: 2026-05-10
-- Author: FlowEngine
-- Description: IM corner UI customization table for top-left corner features
-- ============================================================

-- Drop table if exists
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_top_left_corner') THEN
        DROP TABLE im_top_left_corner CASCADE;
    END IF;
END $$;

-- Create im_top_left_corner table
CREATE TABLE im_top_left_corner (
    id                    BIGSERIAL PRIMARY KEY,
    user_id               BIGINT NOT NULL,
    corner_name           VARCHAR(100),
    photo                 VARCHAR(500),
    corner_position       VARCHAR(20) DEFAULT 'TOP_LEFT',
    corner_type           VARCHAR(20) DEFAULT 'LINK',
    corner_url            VARCHAR(500),
    url_type              VARCHAR(20) DEFAULT 'LINK',
    url_content           VARCHAR(500),
    corner_order          INTEGER DEFAULT 0,
    is_enabled            BOOLEAN DEFAULT TRUE,
    show_condition         VARCHAR(200),
    start_time            TIMESTAMP WITH TIME ZONE,
    end_time              TIMESTAMP WITH TIME ZONE,
    click_count           INTEGER DEFAULT 0,
    show_count            INTEGER DEFAULT 0,
    create_by             VARCHAR(64),
    create_time           TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by             VARCHAR(64),
    update_time           TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag              VARCHAR(1) DEFAULT '0',
    remark                VARCHAR(500)
);

-- Create indexes
CREATE INDEX idx_corner_user_id ON im_top_left_corner(user_id);
CREATE INDEX idx_corner_enabled ON im_top_left_corner(is_enabled);
CREATE INDEX idx_corner_position ON im_top_left_corner(corner_position);
CREATE INDEX idx_corner_time ON im_top_left_corner(start_time, end_time);
CREATE INDEX idx_corner_order ON im_top_left_corner(corner_order);
CREATE INDEX idx_corner_del_flag ON im_top_left_corner(del_flag);

-- Add comments
COMMENT ON TABLE im_top_left_corner IS 'IM Corner UI Customization Table';
COMMENT ON COLUMN im_top_left_corner.id IS 'Primary key';
COMMENT ON COLUMN im_top_left_corner.user_id IS 'Owner user ID';
COMMENT ON COLUMN im_top_left_corner.corner_name IS 'Corner name';
COMMENT ON COLUMN im_top_left_corner.photo IS 'Icon URL';
COMMENT ON COLUMN im_top_left_corner.corner_position IS 'Corner position: TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT';
COMMENT ON COLUMN im_top_left_corner.corner_type IS 'Corner type: LINK, MINIPROGRAM, H5, NATIVE';
COMMENT ON COLUMN im_top_left_corner.corner_url IS 'Click jump URL';
COMMENT ON COLUMN im_top_left_corner.url_type IS 'URL type: LINK, MINIPROGRAM, H5, NATIVE';
COMMENT ON COLUMN im_top_left_corner.url_content IS 'Miniprogram original ID / H5 page path / etc';
COMMENT ON COLUMN im_top_left_corner.corner_order IS 'Display order';
COMMENT ON COLUMN im_top_left_corner.is_enabled IS 'Is enabled';
COMMENT ON COLUMN im_top_left_corner.show_condition IS 'Show condition (JSON format)';
COMMENT ON COLUMN im_top_left_corner.start_time IS 'Start display time';
COMMENT ON COLUMN im_top_left_corner.end_time IS 'End display time';
COMMENT ON COLUMN im_top_left_corner.click_count IS 'Click count';
COMMENT ON COLUMN im_top_left_corner.show_count IS 'Show count';
COMMENT ON COLUMN im_top_left_corner.create_by IS 'Creator';
COMMENT ON COLUMN im_top_left_corner.create_time IS 'Create time';
COMMENT ON COLUMN im_top_left_corner.update_by IS 'Updater';
COMMENT ON COLUMN im_top_left_corner.update_time IS 'Update time';
COMMENT ON COLUMN im_top_left_corner.del_flag IS 'Delete flag';
COMMENT ON COLUMN im_top_left_corner.remark IS 'Remark';

-- Analyze table
ANALYZE im_top_left_corner;
