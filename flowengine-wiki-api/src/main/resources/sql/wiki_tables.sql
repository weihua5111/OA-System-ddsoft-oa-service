-- ============================================================
-- FlowEngine 知识库模块数据库脚本
-- 创建时间: 2026-04-20
-- ============================================================

-- ----------------------------
-- 1. 词条分类表
-- ----------------------------
DROP TABLE IF EXISTS fe_wiki_category;
CREATE TABLE fe_wiki_category (
    id              BIGINT PRIMARY KEY,
    category_name   VARCHAR(50) NOT NULL COMMENT '分类名称',
    category_code   VARCHAR(50) NOT NULL COMMENT '分类编码',
    icon            VARCHAR(100) COMMENT '分类图标',
    parent_id       BIGINT DEFAULT 0 COMMENT '父级ID',
    sort            INT DEFAULT 0 COMMENT '排序',
    description     VARCHAR(500) COMMENT '分类描述',
    entry_count     INT DEFAULT 0 COMMENT '词条数量',
    status          VARCHAR(1) DEFAULT '1' COMMENT '状态: 0-禁用 1-启用',
    del_flag        VARCHAR(1) DEFAULT '0' COMMENT '删除标记',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '词条分类表';

CREATE INDEX idx_wiki_category_code ON fe_wiki_category(category_code);
CREATE INDEX idx_wiki_category_parent ON fe_wiki_category(parent_id);
CREATE INDEX idx_wiki_category_status ON fe_wiki_category(status);

-- ----------------------------
-- 2. 词条主表
-- ----------------------------
DROP TABLE IF EXISTS fe_wiki_article;
CREATE TABLE fe_wiki_article (
    id              BIGINT PRIMARY KEY,
    entry_title     VARCHAR(200) NOT NULL COMMENT '词条标题',
    entry_content   TEXT COMMENT '词条内容',
    category_id     BIGINT COMMENT '分类ID',
    category_name   VARCHAR(50) COMMENT '分类名称',
    tags            VARCHAR(500) COMMENT '标签(JSON数组)',
    user_id         BIGINT COMMENT '用户ID',
    user_name       VARCHAR(50) COMMENT '用户名称',
    user_photo      VARCHAR(500) COMMENT '用户头像',
    version         INT DEFAULT 1 COMMENT '版本号',
    read_count      INT DEFAULT 0 COMMENT '阅读次数',
    like_count      INT DEFAULT 0 COMMENT '点赞次数',
    favorite_count  INT DEFAULT 0 COMMENT '收藏次数',
    status          VARCHAR(20) DEFAULT 'draft' COMMENT '状态: draft-草稿 published-已发布 deleted-已删除',
    audit_status    VARCHAR(20) DEFAULT 'pending' COMMENT '审核状态: pending-待审核 approved-已通过 rejected-已拒绝',
    top_status      VARCHAR(1) DEFAULT '0' COMMENT '是否置顶: 0-否 1-是',
    essence_status  VARCHAR(1) DEFAULT '0' COMMENT '是否精华: 0-否 1-是',
    del_flag        VARCHAR(1) DEFAULT '0' COMMENT '删除标记',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '词条主表';

CREATE INDEX idx_wiki_article_category ON fe_wiki_article(category_id);
CREATE INDEX idx_wiki_article_user ON fe_wiki_article(user_id);
CREATE INDEX idx_wiki_article_status ON fe_wiki_article(status);
CREATE INDEX idx_wiki_article_title ON fe_wiki_article(entry_title);
CREATE INDEX idx_wiki_article_del ON fe_wiki_article(del_flag);
CREATE INDEX idx_wiki_article_top ON fe_wiki_article(top_status);
CREATE INDEX idx_wiki_article_essence ON fe_wiki_article(essence_status);

-- ----------------------------
-- 3. 词条版本历史表
-- ----------------------------
DROP TABLE IF EXISTS fe_wiki_version;
CREATE TABLE fe_wiki_version (
    id              BIGINT PRIMARY KEY,
    article_id      BIGINT NOT NULL COMMENT '词条ID',
    version         INT NOT NULL COMMENT '版本号',
    change_content  VARCHAR(500) COMMENT '修改内容',
    before_content  TEXT COMMENT '修改前的词条内容',
    after_content   TEXT COMMENT '修改后的词条内容',
    user_id         BIGINT COMMENT '修改人ID',
    user_name       VARCHAR(50) COMMENT '修改人名称',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '词条版本历史表';

CREATE INDEX idx_wiki_version_article ON fe_wiki_version(article_id);
CREATE INDEX idx_wiki_version_user ON fe_wiki_version(user_id);
CREATE INDEX idx_wiki_version_version ON fe_wiki_version(article_id, version);

-- ----------------------------
-- 4. 词条收藏表
-- ----------------------------
DROP TABLE IF EXISTS fe_wiki_favorite;
CREATE TABLE fe_wiki_favorite (
    id              BIGINT PRIMARY KEY,
    article_id      BIGINT NOT NULL COMMENT '词条ID',
    article_title   VARCHAR(200) COMMENT '词条标题',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(50) COMMENT '用户名称',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '词条收藏表';

CREATE UNIQUE INDEX uk_wiki_favorite_user_article ON fe_wiki_favorite(user_id, article_id);
CREATE INDEX idx_wiki_favorite_article ON fe_wiki_favorite(article_id);
CREATE INDEX idx_wiki_favorite_user ON fe_wiki_favorite(user_id);

-- ----------------------------
-- 5. 词条点赞表
-- ----------------------------
DROP TABLE IF EXISTS fe_wiki_like;
CREATE TABLE fe_wiki_like (
    id              BIGINT PRIMARY KEY,
    article_id      BIGINT NOT NULL COMMENT '词条ID',
    user_id         BIGINT NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(50) COMMENT '用户名称',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '词条点赞表';

CREATE UNIQUE INDEX uk_wiki_like_user_article ON fe_wiki_like(user_id, article_id);
CREATE INDEX idx_wiki_like_article ON fe_wiki_like(article_id);
CREATE INDEX idx_wiki_like_user ON fe_wiki_like(user_id);

-- ----------------------------
-- 初始化数据 - 分类
-- ----------------------------
INSERT INTO fe_wiki_category (id, category_name, category_code, icon, parent_id, sort, description, entry_count, status, del_flag, create_time) VALUES
(1, 'IT技术', 'tech', 'hardware-chip-outline', 0, 1, 'IT技术相关知识', 0, '1', '0', NOW()),
(2, '企业管理', 'biz', 'business-outline', 0, 2, '企业管理相关知识', 0, '1', '0', NOW()),
(3, '行业知识', 'industry', 'library-outline', 0, 3, '行业知识分享', 0, '1', '0', NOW()),
(4, '生活百科', 'life', 'fast-food-outline', 0, 4, '生活常识和小技巧', 0, '1', '0', NOW()),
(5, '其他', 'other', 'construct-outline', 0, 5, '其他类别', 0, '1', '0', NOW());

-- ----------------------------
-- 初始化数据 - 示例词条
-- ----------------------------
INSERT INTO fe_wiki_article (id, entry_title, entry_content, category_id, category_name, tags, user_id, user_name, version, read_count, like_count, favorite_count, status, audit_status, del_flag, create_time, update_time) VALUES
(1, 'Java基础入门', '<h2>Java简介</h2><p>Java是一种广泛使用的计算机编程语言...</p><h2>基本语法</h2><p>Java的基本语法包括变量、数据类型、运算符等...</p>', 1, 'IT技术', '["Java","编程","入门"]', 1, '管理员', 1, 128, 25, 10, 'published', 'approved', '0', NOW(), NOW()),
(2, 'Spring Boot快速开发', '<h2>Spring Boot概述</h2><p>Spring Boot是Spring框架的快速开发脚手架...</p><h2>常用注解</h2><p>@SpringBootApplication、@RestController等...</p>', 1, 'IT技术', '["Spring Boot","Java","框架"]', 1, '管理员', 1, 256, 48, 22, 'published', 'approved', '0', NOW(), NOW());
