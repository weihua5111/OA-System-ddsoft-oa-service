-- =============================================
-- 知识库/电子书模块 数据库表结构
-- 创建时间: 2026-04-07
-- 模块: flowengine-admin-api
-- =============================================

-- -----------------------------------
-- 1. 知识库表
-- -----------------------------------
CREATE TABLE IF NOT EXISTS sys_library (
    id              VARCHAR(64) NOT NULL PRIMARY KEY,
    library_name    VARCHAR(200) NOT NULL COMMENT '知识库名称',
    library_code    VARCHAR(100) COMMENT '知识库编码',
    category        VARCHAR(50) COMMENT '分类',
    description     VARCHAR(1000) COMMENT '知识库描述',
    cover_image     VARCHAR(500) COMMENT '封面图片',
    tags            VARCHAR(500) COMMENT '标签（逗号分隔）',
    summary         VARCHAR(2000) COMMENT '知识库简介',
    allow_external  VARCHAR(1) DEFAULT '0' COMMENT '允许外链: 0-否 1-是',
    access_level    VARCHAR(20) DEFAULT 'public' COMMENT '访问权限: public-公开 private-私有 internal-内部',
    status          VARCHAR(20) DEFAULT 'draft' COMMENT '状态: draft-草稿 published-已发布 offline-已下架',
    publish_status  INTEGER DEFAULT 0 COMMENT '发布状态: 0-未发布 1-已发布',
    view_count      BIGINT DEFAULT 0 COMMENT '浏览次数',
    like_count      BIGINT DEFAULT 0 COMMENT '点赞次数',
    collect_count   BIGINT DEFAULT 0 COMMENT '收藏次数',
    document_count  INTEGER DEFAULT 0 COMMENT '文档数量',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    publish_time    TIMESTAMP COMMENT '发布时间',
    offline_time    TIMESTAMP COMMENT '下架时间',
    extend1         VARCHAR(500) COMMENT '扩展字段1',
    extend2         VARCHAR(500) COMMENT '扩展字段2',
    extend3         VARCHAR(500) COMMENT '扩展字段3',
    tenant_id       BIGINT DEFAULT 1 COMMENT '租户ID',
    remark          VARCHAR(500) COMMENT '备注',
    create_by       VARCHAR(64) DEFAULT '',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT '',
    update_time     TIMESTAMP,
    del_flag        VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常 1-删除'
);

COMMENT ON TABLE sys_library IS '知识库表';
COMMENT ON COLUMN sys_library.id IS '主键ID';
COMMENT ON COLUMN sys_library.library_name IS '知识库名称';
COMMENT ON COLUMN sys_library.library_code IS '知识库编码';
COMMENT ON COLUMN sys_library.category IS '分类';
COMMENT ON COLUMN sys_library.description IS '知识库描述';
COMMENT ON COLUMN sys_library.cover_image IS '封面图片';
COMMENT ON COLUMN sys_library.tags IS '标签';
COMMENT ON COLUMN sys_library.summary IS '知识库简介';
COMMENT ON COLUMN sys_library.allow_external IS '允许外链';
COMMENT ON COLUMN sys_library.access_level IS '访问权限';
COMMENT ON COLUMN sys_library.status IS '状态';
COMMENT ON COLUMN sys_library.publish_status IS '发布状态';
COMMENT ON COLUMN sys_library.view_count IS '浏览次数';
COMMENT ON COLUMN sys_library.like_count IS '点赞次数';
COMMENT ON COLUMN sys_library.collect_count IS '收藏次数';
COMMENT ON COLUMN sys_library.document_count IS '文档数量';
COMMENT ON COLUMN sys_library.sort IS '排序';
COMMENT ON COLUMN sys_library.publish_time IS '发布时间';
COMMENT ON COLUMN sys_library.offline_time IS '下架时间';
COMMENT ON COLUMN sys_library.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_library.del_flag IS '删除标志';

