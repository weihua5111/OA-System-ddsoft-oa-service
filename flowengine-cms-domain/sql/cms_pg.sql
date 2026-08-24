-- =====================================================
-- FlowEngine CMS 内容管理模块 数据库脚本
-- 对应j系统 jeespring-cms 模块
-- 数据库: PostgreSQL
-- =====================================================

-- -------------------------------------------
-- 1. CMS站点表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_site (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL COMMENT '站点名称',
    title           VARCHAR(100) COMMENT '站点标题',
    logo            VARCHAR(255) COMMENT '站点Logo',
    description     VARCHAR(500) COMMENT '站点描述',
    keywords        VARCHAR(255) COMMENT '关键字',
    theme           VARCHAR(100) DEFAULT 'default' COMMENT '主题',
    copyright       VARCHAR(500) COMMENT '版权信息',
    custom_index_view VARCHAR(255) COMMENT '自定义首页视图',
    domain          VARCHAR(100) COMMENT '域名',
    path            VARCHAR(100) COMMENT '站点路径',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标记: 0-正常 1-删除',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark          VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_site IS 'CMS站点表';
COMMENT ON COLUMN fe_cms_site.id IS '站点ID';
COMMENT ON COLUMN fe_cms_site.name IS '站点名称';
COMMENT ON COLUMN fe_cms_site.del_flag IS '删除标记';

-- -------------------------------------------
-- 2. CMS栏目表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_category (
    id                  BIGSERIAL PRIMARY KEY,
    site_id             BIGINT NOT NULL DEFAULT 1 COMMENT '归属站点',
    parent_id           BIGINT NOT NULL DEFAULT 1 COMMENT '父级栏目',
    parent_ids         VARCHAR(500) DEFAULT '' COMMENT '所有父级编号',
    module             VARCHAR(20) DEFAULT 'article' COMMENT '栏目模型: article-文章 picture-图片 download-下载 link-链接 special-专题',
    name               VARCHAR(100) NOT NULL COMMENT '栏目名称',
    image              VARCHAR(255) COMMENT '栏目图片',
    href               VARCHAR(255) COMMENT '外部链接',
    target             VARCHAR(20) DEFAULT '_self' COMMENT '链接目标: _blank/_self/_parent/_top',
    description        VARCHAR(500) COMMENT '描述',
    keywords           VARCHAR(255) COMMENT '关键字',
    sort               INT DEFAULT 30 COMMENT '排序',
    in_menu            CHAR(1) DEFAULT '1' COMMENT '是否在导航显示: 0-否 1-是',
    in_list            CHAR(1) DEFAULT '1' COMMENT '是否在分类页显示: 0-否 1-是',
    show_modes         CHAR(1) DEFAULT '0' COMMENT '展现方式: 0-自动 1-列表 2-详情',
    allow_comment      CHAR(1) DEFAULT '0' COMMENT '是否允许评论: 0-否 1-是',
    is_audit           CHAR(1) DEFAULT '0' COMMENT '是否需要审核: 0-否 1-是',
    custom_list_view  VARCHAR(100) COMMENT '自定义列表视图',
    custom_content_view VARCHAR(100) COMMENT '自定义内容视图',
    view_config        TEXT COMMENT '视图参数(JSON)',
    del_flag           CHAR(1) DEFAULT '0' COMMENT '删除标记: 0-正常 1-删除',
    create_by          VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by          VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark             VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_category IS 'CMS栏目表';
COMMENT ON COLUMN fe_cms_category.site_id IS '归属站点';
COMMENT ON COLUMN fe_cms_category.module IS '栏目模型';
COMMENT ON COLUMN fe_cms_category.name IS '栏目名称';
COMMENT ON COLUMN fe_cms_category.parent_ids IS '所有父级编号';

-- 栏目表索引
CREATE INDEX idx_category_site_id ON fe_cms_category(site_id);
CREATE INDEX idx_category_parent_id ON fe_cms_category(parent_id);
CREATE INDEX idx_category_del_flag ON fe_cms_category(del_flag);
CREATE INDEX idx_category_sort ON fe_cms_category(sort);

-- -------------------------------------------
-- 3. CMS文章表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_article (
    id                    BIGSERIAL PRIMARY KEY,
    site_id               BIGINT NOT NULL DEFAULT 1 COMMENT '归属站点',
    category_id           BIGINT NOT NULL COMMENT '归属栏目',
    title                 VARCHAR(200) NOT NULL COMMENT '标题',
    link                  VARCHAR(255) COMMENT '外部链接',
    color                 VARCHAR(20) COMMENT '标题颜色',
    image                 VARCHAR(255) COMMENT '文章图片',
    keywords              VARCHAR(255) COMMENT '关键字',
    description           VARCHAR(500) COMMENT '描述/摘要',
    content               TEXT COMMENT '文章内容',
    weight                INT DEFAULT 0 COMMENT '权重(越大越靠前)',
    weight_date           TIMESTAMP COMMENT '权重过期时间',
    hits                  INT DEFAULT 0 COMMENT '点击数',
    like_count            INT DEFAULT 0 COMMENT '点赞数',
    posid                 VARCHAR(100) COMMENT '推荐位(逗号分隔)',
    custom_content_view   VARCHAR(100) COMMENT '自定义内容视图',
    view_config           TEXT COMMENT '视图参数(JSON)',
    publish_status        CHAR(1) DEFAULT '0' COMMENT '发布状态: 0-草稿 1-已发布',
    audit_status          CHAR(1) DEFAULT '1' COMMENT '审核状态: 0-待审核 1-已审核',
    top_status            CHAR(1) DEFAULT '0' COMMENT '置顶状态: 0-否 1-是',
    recommend_status      CHAR(1) DEFAULT '0' COMMENT '推荐状态: 0-否 1-是',
    del_flag              CHAR(1) DEFAULT '0' COMMENT '删除标记: 0-正常 1-删除',
    begin_date            TIMESTAMP COMMENT '开始时间',
    end_date              TIMESTAMP COMMENT '结束时间',
    create_by             VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time           TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by             VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time           TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark                VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_article IS 'CMS文章表';
COMMENT ON COLUMN fe_cms_article.category_id IS '归属栏目';
COMMENT ON COLUMN fe_cms_article.title IS '文章标题';
COMMENT ON COLUMN fe_cms_article.posid IS '推荐位(逗号分隔)';

-- 文章表索引
CREATE INDEX idx_article_site_id ON fe_cms_article(site_id);
CREATE INDEX idx_article_category_id ON fe_cms_article(category_id);
CREATE INDEX idx_article_publish_status ON fe_cms_article(publish_status);
CREATE INDEX idx_article_audit_status ON fe_cms_article(audit_status);
CREATE INDEX idx_article_del_flag ON fe_cms_article(del_flag);
CREATE INDEX idx_article_weight ON fe_cms_article(weight);
CREATE INDEX idx_article_hits ON fe_cms_article(hits);
CREATE INDEX idx_article_update_time ON fe_cms_article(update_time);
CREATE INDEX idx_article_create_time ON fe_cms_article(create_time);

-- -------------------------------------------
-- 4. CMS留言表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_guestbook (
    id              BIGSERIAL PRIMARY KEY,
    site_id         BIGINT NOT NULL DEFAULT 1 COMMENT '归属站点',
    category_id     BIGINT COMMENT '归属栏目',
    type            VARCHAR(20) DEFAULT 'consult' COMMENT '留言类型: consult-咨询 suggest-建议 complaint-投诉 other-其它',
    content         VARCHAR(2000) NOT NULL COMMENT '留言内容',
    name            VARCHAR(100) NOT NULL COMMENT '姓名',
    email           VARCHAR(100) COMMENT '邮箱',
    phone           VARCHAR(100) COMMENT '电话',
    workunit        VARCHAR(100) COMMENT '单位',
    ip              VARCHAR(50) COMMENT '留言IP',
    re_user         VARCHAR(64) COMMENT '回复人',
    re_date         VARCHAR(50) COMMENT '回复时间',
    re_content      VARCHAR(2000) COMMENT '回复内容',
    del_flag        CHAR(1) DEFAULT '2' COMMENT '删除标记: 0-正常 1-删除 2-待审核',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark          VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_guestbook IS 'CMS留言表';
COMMENT ON COLUMN fe_cms_guestbook.type IS '留言类型';
COMMENT ON COLUMN fe_cms_guestbook.del_flag IS '删除标记: 0-正常 1-删除 2-待审核';

-- 留言表索引
CREATE INDEX idx_guestbook_site_id ON fe_cms_guestbook(site_id);
CREATE INDEX idx_guestbook_del_flag ON fe_cms_guestbook(del_flag);
CREATE INDEX idx_guestbook_create_time ON fe_cms_guestbook(create_time);

-- -------------------------------------------
-- 5. CMS评论表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_comment (
    id              BIGSERIAL PRIMARY KEY,
    site_id         BIGINT NOT NULL DEFAULT 1 COMMENT '归属站点',
    article_id      BIGINT COMMENT '文章ID',
    category_id     BIGINT COMMENT '栏目ID',
    content         VARCHAR(2000) NOT NULL COMMENT '评论内容',
    name            VARCHAR(100) COMMENT '评论者名称',
    ip              VARCHAR(50) COMMENT '评论者IP',
    reply_id        BIGINT COMMENT '回复ID',
    audit_status    CHAR(1) DEFAULT '1' COMMENT '审核状态: 0-待审核 1-已审核',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标记: 0-正常 1-删除',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark          VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_comment IS 'CMS评论表';
CREATE INDEX idx_comment_article_id ON fe_cms_comment(article_id);
CREATE INDEX idx_comment_del_flag ON fe_cms_comment(del_flag);

-- -------------------------------------------
-- 6. CMS链接表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_link (
    id              BIGSERIAL PRIMARY KEY,
    site_id         BIGINT NOT NULL DEFAULT 1 COMMENT '归属站点',
    category_id     BIGINT COMMENT '归属栏目',
    name            VARCHAR(100) NOT NULL COMMENT '链接名称',
    url             VARCHAR(255) NOT NULL COMMENT '链接地址',
    logo            VARCHAR(255) COMMENT '链接Logo',
    sort            INT DEFAULT 30 COMMENT '排序',
    target          VARCHAR(20) DEFAULT '_self' COMMENT '目标: _blank/_self',
    remarks         VARCHAR(500) COMMENT '备注',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标记: 0-正常 1-删除',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark          VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_link IS 'CMS链接表';
CREATE INDEX idx_link_site_id ON fe_cms_link(site_id);
CREATE INDEX idx_link_del_flag ON fe_cms_link(del_flag);

-- -------------------------------------------
-- 7. CMS SEO配置表
-- -------------------------------------------
CREATE TABLE IF NOT EXISTS fe_cms_seo (
    id                  BIGSERIAL PRIMARY KEY,
    site_id             BIGINT NOT NULL DEFAULT 1 COMMENT '归属站点',
    page_key            VARCHAR(50) NOT NULL COMMENT '页面标识',
    page_title          VARCHAR(200) COMMENT '页面标题',
    seo_title           VARCHAR(200) COMMENT 'SEO标题',
    seo_keywords        VARCHAR(255) COMMENT 'SEO关键字',
    seo_description     VARCHAR(500) COMMENT 'SEO描述',
    del_flag            CHAR(1) DEFAULT '0' COMMENT '删除标记',
    create_by           VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by           VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    remark              VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_cms_seo IS 'CMS SEO配置表';
CREATE UNIQUE INDEX idx_seo_site_page ON fe_cms_seo(site_id, page_key);

-- -------------------------------------------
-- 初始化数据
-- -------------------------------------------

-- 插入默认站点
INSERT INTO fe_cms_site (id, name, title, theme, del_flag, create_time) 
VALUES (1, '默认站点', '默认站点', 'default', '0', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- 插入根栏目
INSERT INTO fe_cms_category (id, site_id, parent_id, parent_ids, module, name, sort, in_menu, del_flag, create_time)
VALUES (1, 1, 1, '', '', '根栏目', 0, '0', '0', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

-- 插入示例栏目
INSERT INTO fe_cms_category (site_id, parent_id, parent_ids, module, name, sort, in_menu, in_list, del_flag, create_time)
VALUES 
(1, 1, '1', 'article', '新闻动态', 10, '1', '1', '0', CURRENT_TIMESTAMP),
(1, 1, '1', 'article', '通知公告', 20, '1', '1', '0', CURRENT_TIMESTAMP),
(1, 1, '1', 'article', '行业资讯', 30, '1', '1', '0', CURRENT_TIMESTAMP),
(1, 1, '1', 'picture', '图片新闻', 40, '1', '1', '0', CURRENT_TIMESTAMP),
(1, 1, '1', 'link', '快速链接', 50, '1', '0', '0', CURRENT_TIMESTAMP)
ON CONFLICT DO NOTHING;

-- -------------------------------------------
-- 序列重置(确保ID从正确的位置开始)
-- -------------------------------------------
SELECT setval('fe_cms_site_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_site));
SELECT setval('fe_cms_category_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_category));
SELECT setval('fe_cms_article_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_article));
SELECT setval('fe_cms_guestbook_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_guestbook));
SELECT setval('fe_cms_comment_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_comment));
SELECT setval('fe_cms_link_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_link));
SELECT setval('fe_cms_seo_id_seq', (SELECT COALESCE(MAX(id), 1) FROM fe_cms_seo));