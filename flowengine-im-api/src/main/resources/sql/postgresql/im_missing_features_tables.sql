-- ============================================================
-- FlowEngine IM模块 缺失功能数据库表结构脚本（PostgreSQL）
-- ============================================================
-- 版本: v2.0
-- 日期: 2026-04-01
-- 编制人: FlowEngine AI
-- 说明: IM模块缺失功能（消息搜索、快速应用、热点缓存、消息评价）的DDL
-- ============================================================

-- 如果表存在则删除（按依赖顺序）
DO $$ 
BEGIN
    -- 1. 先删除可能存在的视图
    DROP VIEW IF EXISTS v_im_message_search_fulltext CASCADE;
    
    -- 2. 删除评价相关表
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_reply_rating') THEN
        DROP TABLE im_reply_rating CASCADE;
    END IF;
    
    -- 3. 删除回复内容表
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_reply_content') THEN
        DROP TABLE im_reply_content CASCADE;
    END IF;
    
    -- 4. 删除搜索历史表
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_message_search_history') THEN
        DROP TABLE im_message_search_history CASCADE;
    END IF;
    
    -- 5. 删除快速应用表
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_group_quick_app') THEN
        DROP TABLE im_group_quick_app CASCADE;
    END IF;
    
    -- 6. 删除热点缓存表
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_hotspot_cache') THEN
        DROP TABLE im_hotspot_cache CASCADE;
    END IF;
END $$;

-- ==================== 1. 消息搜索历史表 ====================

CREATE TABLE im_message_search_history (
    search_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    search_keyword VARCHAR(500) NOT NULL,
    search_type VARCHAR(20),
    session_id VARCHAR(64),
    session_type VARCHAR(20),
    result_count INTEGER DEFAULT 0,
    search_duration BIGINT DEFAULT 0,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (search_id)
);

COMMENT ON TABLE im_message_search_history IS 'IM消息搜索历史表';
COMMENT ON COLUMN im_message_search_history.search_id IS '搜索ID';
COMMENT ON COLUMN im_message_search_history.user_id IS '搜索用户ID';
COMMENT ON COLUMN im_message_search_history.search_keyword IS '搜索关键词';
COMMENT ON COLUMN im_message_search_history.search_type IS '搜索类型：keyword-关键词，user-用户，file-文件';
COMMENT ON COLUMN im_message_search_history.session_id IS '关联会话ID';
COMMENT ON COLUMN im_message_search_history.session_type IS '会话类型：private-私聊，group-群聊';
COMMENT ON COLUMN im_message_search_history.result_count IS '搜索结果数量';
COMMENT ON COLUMN im_message_search_history.search_duration IS '搜索耗时（毫秒）';
COMMENT ON COLUMN im_message_search_history.create_time IS '搜索时间';
COMMENT ON COLUMN im_message_search_history.del_flag IS '删除标志';

-- ==================== 2. 群组快速应用表 ====================

CREATE TABLE im_group_quick_app (
    quick_app_id VARCHAR(64) NOT NULL,
    group_id VARCHAR(64) NOT NULL,
    app_name VARCHAR(100) NOT NULL,
    app_icon VARCHAR(500),
    app_url VARCHAR(500),
    app_type VARCHAR(20),
    app_config TEXT,
    display_order INTEGER DEFAULT 0,
    is_enabled INTEGER DEFAULT 1,
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (quick_app_id)
);

COMMENT ON TABLE im_group_quick_app IS 'IM群组快速应用表';
COMMENT ON COLUMN im_group_quick_app.quick_app_id IS '快速应用ID';
COMMENT ON COLUMN im_group_quick_app.group_id IS '群组ID';
COMMENT ON COLUMN im_group_quick_app.app_name IS '应用名称';
COMMENT ON COLUMN im_group_quick_app.app_icon IS '应用图标URL';
COMMENT ON COLUMN im_group_quick_app.app_url IS '应用链接URL';
COMMENT ON COLUMN im_group_quick_app.app_type IS '应用类型：menu-菜单，app-应用，url-链接';
COMMENT ON COLUMN im_group_quick_app.app_config IS '应用配置JSON';
COMMENT ON COLUMN im_group_quick_app.display_order IS '显示顺序';
COMMENT ON COLUMN im_group_quick_app.is_enabled IS '是否启用';
COMMENT ON COLUMN im_group_quick_app.create_by IS '创建人';
COMMENT ON COLUMN im_group_quick_app.create_time IS '创建时间';
COMMENT ON COLUMN im_group_quick_app.update_by IS '更新人';
COMMENT ON COLUMN im_group_quick_app.update_time IS '更新时间';
COMMENT ON COLUMN im_group_quick_app.del_flag IS '删除标志';

-- ==================== 3. 热点缓存表 ====================