-- 索引
CREATE INDEX idx_sys_library_code ON sys_library(library_code);
CREATE INDEX idx_sys_library_category ON sys_library(category);
CREATE INDEX idx_sys_library_status ON sys_library(status);
CREATE INDEX idx_sys_library_del ON sys_library(del_flag);
CREATE INDEX idx_sys_library_tenant ON sys_library(tenant_id);
CREATE INDEX idx_sys_library_create_time ON sys_library(create_time);

-- -----------------------------------
-- 2. 知识库文档表
-- -----------------------------------
CREATE TABLE IF NOT EXISTS sys_library_document (
    id              VARCHAR(64) NOT NULL PRIMARY KEY,
    library_id      VARCHAR(64) NOT NULL COMMENT '知识库ID',
    parent_id       VARCHAR(64) DEFAULT '0' COMMENT '父文档ID',
    title           VARCHAR(200) NOT NULL COMMENT '文档标题',
    content         TEXT COMMENT '文档内容',
    summary         VARCHAR(1000) COMMENT '文档摘要',
    cover_image     VARCHAR(500) COMMENT '封面图片',
    document_type   VARCHAR(20) DEFAULT 'markdown' COMMENT '文档类型: markdown-HTML html-富文本 link-外部链接',
    external_url    VARCHAR(500) COMMENT '外部链接URL',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    status          VARCHAR(20) DEFAULT 'draft' COMMENT '状态: draft-草稿 published-已发布 offline-已下架',
    is_top          VARCHAR(1) DEFAULT '0' COMMENT '是否置顶: 0-否 1-是',
    is_recommend    VARCHAR(1) DEFAULT '0' COMMENT '是否推荐: 0-否 1-是',
    view_count      BIGINT DEFAULT 0 COMMENT '浏览次数',
    like_count      BIGINT DEFAULT 0 COMMENT '点赞次数',
    seo_title       VARCHAR(200) COMMENT 'SEO标题',
    seo_keywords    VARCHAR(500) COMMENT 'SEO关键词',
    seo_description VARCHAR(500) COMMENT 'SEO描述',
    extend1         VARCHAR(500) COMMENT '扩展字段1',
    extend2         VARCHAR(500) COMMENT '扩展字段2',
    extend3         VARCHAR(500) COMMENT '扩展字段3',
    tenant_id       BIGINT DEFAULT 1 COMMENT '租户ID',
    remark          VARCHAR(500) COMMENT '备注',
    create_by       VARCHAR(64) DEFAULT '',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT '',
    update_time     TIMESTAMP,
    del_flag        VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常 1-删除'
);

COMMENT ON TABLE sys_library_document IS '知识库文档表';
COMMENT ON COLUMN sys_library_document.id IS '主键ID';
COMMENT ON COLUMN sys_library_document.library_id IS '知识库ID';
COMMENT ON COLUMN sys_library_document.parent_id IS '父文档ID';
COMMENT ON COLUMN sys_library_document.title IS '文档标题';
COMMENT ON COLUMN sys_library_document.content IS '文档内容';
COMMENT ON COLUMN sys_library_document.summary IS '文档摘要';
COMMENT ON COLUMN sys_library_document.cover_image IS '封面图片';
COMMENT ON COLUMN sys_library_document.document_type IS '文档类型';
COMMENT ON COLUMN sys_library_document.external_url IS '外部链接URL';
COMMENT ON COLUMN sys_library_document.sort IS '排序';
COMMENT ON COLUMN sys_library_document.status IS '状态';
COMMENT ON COLUMN sys_library_document.is_top IS '是否置顶';
COMMENT ON COLUMN sys_library_document.is_recommend IS '是否推荐';
COMMENT ON COLUMN sys_library_document.view_count IS '浏览次数';
COMMENT ON COLUMN sys_library_document.like_count IS '点赞次数';
COMMENT ON COLUMN sys_library_document.seo_title IS 'SEO标题';
COMMENT ON COLUMN sys_library_document.seo_keywords IS 'SEO关键词';
COMMENT ON COLUMN sys_library_document.seo_description IS 'SEO描述';
COMMENT ON COLUMN sys_library_document.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_library_document.del_flag IS '删除标志';

