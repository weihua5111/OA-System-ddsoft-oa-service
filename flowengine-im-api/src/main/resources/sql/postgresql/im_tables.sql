-- ============================================================
-- FlowEngine IM模块 数据库表结构脚本（PostgreSQL）
-- ============================================================
-- 版本: v1.0
-- 日期: 2026-04-01
-- 编制人: FlowEngine AI
-- 说明: IM模块新增表的DDL
-- ============================================================

-- 如果表存在则删除（按依赖顺序）
DO $$ 
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_reply_content') THEN
        DROP TABLE im_reply_content CASCADE;
    END IF;
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_reply_rating') THEN
        DROP TABLE im_reply_rating CASCADE;
    END IF;
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_top_left_corner') THEN
        DROP TABLE im_top_left_corner CASCADE;
    END IF;
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_custom_list') THEN
        DROP TABLE im_custom_list CASCADE;
    END IF;
END $$;

-- ==================== 1. 自定义列表表 ====================

CREATE TABLE im_custom_list (
    custom_list_id VARCHAR(64) NOT NULL,
    photo VARCHAR(500),
    list_name VARCHAR(100) NOT NULL,
    custom_list_url VARCHAR(500),
    url_type INTEGER,
    url_content TEXT,
    authority_management VARCHAR(100),
    authority_management_content TEXT,
    num VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (custom_list_id)
);

-- ==================== 2. 角标定制表 ====================

CREATE TABLE im_top_left_corner (
    left_corner_id VARCHAR(64) NOT NULL,
    photo VARCHAR(500),
    left_corner_position VARCHAR(10),
    overall_arrangement VARCHAR(10),
    left_corner_url VARCHAR(500),
    url_type INTEGER,
    url_content TEXT,
    authority_management VARCHAR(100),
    authority_management_content TEXT,
    num VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (left_corner_id)
);

-- ==================== 3. 点赞/反对记录表 ====================

CREATE TABLE im_reply_rating (
    rating_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    rating_type INTEGER NOT NULL,
    rating_content VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (rating_id)
);

-- ==================== 4. 自动回复内容库表 ====================

CREATE TABLE im_reply_content (
    content_id VARCHAR(64) NOT NULL,
    assistant_id VARCHAR(64),
    content_title VARCHAR(200),
    content_body TEXT NOT NULL,
    content_type VARCHAR(20),
    content_tags VARCHAR(500),
    content_category VARCHAR(100),
    priority INTEGER DEFAULT 0,
    use_count INTEGER DEFAULT 0,
    like_count INTEGER DEFAULT 0,
    dislike_count INTEGER DEFAULT 0,
    is_enabled INTEGER DEFAULT 1,
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (content_id)
);

-- ==================== 5. 创建索引 ====================

CREATE INDEX idx_im_custom_list_create_by ON im_custom_list(create_by);
CREATE INDEX idx_im_custom_list_del_flag ON im_custom_list(del_flag);

CREATE INDEX idx_im_top_left_corner_create_by ON im_top_left_corner(create_by);
CREATE INDEX idx_im_top_left_corner_del_flag ON im_top_left_corner(del_flag);

CREATE INDEX idx_im_reply_rating_user_id ON im_reply_rating(user_id);
CREATE INDEX idx_im_reply_rating_target ON im_reply_rating(target_type, target_id);
CREATE INDEX idx_im_reply_rating_del_flag ON im_reply_rating(del_flag);

CREATE INDEX idx_im_reply_content_assistant_id ON im_reply_content(assistant_id);
CREATE INDEX idx_im_reply_content_category ON im_reply_content(content_category);
CREATE INDEX idx_im_reply_content_enabled ON im_reply_content(is_enabled);
CREATE INDEX idx_im_reply_content_del_flag ON im_reply_content(del_flag);

-- ==================== 6. 添加注释 ====================

COMMENT ON TABLE im_custom_list IS 'IM自定义列表表';
COMMENT ON COLUMN im_custom_list.custom_list_id IS '自定义列表ID';
COMMENT ON COLUMN im_custom_list.photo IS '头像';
COMMENT ON COLUMN im_custom_list.list_name IS '自定义名称';
COMMENT ON COLUMN im_custom_list.custom_list_url IS '微标接口地址';
COMMENT ON COLUMN im_custom_list.url_type IS '链接类型：1-菜单，2-应用，3-URL';
COMMENT ON COLUMN im_custom_list.url_content IS '链接内容';
COMMENT ON COLUMN im_custom_list.authority_management IS '权限配置';
COMMENT ON COLUMN im_custom_list.authority_management_content IS '权限配置内容';
COMMENT ON COLUMN im_custom_list.num IS '角标数量';
COMMENT ON COLUMN im_custom_list.create_by IS '创建人';
COMMENT ON COLUMN im_custom_list.create_time IS '创建时间';
COMMENT ON COLUMN im_custom_list.update_by IS '更新人';
COMMENT ON COLUMN im_custom_list.update_time IS '更新时间';
COMMENT ON COLUMN im_custom_list.del_flag IS '删除标志';