CREATE TABLE im_hotspot_cache (
    hotspot_id VARCHAR(64) NOT NULL,
    cache_key VARCHAR(255) NOT NULL,
    cache_value TEXT NOT NULL,
    cache_type VARCHAR(50),
    hit_count BIGINT DEFAULT 0,
    last_access_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    access_history TEXT,
    expire_time TIMESTAMP,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (hotspot_id),
    UNIQUE (cache_key)
);

COMMENT ON TABLE im_hotspot_cache IS 'IM热点缓存表';
COMMENT ON COLUMN im_hotspot_cache.hotspot_id IS '热点ID';
COMMENT ON COLUMN im_hotspot_cache.cache_key IS '缓存键';
COMMENT ON COLUMN im_hotspot_cache.cache_value IS '缓存值';
COMMENT ON COLUMN im_hotspot_cache.cache_type IS '缓存类型：reply-自动回复，tip-消息补全，welcome-欢迎词';
COMMENT ON COLUMN im_hotspot_cache.hit_count IS '访问次数';
COMMENT ON COLUMN im_hotspot_cache.last_access_time IS '最后访问时间';
COMMENT ON COLUMN im_hotspot_cache.access_history IS '访问历史JSON';
COMMENT ON COLUMN im_hotspot_cache.expire_time IS '过期时间';
COMMENT ON COLUMN im_hotspot_cache.create_time IS '创建时间';
COMMENT ON COLUMN im_hotspot_cache.update_time IS '更新时间';
COMMENT ON COLUMN im_hotspot_cache.del_flag IS '删除标志';

-- ==================== 4. 评价记录表（升级版） ====================

CREATE TABLE im_reply_rating (
    rating_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    rating_type INTEGER NOT NULL,
    rating_content VARCHAR(500),
    rating_tags VARCHAR(500),
    rating_score DECIMAL(3, 2),
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (rating_id)
);

COMMENT ON TABLE im_reply_rating IS 'IM点赞/反对/评分记录表';
COMMENT ON COLUMN im_reply_rating.rating_id IS '评价ID';
COMMENT ON COLUMN im_reply_rating.user_id IS '评价用户ID';
COMMENT ON COLUMN im_reply_rating.target_type IS '目标类型：reply-自动回复，assistant-小助手';
COMMENT ON COLUMN im_reply_rating.target_id IS '目标ID';
COMMENT ON COLUMN im_reply_rating.rating_type IS '评价类型：1-点赞，2-反对，3-五星好评，4-一般，5-差评';
COMMENT ON COLUMN im_reply_rating.rating_content IS '评价内容';
COMMENT ON COLUMN im_reply_rating.rating_tags IS '评价标签：accurate-准确，fast-快速，helpful-有帮助';
COMMENT ON COLUMN im_reply_rating.rating_score IS '评价分数（0-5分）';
COMMENT ON COLUMN im_reply_rating.create_by IS '创建人';
COMMENT ON COLUMN im_reply_rating.create_time IS '创建时间';
COMMENT ON COLUMN im_reply_rating.update_by IS '更新人';
COMMENT ON COLUMN im_reply_rating.update_time IS '更新时间';
COMMENT ON COLUMN im_reply_rating.del_flag IS '删除标志';

-- ==================== 5. 自动回复内容库表（升级版） ====================

CREATE TABLE im_reply_content (
    content_id VARCHAR(64) NOT NULL,
    assistant_id VARCHAR(64),
    content_title VARCHAR(200),
    content_body TEXT NOT NULL,
    content_type VARCHAR(20),
    content_tags VARCHAR(500),
    content_category VARCHAR(100),
    keywords VARCHAR(1000),
    priority INTEGER DEFAULT 0,
    use_count INTEGER DEFAULT 0,
    like_count INTEGER DEFAULT 0,
    dislike_count INTEGER DEFAULT 0,
    avg_score DECIMAL(3, 2) DEFAULT 0,
    total_score DECIMAL(10, 2) DEFAULT 0,
    rating_count INTEGER DEFAULT 0,
    is_enabled INTEGER DEFAULT 1,
    is_hotspot INTEGER DEFAULT 0,
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    PRIMARY KEY (content_id)
);

