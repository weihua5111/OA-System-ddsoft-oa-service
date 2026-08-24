-- ============================================================
-- Market模块 Gap补全 DDL 脚本
-- 创建时间: 2026-04-02
-- 说明: 公告、分类、贡献者、论坛帖子、排行榜相关表结构
-- ============================================================

-- market_notice 公告表
CREATE TABLE market_notice (
    id VARCHAR(32) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    title VARCHAR(200) NOT NULL,
    content TEXT,
    type VARCHAR(20) DEFAULT 'system', -- system-系统公告/policy-政策通知/guide-操作指南
    publish_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(10) DEFAULT 'published', -- published-已发布/draft-草稿
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

-- market_category 分类表
CREATE TABLE market_category (
    id VARCHAR(32) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    name VARCHAR(50) NOT NULL,
    module VARCHAR(20) NOT NULL, -- tender-招标/course-课程/book-图书/question-问答/wiki-百科/forum-论坛
    parent_id VARCHAR(32),
    sort_order INTEGER DEFAULT 0,
    order_count INTEGER DEFAULT 0,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

-- market_contributor 贡献者表
CREATE TABLE market_contributor (
    id VARCHAR(32) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    user_id VARCHAR(32) NOT NULL,
    user_name VARCHAR(50),
    avatar VARCHAR(255),
    module VARCHAR(20) NOT NULL, -- wiki-百科/answer-问答
    wiki_count INTEGER DEFAULT 0,
    answer_count INTEGER DEFAULT 0,
    total_edit INTEGER DEFAULT 0,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

-- market_forum_post 论坛帖子表
CREATE TABLE market_forum_post (
    id VARCHAR(32) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    title VARCHAR(200),
    content TEXT NOT NULL,
    category VARCHAR(20) NOT NULL, -- tech-技术交流/experience-经验分享/qa-问答/resource-资源共享
    user_id VARCHAR(32) NOT NULL,
    reply_count INTEGER DEFAULT 0,
    view_count INTEGER DEFAULT 0,
    like_count INTEGER DEFAULT 0,
    is_essence VARCHAR(1) DEFAULT '0', -- 0-否/1-是
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

-- market_forum_reply 论坛回复表
CREATE TABLE market_forum_reply (
    id VARCHAR(32) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    post_id VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    user_id VARCHAR(32) NOT NULL,
    like_count INTEGER DEFAULT 0,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

-- market_ranking 排行榜表
CREATE TABLE market_ranking (
    id VARCHAR(32) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    module VARCHAR(20) NOT NULL, -- book-图书/wiki-百科/answer-问答/contributor-贡献者
    type VARCHAR(20) NOT NULL, -- book/wiki/answer/contributor
    target_id VARCHAR(32) NOT NULL,
    target_name VARCHAR(100),
    rank_value INTEGER DEFAULT 0,
    period VARCHAR(10) DEFAULT 'all', -- all-总排行/week-本周/month-本月
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

-- ============================================================
-- 索引创建
-- ============================================================

-- 公告表索引
CREATE INDEX idx_notice_type ON market_notice(type);
CREATE INDEX idx_notice_publish ON market_notice(publish_time DESC);
CREATE INDEX idx_notice_status ON market_notice(status);
CREATE INDEX idx_notice_create ON market_notice(create_time DESC);

-- 分类表索引
CREATE INDEX idx_category_module ON market_category(module);
CREATE INDEX idx_category_parent ON market_category(parent_id);
CREATE INDEX idx_category_sort ON market_category(sort_order);

-- 贡献者表索引
CREATE INDEX idx_contributor_module ON market_contributor(module);
CREATE INDEX idx_contributor_user ON market_contributor(user_id);
CREATE INDEX idx_contributor_edit ON market_contributor(total_edit DESC);

-- 论坛帖子表索引
CREATE INDEX idx_forum_category ON market_forum_post(category);
CREATE INDEX idx_forum_user ON market_forum_post(user_id);
CREATE INDEX idx_forum_create ON market_forum_post(create_time DESC);
CREATE INDEX idx_forum_essence ON market_forum_post(is_essence);
CREATE INDEX idx_forum_view ON market_forum_post(view_count DESC);
CREATE INDEX idx_forum_reply ON market_forum_post(reply_count DESC);

-- 论坛回复表索引
CREATE INDEX idx_forum_reply_post ON market_forum_reply(post_id);
CREATE INDEX idx_forum_reply_user ON market_forum_reply(user_id);
CREATE INDEX idx_forum_reply_create ON market_forum_reply(create_time DESC);

-- 排行榜表索引
CREATE INDEX idx_ranking_module_type ON market_ranking(module, type);
CREATE INDEX idx_ranking_period ON market_ranking(period);
CREATE INDEX idx_ranking_value ON market_ranking(rank_value DESC);

-- ============================================================
-- 初始化数据
-- ============================================================

-- 插入示例公告数据
INSERT INTO market_notice (id, title, content, type, status, publish_time) VALUES
(gen_random_uuid()::text, '欢迎使用市场模块', '欢迎使用FlowEngine市场模块，祝您使用愉快！', 'system', 'published', NOW()),
(gen_random_uuid()::text, '系统升级通知', '系统将于本周日凌晨进行例行升级，届时服务将短暂中断。', 'system', 'published', NOW()),
(gen_random_uuid()::text, '新功能上线公告', '论坛功能已全新上线，快来体验吧！', 'guide', 'published', NOW());

-- 插入示例分类数据
INSERT INTO market_category (id, name, module, sort_order) VALUES
(gen_random_uuid()::text, '招标公告', 'tender', 1),
(gen_random_uuid()::text, '课程分类', 'course', 1),
(gen_random_uuid()::text, '图书分类', 'book', 1),
(gen_random_uuid()::text, '问答分类', 'question', 1),
(gen_random_uuid()::text, '百科分类', 'wiki', 1),
(gen_random_uuid()::text, '技术交流', 'forum', 1),
(gen_random_uuid()::text, '经验分享', 'forum', 2),
(gen_random_uuid()::text, '资源共享', 'forum', 3);

-- 插入示例论坛帖子数据
INSERT INTO market_forum_post (id, title, content, category, user_id, reply_count, view_count, is_essence) VALUES
(gen_random_uuid()::text, 'Spring Boot 4 新特性分享', '本文介绍了Spring Boot 4的主要新特性和升级指南...', 'tech', '1', 5, 100, '1'),
(gen_random_uuid()::text, 'Flowable工作流实战经验', '分享一些在实际项目中使用Flowable的经验和踩坑记录...', 'experience', '1', 3, 80, '0'),
(gen_random_uuid()::text, '优质资源推荐', '推荐一些学习资料和工具网站...', 'resource', '1', 10, 150, '0');

COMMENT ON TABLE market_notice IS '市场模块公告表';
COMMENT ON TABLE market_category IS '市场模块分类表';
COMMENT ON TABLE market_contributor IS '市场模块贡献者表';
COMMENT ON TABLE market_forum_post IS '市场模块论坛帖子表';
COMMENT ON TABLE market_forum_reply IS '市场模块论坛回复表';
COMMENT ON TABLE market_ranking IS '市场模块排行榜表';
