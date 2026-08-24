-- =============================================
-- FlowEngine 社区模块数据库表结构
-- 版本: 1.0
-- 创建时间: 2026-04-07
-- 描述: 社区问答、微博、作品集功能相关表结构
-- =============================================

-- 1. 问答问题表
CREATE TABLE IF NOT EXISTS community_question (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_question'::regclass),
    title           VARCHAR(200) NOT NULL COMMENT '问题标题',
    content         TEXT NOT NULL COMMENT '问题内容',
    category        VARCHAR(50) COMMENT '问题分类',
    tags            VARCHAR(500) COMMENT '标签列表（逗号分隔）',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    user_avatar     VARCHAR(500) COMMENT '用户头像',
    status          VARCHAR(20) NOT NULL DEFAULT 'open' COMMENT '问题状态：open-开放 closed-已关闭',
    view_count      INTEGER NOT NULL DEFAULT 0 COMMENT '浏览数量',
    answer_count    INTEGER NOT NULL DEFAULT 0 COMMENT '回答数量',
    like_count      INTEGER NOT NULL DEFAULT 0 COMMENT '点赞数量',
    collect_count   INTEGER NOT NULL DEFAULT 0 COMMENT '收藏数量',
    has_accepted    VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否已采纳答案：0-否 1-是',
    top_flag        VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
    elite_flag      VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否精华：0-否 1-是',
    audit_status    VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '审核状态：0-待审核 1-通过 2-驳回',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_question IS '问答问题表';
COMMENT ON COLUMN community_question.title IS '问题标题';
COMMENT ON COLUMN community_question.content IS '问题内容';
COMMENT ON COLUMN community_question.category IS '问题分类';
COMMENT ON COLUMN community_question.tags IS '标签列表';
COMMENT ON COLUMN community_question.user_id IS '用户ID';
COMMENT ON COLUMN community_question.user_name IS '用户名称';
COMMENT ON COLUMN community_question.status IS '问题状态';
COMMENT ON COLUMN community_question.view_count IS '浏览数量';
COMMENT ON COLUMN community_question.answer_count IS '回答数量';
COMMENT ON COLUMN community_question.like_count IS '点赞数量';
COMMENT ON COLUMN community_question.collect_count IS '收藏数量';

-- 2. 问答回答表
CREATE TABLE IF NOT EXISTS community_answer (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_answer'::regclass),
    question_id     BIGINT NOT NULL COMMENT '问题ID',
    content         TEXT NOT NULL COMMENT '回答内容',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    user_avatar     VARCHAR(500) COMMENT '用户头像',
    like_count      INTEGER NOT NULL DEFAULT 0 COMMENT '点赞数量',
    comment_count   INTEGER NOT NULL DEFAULT 0 COMMENT '评论数量',
    is_accepted     VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否被采纳：0-否 1-是',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_answer IS '问答回答表';
COMMENT ON COLUMN community_answer.question_id IS '问题ID';
COMMENT ON COLUMN community_answer.content IS '回答内容';
COMMENT ON COLUMN community_answer.is_accepted IS '是否被采纳';

-- 3. 问答点赞表
CREATE TABLE IF NOT EXISTS community_question_like (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_question_like'::regclass),
    question_id     BIGINT NOT NULL COMMENT '问题ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_question_like IS '问答点赞表';

-- 4. 问答收藏表
CREATE TABLE IF NOT EXISTS community_question_collect (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_question_collect'::regclass),
    question_id     BIGINT NOT NULL COMMENT '问题ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_question_collect IS '问答收藏表';

-- 5. 微博表
CREATE TABLE IF NOT EXISTS community_microblog (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('seq_community_microblog'::regclass),
    content             TEXT NOT NULL COMMENT '微博内容',
    images              VARCHAR(2000) COMMENT '图片URL列表（逗号分隔）',
    video_url           VARCHAR(500) COMMENT '视频URL',
    location            VARCHAR(200) COMMENT '位置信息',
    user_id             BIGINT NOT NULL COMMENT '用户ID',
    user_name           VARCHAR(100) COMMENT '用户名称',
    user_avatar         VARCHAR(500) COMMENT '用户头像',
    forward_id          BIGINT COMMENT '转发原微博ID',
    original_content    TEXT COMMENT '原微博内容',
    like_count          INTEGER NOT NULL DEFAULT 0 COMMENT '点赞数量',
    comment_count       INTEGER NOT NULL DEFAULT 0 COMMENT '评论数量',
    forward_count       INTEGER NOT NULL DEFAULT 0 COMMENT '转发数量',
    view_count          INTEGER NOT NULL DEFAULT 0 COMMENT '阅读数量',
    status              VARCHAR(20) NOT NULL DEFAULT 'published' COMMENT '状态：published-已发布 draft-草稿 deleted-已删除',
    top_flag            VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
    is_public           VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '是否公开：0-私密 1-公开',
    audit_status        VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '审核状态：0-待审核 1-通过 2-驳回',
    create_by           VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by           VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag            CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code         VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_microblog IS '微博表';
COMMENT ON COLUMN community_microblog.content IS '微博内容';
COMMENT ON COLUMN community_microblog.images IS '图片URL列表';
COMMENT ON COLUMN community_microblog.forward_id IS '转发原微博ID';

-- 6. 微博评论表
CREATE TABLE IF NOT EXISTS community_microblog_comment (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_microblog_comment'::regclass),
    microblog_id    BIGINT NOT NULL COMMENT '微博ID',
    content         VARCHAR(500) NOT NULL COMMENT '评论内容',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    user_avatar     VARCHAR(500) COMMENT '用户头像',
    reply_id        BIGINT COMMENT '回复ID（回复某条评论）',
    reply_user_name VARCHAR(100) COMMENT '回复用户名',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_microblog_comment IS '微博评论表';
COMMENT ON COLUMN community_microblog_comment.microblog_id IS '微博ID';
COMMENT ON COLUMN community_microblog_comment.reply_id IS '回复ID';

-- 7. 微博点赞表
CREATE TABLE IF NOT EXISTS community_microblog_like (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_microblog_like'::regclass),
    microblog_id    BIGINT NOT NULL COMMENT '微博ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_microblog_like IS '微博点赞表';

-- 8. 微博转发表
CREATE TABLE IF NOT EXISTS community_microblog_forward (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_microblog_forward'::regclass),
    original_id     BIGINT NOT NULL COMMENT '原微博ID',
    forward_id      BIGINT NOT NULL COMMENT '转发微博ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    reason          VARCHAR(500) COMMENT '转发理由',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_microblog_forward IS '微博转发表';

-- 9. 作品集表
CREATE TABLE IF NOT EXISTS community_collected_works (
    id                  BIGINT PRIMARY KEY DEFAULT nextval('seq_community_collected_works'::regclass),
    title               VARCHAR(100) NOT NULL COMMENT '作品集标题',
    cover_image         VARCHAR(500) COMMENT '封面图片',
    description         VARCHAR(500) COMMENT '作品简介',
    category            VARCHAR(50) COMMENT '分类：小说/散文/诗歌/技术文档/其他',
    tags                VARCHAR(500) COMMENT '标签列表（逗号分隔）',
    user_id             BIGINT NOT NULL COMMENT '用户ID',
    user_name           VARCHAR(100) COMMENT '用户名称',
    user_avatar         VARCHAR(500) COMMENT '用户头像',
    item_count          INTEGER NOT NULL DEFAULT 0 COMMENT '作品数量',
    view_count          INTEGER NOT NULL DEFAULT 0 COMMENT '阅读数量',
    collect_count       INTEGER NOT NULL DEFAULT 0 COMMENT '收藏数量',
    like_count          INTEGER NOT NULL DEFAULT 0 COMMENT '点赞数量',
    score_avg           DECIMAL(3,2) NOT NULL DEFAULT 0.00 COMMENT '平均评分',
    score_count         INTEGER NOT NULL DEFAULT 0 COMMENT '评分人数',
    word_count          INTEGER NOT NULL DEFAULT 0 COMMENT '总字数',
    status              VARCHAR(20) NOT NULL DEFAULT 'draft' COMMENT '状态：draft-草稿 published-已发布',
    is_public           VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '是否公开：0-私密 1-公开',
    is_recommend        VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否推荐：0-否 1-是',
    top_flag            VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
    audit_status        VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '审核状态：0-待审核 1-通过 2-驳回',
    create_by           VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by           VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag            CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code         VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_collected_works IS '作品集表';
COMMENT ON COLUMN community_collected_works.title IS '作品集标题';
COMMENT ON COLUMN community_collected_works.cover_image IS '封面图片';
COMMENT ON COLUMN community_collected_works.item_count IS '作品数量';
COMMENT ON COLUMN community_collected_works.score_avg IS '平均评分';

-- 10. 作品集作品表
CREATE TABLE IF NOT EXISTS community_collected_works_item (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_collected_works_item'::regclass),
    works_id        BIGINT NOT NULL COMMENT '作品集ID',
    title           VARCHAR(100) NOT NULL COMMENT '作品标题',
    content         TEXT COMMENT '作品内容',
    cover_image     VARCHAR(500) COMMENT '作品封面',
    description     VARCHAR(500) COMMENT '作品简介',
    sort_order      INTEGER DEFAULT 0 COMMENT '章节序号',
    word_count      INTEGER NOT NULL DEFAULT 0 COMMENT '字数',
    view_count      INTEGER NOT NULL DEFAULT 0 COMMENT '阅读数量',
    like_count      INTEGER NOT NULL DEFAULT 0 COMMENT '点赞数量',
    comment_count   INTEGER NOT NULL DEFAULT 0 COMMENT '评论数量',
    status          VARCHAR(20) NOT NULL DEFAULT 'draft' COMMENT '状态：draft-草稿 published-已发布',
    is_free         VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '是否免费：0-付费 1-免费',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_collected_works_item IS '作品集作品表';
COMMENT ON COLUMN community_collected_works_item.works_id IS '作品集ID';
COMMENT ON COLUMN community_collected_works_item.title IS '作品标题';

-- 11. 作品集点赞表
CREATE TABLE IF NOT EXISTS community_collected_works_like (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_collected_works_like'::regclass),
    works_id        BIGINT NOT NULL COMMENT '作品集ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    score           DECIMAL(3,2) DEFAULT 5.00 COMMENT '评分（1-5）',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_collected_works_like IS '作品集点赞表';

-- 12. 作品集收藏表
CREATE TABLE IF NOT EXISTS community_collected_works_collect (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_collected_works_collect'::regclass),
    works_id        BIGINT NOT NULL COMMENT '作品集ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_collected_works_collect IS '作品集收藏表';

-- ==================== 索引 ====================

-- 问答问题表索引
CREATE INDEX idx_question_user_id ON community_question(user_id);
CREATE INDEX idx_question_status ON community_question(status);
CREATE INDEX idx_question_category ON community_question(category);
CREATE INDEX idx_question_create_time ON community_question(create_time DESC);

-- 问答回答表索引
CREATE INDEX idx_answer_question_id ON community_answer(question_id);
CREATE INDEX idx_answer_user_id ON community_answer(user_id);
CREATE INDEX idx_answer_is_accepted ON community_answer(is_accepted);

-- 问答点赞表索引
CREATE INDEX idx_question_like_question_user ON community_question_like(question_id, user_id);

-- 问答收藏表索引
CREATE INDEX idx_question_collect_question_user ON community_question_collect(question_id, user_id);

-- 微博表索引
CREATE INDEX idx_microblog_user_id ON community_microblog(user_id);
CREATE INDEX idx_microblog_forward_id ON community_microblog(forward_id);
CREATE INDEX idx_microblog_status ON community_microblog(status);
CREATE INDEX idx_microblog_create_time ON community_microblog(create_time DESC);

-- 微博评论表索引
CREATE INDEX idx_microblog_comment_microblog_id ON community_microblog_comment(microblog_id);
CREATE INDEX idx_microblog_comment_user_id ON community_microblog_comment(user_id);

-- 微博点赞表索引
CREATE INDEX idx_microblog_like_microblog_user ON community_microblog_like(microblog_id, user_id);

-- 微博转发表索引
CREATE INDEX idx_microblog_forward_original ON community_microblog_forward(original_id);
CREATE INDEX idx_microblog_forward_forward ON community_microblog_forward(forward_id);

-- 作品集表索引
CREATE INDEX idx_collected_works_user_id ON community_collected_works(user_id);
CREATE INDEX idx_collected_works_status ON community_collected_works(status);
CREATE INDEX idx_collected_works_category ON community_collected_works(category);
CREATE INDEX idx_collected_works_create_time ON community_collected_works(create_time DESC);

-- 作品集作品表索引
CREATE INDEX idx_collected_works_item_works_id ON community_collected_works_item(works_id);
CREATE INDEX idx_collected_works_item_sort_order ON community_collected_works_item(sort_order);

-- 作品集点赞表索引
CREATE INDEX idx_collected_works_like_works_user ON community_collected_works_like(works_id, user_id);

-- 作品集收藏表索引
CREATE INDEX idx_collected_works_collect_works_user ON community_collected_works_collect(works_id, user_id);

-- ==================== 序列 ====================

CREATE SEQUENCE IF NOT EXISTS seq_community_question;
CREATE SEQUENCE IF NOT EXISTS seq_community_answer;
CREATE SEQUENCE IF NOT EXISTS seq_community_question_like;
CREATE SEQUENCE IF NOT EXISTS seq_community_question_collect;
CREATE SEQUENCE IF NOT EXISTS seq_community_microblog;
CREATE SEQUENCE IF NOT EXISTS seq_community_microblog_comment;
CREATE SEQUENCE IF NOT EXISTS seq_community_microblog_like;
CREATE SEQUENCE IF NOT EXISTS seq_community_microblog_forward;
CREATE SEQUENCE IF NOT EXISTS seq_community_collected_works;
CREATE SEQUENCE IF NOT EXISTS seq_community_collected_works_item;
CREATE SEQUENCE IF NOT EXISTS seq_community_collected_works_like;
CREATE SEQUENCE IF NOT EXISTS seq_community_collected_works_collect;