-- 索引
CREATE INDEX idx_sys_lib_doc_library ON sys_library_document(library_id);
CREATE INDEX idx_sys_lib_doc_parent ON sys_library_document(parent_id);
CREATE INDEX idx_sys_lib_doc_type ON sys_library_document(document_type);
CREATE INDEX idx_sys_lib_doc_status ON sys_library_document(status);
CREATE INDEX idx_sys_lib_doc_top ON sys_library_document(is_top);
CREATE INDEX idx_sys_lib_doc_recommend ON sys_library_document(is_recommend);
CREATE INDEX idx_sys_lib_doc_del ON sys_library_document(del_flag);
CREATE INDEX idx_sys_lib_doc_tenant ON sys_library_document(tenant_id);
CREATE INDEX idx_sys_lib_doc_create_time ON sys_library_document(create_time);

-- -----------------------------------
-- 3. 电子书表
-- -----------------------------------
CREATE TABLE IF NOT EXISTS sys_ebook (
    id              VARCHAR(64) NOT NULL PRIMARY KEY,
    ebook_name      VARCHAR(200) NOT NULL COMMENT '电子书名称',
    ebook_code      VARCHAR(100) COMMENT '电子书编码',
    author          VARCHAR(100) COMMENT '作者',
    translator      VARCHAR(100) COMMENT '译者',
    publisher       VARCHAR(200) COMMENT '出版社',
    publish_date    DATE COMMENT '出版日期',
    isbn            VARCHAR(50) COMMENT 'ISBN号',
    category        VARCHAR(50) COMMENT '分类',
    description     VARCHAR(2000) COMMENT '电子书描述',
    cover_image     VARCHAR(500) COMMENT '封面图片',
    tags            VARCHAR(500) COMMENT '标签（逗号分隔）',
    summary         VARCHAR(3000) COMMENT '电子书简介',
    format          VARCHAR(20) COMMENT '电子书格式: epub/pdf/mobi',
    file_size       BIGINT COMMENT '文件大小（字节）',
    file_path       VARCHAR(500) COMMENT '文件路径',
    price           DECIMAL(10,2) DEFAULT 0.00 COMMENT '价格',
    original_price  DECIMAL(10,2) DEFAULT 0.00 COMMENT '原价',
    access_level    VARCHAR(20) DEFAULT 'public' COMMENT '访问权限: public-公开 private-私有 vip-会员',
    status          VARCHAR(20) DEFAULT 'draft' COMMENT '状态: draft-草稿 published-已发布 offline-已下架',
    publish_status  INTEGER DEFAULT 0 COMMENT '发布状态: 0-未发布 1-已发布',
    is_free         INTEGER DEFAULT 1 COMMENT '是否免费: 0-付费 1-免费',
    view_count      BIGINT DEFAULT 0 COMMENT '浏览次数',
    read_count      BIGINT DEFAULT 0 COMMENT '阅读次数',
    download_count  BIGINT DEFAULT 0 COMMENT '下载次数',
    score           DECIMAL(3,1) DEFAULT 0.0 COMMENT '评分',
    score_count     INTEGER DEFAULT 0 COMMENT '评分人数',
    chapter_count   INTEGER DEFAULT 0 COMMENT '章节数量',
    word_count      BIGINT DEFAULT 0 COMMENT '字数',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    publish_time    TIMESTAMP COMMENT '发布时间',
    offline_time    TIMESTAMP COMMENT '下架时间',
    extend1         VARCHAR(500) COMMENT '扩展字段1',
    extend2         VARCHAR(500) COMMENT '扩展字段2',
    extend3         VARCHAR(500) COMMENT '扩展字段3',
    tenant_id       BIGINT DEFAULT 1 COMMENT '租户ID',
    remark          VARCHAR(500) COMMENT '备注',
    create_by       VARCHAR(64) DEFAULT '',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT '',
    update_time     TIMESTAMP,
    del_flag        VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常 1-删除'
);