COMMENT ON TABLE im_reply_content IS 'IM自动回复内容库表';
COMMENT ON COLUMN im_reply_content.content_id IS '内容ID';
COMMENT ON COLUMN im_reply_content.assistant_id IS '小助理ID';
COMMENT ON COLUMN im_reply_content.content_title IS '内容标题';
COMMENT ON COLUMN im_reply_content.content_body IS '内容主体';
COMMENT ON COLUMN im_reply_content.content_type IS '内容类型：text-文本，image-图片，file-文件，card-卡片';
COMMENT ON COLUMN im_reply_content.content_tags IS '内容标签';
COMMENT ON COLUMN im_reply_content.content_category IS '内容分类';
COMMENT ON COLUMN im_reply_content.keywords IS '关键词列表';
COMMENT ON COLUMN im_reply_content.priority IS '优先级';
COMMENT ON COLUMN im_reply_content.use_count IS '使用次数';
COMMENT ON COLUMN im_reply_content.like_count IS '点赞数';
COMMENT ON COLUMN im_reply_content.dislike_count IS '反对数';
COMMENT ON COLUMN im_reply_content.avg_score IS '平均评分';
COMMENT ON COLUMN im_reply_content.total_score IS '总分';
COMMENT ON COLUMN im_reply_content.rating_count IS '评分次数';
COMMENT ON COLUMN im_reply_content.is_enabled IS '是否启用';
COMMENT ON COLUMN im_reply_content.is_hotspot IS '是否热点';
COMMENT ON COLUMN im_reply_content.create_by IS '创建人';
COMMENT ON COLUMN im_reply_content.create_time IS '创建时间';
COMMENT ON COLUMN im_reply_content.update_by IS '更新人';
COMMENT ON COLUMN im_reply_content.update_time IS '更新时间';
COMMENT ON COLUMN im_reply_content.del_flag IS '删除标志';

-- ==================== 6. 创建索引 ====================

-- 搜索历史表索引
CREATE INDEX idx_im_search_history_user_id ON im_message_search_history(user_id);
CREATE INDEX idx_im_search_history_keyword ON im_message_search_history(search_keyword);
CREATE INDEX idx_im_search_history_create_time ON im_message_search_history(create_time DESC);
CREATE INDEX idx_im_search_history_del_flag ON im_message_search_history(del_flag);

-- 群组快速应用表索引
CREATE INDEX idx_im_quick_app_group_id ON im_group_quick_app(group_id);
CREATE INDEX idx_im_quick_app_enabled ON im_group_quick_app(is_enabled);
CREATE INDEX idx_im_quick_app_order ON im_group_quick_app(group_id, display_order);
CREATE INDEX idx_im_quick_app_del_flag ON im_group_quick_app(del_flag);

-- 热点缓存表索引
CREATE INDEX idx_im_hotspot_cache_key ON im_hotspot_cache(cache_key);
CREATE INDEX idx_im_hotspot_cache_type ON im_hotspot_cache(cache_type);
CREATE INDEX idx_im_hotspot_cache_hit_count ON im_hotspot_cache(hit_count DESC);
CREATE INDEX idx_im_hotspot_cache_access_time ON im_hotspot_cache(last_access_time DESC);
CREATE INDEX idx_im_hotspot_cache_expire ON im_hotspot_cache(expire_time);
CREATE INDEX idx_im_hotspot_cache_del_flag ON im_hotspot_cache(del_flag);

-- 评价记录表索引
CREATE INDEX idx_im_rating_user_id ON im_reply_rating(user_id);
CREATE INDEX idx_im_rating_target ON im_reply_rating(target_type, target_id);
CREATE INDEX idx_im_rating_type ON im_reply_rating(rating_type);
CREATE INDEX idx_im_rating_create_time ON im_reply_rating(create_time DESC);
CREATE INDEX idx_im_rating_del_flag ON im_reply_rating(del_flag);

-- 回复内容表索引（新增关键词索引）
CREATE INDEX idx_im_reply_content_assistant_id ON im_reply_content(assistant_id);
CREATE INDEX idx_im_reply_content_category ON im_reply_content(content_category);
CREATE INDEX idx_im_reply_content_keywords ON im_reply_content(keywords);
CREATE INDEX idx_im_reply_content_enabled ON im_reply_content(is_enabled);
CREATE INDEX idx_im_reply_content_hotspot ON im_reply_content(is_hotspot);
CREATE INDEX idx_im_reply_content_priority ON im_reply_content(priority DESC);
CREATE INDEX idx_im_reply_content_use_count ON im_reply_content(use_count DESC);
CREATE INDEX idx_im_reply_content_avg_score ON im_reply_content(avg_score DESC);
CREATE INDEX idx_im_reply_content_del_flag ON im_reply_content(del_flag);

-- ==================== 7. 创建全文搜索索引（PostgreSQL） ====================

-- 消息内容全文搜索索引（如果im_msg_content表存在）
DO $$ 
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_msg_content') THEN
        -- 为消息内容创建全文搜索索引（使用简单配置，支持中英文）
        CREATE INDEX IF NOT EXISTS idx_im_msg_content_fts ON im_msg_content 
            USING gin(to_tsvector('simple', coalesce(content, '')));
        
        -- 为消息ID创建索引（用于消息搜索）
        CREATE INDEX IF NOT EXISTS idx_im_msg_content_msg_id ON im_msg_content (msg_id);
    END IF;
END $$;

-- ==================== 8. 分析表 ====================

ANALYZE im_message_search_history;
ANALYZE im_group_quick_app;
ANALYZE im_hotspot_cache;
ANALYZE im_reply_rating;
ANALYZE im_reply_content;