COMMENT ON TABLE im_top_left_corner IS 'IM角标定制表';
COMMENT ON COLUMN im_top_left_corner.left_corner_id IS '角标ID';
COMMENT ON COLUMN im_top_left_corner.photo IS '头像/图标';
COMMENT ON COLUMN im_top_left_corner.left_corner_position IS '位置：1-上，2-下';
COMMENT ON COLUMN im_top_left_corner.overall_arrangement IS '选择布局：1-上下结构，2-左右结构，3-单窗';
COMMENT ON COLUMN im_top_left_corner.left_corner_url IS '微标接口地址';
COMMENT ON COLUMN im_top_left_corner.url_type IS '链接类型';
COMMENT ON COLUMN im_top_left_corner.url_content IS '链接内容';
COMMENT ON COLUMN im_top_left_corner.authority_management IS '权限配置';
COMMENT ON COLUMN im_top_left_corner.authority_management_content IS '权限内容';
COMMENT ON COLUMN im_top_left_corner.num IS '角标数量';
COMMENT ON COLUMN im_top_left_corner.create_by IS '创建人';
COMMENT ON COLUMN im_top_left_corner.create_time IS '创建时间';
COMMENT ON COLUMN im_top_left_corner.update_by IS '更新人';
COMMENT ON COLUMN im_top_left_corner.update_time IS '更新时间';
COMMENT ON COLUMN im_top_left_corner.del_flag IS '删除标志';

COMMENT ON TABLE im_reply_rating IS 'IM点赞/反对记录表';
COMMENT ON COLUMN im_reply_rating.rating_id IS '评价ID';
COMMENT ON COLUMN im_reply_rating.user_id IS '评价用户ID';
COMMENT ON COLUMN im_reply_rating.target_type IS '目标类型';
COMMENT ON COLUMN im_reply_rating.target_id IS '目标ID';
COMMENT ON COLUMN im_reply_rating.rating_type IS '评价类型：1-点赞，2-反对';
COMMENT ON COLUMN im_reply_rating.rating_content IS '评价内容';
COMMENT ON COLUMN im_reply_rating.create_by IS '创建人';
COMMENT ON COLUMN im_reply_rating.create_time IS '创建时间';
COMMENT ON COLUMN im_reply_rating.update_by IS '更新人';
COMMENT ON COLUMN im_reply_rating.update_time IS '更新时间';
COMMENT ON COLUMN im_reply_rating.del_flag IS '删除标志';

COMMENT ON TABLE im_reply_content IS 'IM自动回复内容库表';
COMMENT ON COLUMN im_reply_content.content_id IS '内容ID';
COMMENT ON COLUMN im_reply_content.assistant_id IS '小助理ID';
COMMENT ON COLUMN im_reply_content.content_title IS '内容标题';
COMMENT ON COLUMN im_reply_content.content_body IS '内容主体';
COMMENT ON COLUMN im_reply_content.content_type IS '内容类型';
COMMENT ON COLUMN im_reply_content.content_tags IS '内容标签';
COMMENT ON COLUMN im_reply_content.content_category IS '内容分类';
COMMENT ON COLUMN im_reply_content.priority IS '优先级';
COMMENT ON COLUMN im_reply_content.use_count IS '使用次数';
COMMENT ON COLUMN im_reply_content.like_count IS '点赞数';
COMMENT ON COLUMN im_reply_content.dislike_count IS '反对数';
COMMENT ON COLUMN im_reply_content.is_enabled IS '是否启用';
COMMENT ON COLUMN im_reply_content.create_by IS '创建人';
COMMENT ON COLUMN im_reply_content.create_time IS '创建时间';
COMMENT ON COLUMN im_reply_content.update_by IS '更新人';
COMMENT ON COLUMN im_reply_content.update_time IS '更新时间';
COMMENT ON COLUMN im_reply_content.del_flag IS '删除标志';

-- ==================== 7. 分析表 ====================

ANALYZE im_custom_list;
ANALYZE im_top_left_corner;
ANALYZE im_reply_rating;
ANALYZE im_reply_content;