COMMENT ON TABLE sys_ebook IS '电子书表';
COMMENT ON COLUMN sys_ebook.id IS '主键ID';
COMMENT ON COLUMN sys_ebook.ebook_name IS '电子书名称';
COMMENT ON COLUMN sys_ebook.ebook_code IS '电子书编码';
COMMENT ON COLUMN sys_ebook.author IS '作者';
COMMENT ON COLUMN sys_ebook.translator IS '译者';
COMMENT ON COLUMN sys_ebook.publisher IS '出版社';
COMMENT ON COLUMN sys_ebook.publish_date IS '出版日期';
COMMENT ON COLUMN sys_ebook.isbn IS 'ISBN号';
COMMENT ON COLUMN sys_ebook.category IS '分类';
COMMENT ON COLUMN sys_ebook.description IS '电子书描述';
COMMENT ON COLUMN sys_ebook.cover_image IS '封面图片';
COMMENT ON COLUMN sys_ebook.tags IS '标签';
COMMENT ON COLUMN sys_ebook.summary IS '电子书简介';
COMMENT ON COLUMN sys_ebook.format IS '电子书格式';
COMMENT ON COLUMN sys_ebook.file_size IS '文件大小';
COMMENT ON COLUMN sys_ebook.file_path IS '文件路径';
COMMENT ON COLUMN sys_ebook.price IS '价格';
COMMENT ON COLUMN sys_ebook.original_price IS '原价';
COMMENT ON COLUMN sys_ebook.access_level IS '访问权限';
COMMENT ON COLUMN sys_ebook.status IS '状态';
COMMENT ON COLUMN sys_ebook.publish_status IS '发布状态';
COMMENT ON COLUMN sys_ebook.is_free IS '是否免费';
COMMENT ON COLUMN sys_ebook.view_count IS '浏览次数';
COMMENT ON COLUMN sys_ebook.read_count IS '阅读次数';
COMMENT ON COLUMN sys_ebook.download_count IS '下载次数';
COMMENT ON COLUMN sys_ebook.score IS '评分';
COMMENT ON COLUMN sys_ebook.score_count IS '评分人数';
COMMENT ON COLUMN sys_ebook.chapter_count IS '章节数量';
COMMENT ON COLUMN sys_ebook.word_count IS '字数';
COMMENT ON COLUMN sys_ebook.sort IS '排序';
COMMENT ON COLUMN sys_ebook.publish_time IS '发布时间';
COMMENT ON COLUMN sys_ebook.offline_time IS '下架时间';
COMMENT ON COLUMN sys_ebook.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_ebook.del_flag IS '删除标志';

-- 索引
CREATE INDEX idx_sys_ebook_code ON sys_ebook(ebook_code);
CREATE INDEX idx_sys_ebook_category ON sys_ebook(category);
CREATE INDEX idx_sys_ebook_author ON sys_ebook(author);
CREATE INDEX idx_sys_ebook_status ON sys_ebook(status);
CREATE INDEX idx_sys_ebook_free ON sys_ebook(is_free);
CREATE INDEX idx_sys_ebook_del ON sys_ebook(del_flag);
CREATE INDEX idx_sys_ebook_tenant ON sys_ebook(tenant_id);
CREATE INDEX idx_sys_ebook_create_time ON sys_ebook(create_time);

-- -----------------------------------
-- 4. 电子书章节表
-- -----------------------------------
CREATE TABLE IF NOT EXISTS sys_ebook_chapter (
    id              VARCHAR(64) NOT NULL PRIMARY KEY,
    ebook_id        VARCHAR(64) NOT NULL COMMENT '电子书ID',
    parent_id       VARCHAR(64) DEFAULT '0' COMMENT '父章节ID',
    chapter_title   VARCHAR(200) NOT NULL COMMENT '章节标题',
    chapter_no      INTEGER NOT NULL COMMENT '章节编号',
    content         TEXT COMMENT '章节内容',
    summary         VARCHAR(1000) COMMENT '章节摘要',
    chapter_type    VARCHAR(20) DEFAULT 'chapter' COMMENT '章节类型: chapter-章节 section-小节',
    is_free_read    INTEGER DEFAULT 0 COMMENT '是否免费试读: 0-否 1-是',
    is_vip_chapter  INTEGER DEFAULT 0 COMMENT '是否VIP章节: 0-否 1-是',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    word_count      INTEGER DEFAULT 0 COMMENT '字数',
    view_count      BIGINT DEFAULT 0 COMMENT '阅读次数',
    status          VARCHAR(20) DEFAULT 'draft' COMMENT '状态: draft-草稿 published-已发布',
    extend1         VARCHAR(500) COMMENT '扩展字段1',
    extend2         VARCHAR(500) COMMENT '扩展字段2',
    extend3         VARCHAR(500) COMMENT '扩展字段3',
    tenant_id       BIGINT DEFAULT 1 COMMENT '租户ID',
    remark          VARCHAR(500) COMMENT '备注',
    create_by       VARCHAR(64) DEFAULT '',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT '',
    update_time     TIMESTAMP,
    del_flag        VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常 1-删除'
);

COMMENT ON TABLE sys_ebook_chapter IS '电子书章节表';
COMMENT ON COLUMN sys_ebook_chapter.id IS '主键ID';
COMMENT ON COLUMN sys_ebook_chapter.ebook_id IS '电子书ID';
COMMENT ON COLUMN sys_ebook_chapter.parent_id IS '父章节ID';
COMMENT ON COLUMN sys_ebook_chapter.chapter_title IS '章节标题';
COMMENT ON COLUMN sys_ebook_chapter.chapter_no IS '章节编号';
COMMENT ON COLUMN sys_ebook_chapter.content IS '章节内容';
COMMENT ON COLUMN sys_ebook_chapter.summary IS '章节摘要';
COMMENT ON COLUMN sys_ebook_chapter.chapter_type IS '章节类型';
COMMENT ON COLUMN sys_ebook_chapter.is_free_read IS '是否免费试读';
COMMENT ON COLUMN sys_ebook_chapter.is_vip_chapter IS '是否VIP章节';
COMMENT ON COLUMN sys_ebook_chapter.sort IS '排序';
COMMENT ON COLUMN sys_ebook_chapter.word_count IS '字数';
COMMENT ON COLUMN sys_ebook_chapter.view_count IS '阅读次数';
COMMENT ON COLUMN sys_ebook_chapter.status IS '状态';
COMMENT ON COLUMN sys_ebook_chapter.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_ebook_chapter.del_flag IS '删除标志';

-- 索引
CREATE INDEX idx_sys_ebook_chapter_ebook ON sys_ebook_chapter(ebook_id);
CREATE INDEX idx_sys_ebook_chapter_parent ON sys_ebook_chapter(parent_id);
CREATE INDEX idx_sys_ebook_chapter_no ON sys_ebook_chapter(chapter_no);
CREATE INDEX idx_sys_ebook_chapter_status ON sys_ebook_chapter(status);
CREATE INDEX idx_sys_ebook_chapter_del ON sys_ebook_chapter(del_flag);
CREATE INDEX idx_sys_ebook_chapter_tenant ON sys_ebook_chapter(tenant_id);

-- =============================================
-- 初始化数据
-- =============================================

-- 插入知识库分类示例数据
-- INSERT INTO sys_library (id, library_name, library_code, category, status, create_time) VALUES
-- ('1', '技术文档库', 'LIB001', '技术', 'published', CURRENT_TIMESTAMP),
-- ('2', '产品文档库', 'LIB002', '产品', 'published', CURRENT_TIMESTAMP);

-- 插入电子书分类示例数据
-- INSERT INTO sys_ebook (id, ebook_name, ebook_code, author, category, status, create_time) VALUES
-- ('1', 'Java编程思想', 'EBK001', 'Bruce Eckel', '编程', 'published', CURRENT_TIMESTAMP),
-- ('2', '算法导论', 'EBK002', 'Thomas H. Cormen', '计算机基础', 'published', CURRENT_TIMESTAMP);
