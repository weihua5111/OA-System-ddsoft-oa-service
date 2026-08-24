-- ============================================================
-- 信息文章发布平台（/info/system）数据库表结构
-- 适用数据库: PostgreSQL 15+
-- 创建时间: 2026-08-22
-- 说明:
--   1. 表前缀统一 info_，字段逐列对齐旧系统（article_info / article_reply_info /
--      article_reply_content / community_article_like / community_article_collection /
--      community_article_read / community_notice / knowledge_column / knowledge_class），
--      便于将来历史数据迁移（字段名/含义 1:1 对应）。
--   2. 主键统一 bigint，由应用层 MyBatis-Plus 雪花算法（IdType.ASSIGN_ID）生成，
--      不依赖数据库序列（与 RuoYi-Vue-Plus 体系一致）。
--   3. 全部表自带审计字段 create_by/create_time/update_by/update_time、
--      逻辑删除 del_flag（0-正常 1-删除）、多租户 tenant_code。
--   4. 脚本幂等：可重复执行，CREATE TABLE/INDEX 均带 IF NOT EXISTS。
-- ============================================================

-- ============================================================
-- 1. 信息栏目表 info_column（对齐 knowledge_column）
--    栏目是文章的顶级归类，一个栏目下挂多个分类（info_class）。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_column (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    module_id            VARCHAR(64)    NOT NULL,
    name                 VARCHAR(64)    NOT NULL,
    sort                 INTEGER        NOT NULL DEFAULT 0,
    manager_auth         VARCHAR(7)     DEFAULT NULL,
    background_type      INTEGER        DEFAULT NULL,
    background_color     VARCHAR(20)    DEFAULT NULL,
    background_image     VARCHAR(500)   DEFAULT NULL,
    description          VARCHAR(500)   DEFAULT NULL,
    logo                 VARCHAR(500)   DEFAULT NULL,
    application          VARCHAR(4000)  DEFAULT NULL,
    application_name     VARCHAR(4000)  DEFAULT NULL,
    title                VARCHAR(200)   DEFAULT NULL,
    font_size            VARCHAR(10)    DEFAULT NULL,
    font_color           VARCHAR(20)    DEFAULT NULL,
    user_list            VARCHAR(4000)  DEFAULT NULL,
    create_by            VARCHAR(64)    DEFAULT '',
    create_time          TIMESTAMP      DEFAULT NULL,
    update_by            VARCHAR(64)    DEFAULT '',
    update_time          TIMESTAMP      DEFAULT NULL,
    del_flag             CHAR(1)        DEFAULT '0',
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_column IS '信息栏目表（对齐旧表 knowledge_column）';
COMMENT ON COLUMN info_column.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_column.module_id IS '模块ID（区分不同业务来源）';
COMMENT ON COLUMN info_column.name IS '栏目名称';
COMMENT ON COLUMN info_column.sort IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_column.manager_auth IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论，可组合)';
COMMENT ON COLUMN info_column.background_type IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN info_column.background_color IS '背景色';
COMMENT ON COLUMN info_column.background_image IS '背景图URL';
COMMENT ON COLUMN info_column.description IS '栏目简介';
COMMENT ON COLUMN info_column.logo IS 'Logo图标URL';
COMMENT ON COLUMN info_column.application IS '关联应用标识(JSON)';
COMMENT ON COLUMN info_column.application_name IS '关联应用名称(JSON，与application对应)';
COMMENT ON COLUMN info_column.title IS '展示标题';
COMMENT ON COLUMN info_column.font_size IS '字体大小';
COMMENT ON COLUMN info_column.font_color IS '字体颜色';
COMMENT ON COLUMN info_column.user_list IS '可见权限用户ID列表(JSON，兼容旧版权限配置)';

-- 栏目常用查询索引
CREATE INDEX IF NOT EXISTS idx_info_column_module_del ON info_column(module_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_column_sort ON info_column(sort);

-- ============================================================
-- 2. 信息分类表 info_class（对齐 knowledge_class）
--    分类挂在栏目下，文章可直接归属到分类。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_class (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    module_id            VARCHAR(64)    NOT NULL,
    column_id            VARCHAR(64)    NOT NULL,
    name                 VARCHAR(64)    NOT NULL,
    sort                 INTEGER        NOT NULL DEFAULT 0,
    manager_auth         VARCHAR(7)     DEFAULT NULL,
    background_type      INTEGER        DEFAULT NULL,
    background_color     VARCHAR(20)    DEFAULT NULL,
    background_image     VARCHAR(500)   DEFAULT NULL,
    description          VARCHAR(500)   DEFAULT NULL,
    logo                 VARCHAR(500)   DEFAULT NULL,
    application          VARCHAR(4000)  DEFAULT NULL,
    application_name     VARCHAR(4000)  DEFAULT NULL,
    title                VARCHAR(200)   DEFAULT NULL,
    font_size            VARCHAR(10)    DEFAULT NULL,
    font_color           VARCHAR(20)    DEFAULT NULL,
    user_list            VARCHAR(4000)  DEFAULT NULL,
    create_by            VARCHAR(64)    DEFAULT '',
    create_time          TIMESTAMP      DEFAULT NULL,
    update_by            VARCHAR(64)    DEFAULT '',
    update_time          TIMESTAMP      DEFAULT NULL,
    del_flag             CHAR(1)        DEFAULT '0',
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_class IS '信息分类表（对齐旧表 knowledge_class）';
COMMENT ON COLUMN info_class.column_id IS '所属栏目ID';
COMMENT ON COLUMN info_class.module_id IS '模块ID';
COMMENT ON COLUMN info_class.name IS '分类名称';
COMMENT ON COLUMN info_class.sort IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_class.manager_auth IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论，可组合)';

-- 分类常用查询索引
CREATE INDEX IF NOT EXISTS idx_info_class_column_del ON info_class(column_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_class_module_del ON info_class(module_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_class_sort ON info_class(sort);

-- ============================================================
-- 3. 信息文章表 info_article（对齐 article_info）
--    信息平台核心主表：文章 + 运营属性 + 发布可见范围，1:1 对齐旧表语义。
--    - 轮播不建独立表：用 banner_flag + create_time 倒序取前 N 条实现；
--    - 视频不建独立表：用 video_type/online_video/video_url 标记；
--    - 置顶/加精/审核状态均以 1 位字符存储（'0'/'1'）。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_article (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    article_title        VARCHAR(200)   NOT NULL,
    article_content      TEXT           NOT NULL,
    module_id            VARCHAR(64)    DEFAULT NULL,
    column_id            VARCHAR(64)    DEFAULT NULL,
    class_id             VARCHAR(64)    DEFAULT NULL,
    user_id              VARCHAR(64)    DEFAULT NULL,
    user_name            VARCHAR(100)   DEFAULT NULL,
    user_photo           VARCHAR(500)   DEFAULT NULL,
    read_count           INTEGER        NOT NULL DEFAULT 0,
    like_count           INTEGER        NOT NULL DEFAULT 0,
    comment_count        INTEGER        NOT NULL DEFAULT 0,
    share_count          INTEGER        NOT NULL DEFAULT 0,
    top_flag             CHAR(1)        DEFAULT '0',
    top_date             TIMESTAMP      DEFAULT NULL,
    elite_flag           CHAR(1)        DEFAULT '0',
    elite_date           TIMESTAMP      DEFAULT NULL,
    audit_status         CHAR(1)        DEFAULT '0',
    audit_date           TIMESTAMP      DEFAULT NULL,
    audit_user_id        VARCHAR(64)    DEFAULT NULL,
    audit_remark         VARCHAR(500)   DEFAULT NULL,
    banner_flag          CHAR(1)        DEFAULT '0',
    video_type           VARCHAR(20)    DEFAULT NULL,
    online_video         VARCHAR(500)   DEFAULT NULL,
    video_url            VARCHAR(500)   DEFAULT NULL,
    special              VARCHAR(64)    DEFAULT NULL,
    class_if_cation      VARCHAR(64)    DEFAULT NULL,
    catalogue            VARCHAR(64)    DEFAULT NULL,
    show_company_user    VARCHAR(4000)  DEFAULT NULL,
    show_company_dept    VARCHAR(4000)  DEFAULT NULL,
    show_company_role    VARCHAR(4000)  DEFAULT NULL,
    need_audit           CHAR(1)        DEFAULT '1',
    audit_user_list      VARCHAR(4000)  DEFAULT NULL,
    create_by            VARCHAR(64)    DEFAULT '',
    create_time          TIMESTAMP      DEFAULT NULL,
    update_by            VARCHAR(64)    DEFAULT '',
    update_time          TIMESTAMP      DEFAULT NULL,
    del_flag             CHAR(1)        DEFAULT '0',
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_article IS '信息文章表（对齐旧表 article_info）';
COMMENT ON COLUMN info_article.article_title IS '文章标题';
COMMENT ON COLUMN info_article.article_content IS '文章正文（富文本HTML）';
COMMENT ON COLUMN info_article.module_id IS '模块ID';
COMMENT ON COLUMN info_article.column_id IS '栏目ID';
COMMENT ON COLUMN info_article.class_id IS '分类ID';
COMMENT ON COLUMN info_article.user_id IS '发布用户ID';
COMMENT ON COLUMN info_article.user_name IS '发布用户名';
COMMENT ON COLUMN info_article.user_photo IS '发布用户头像URL';
COMMENT ON COLUMN info_article.read_count IS '阅读数';
COMMENT ON COLUMN info_article.like_count IS '点赞数';
COMMENT ON COLUMN info_article.comment_count IS '评论数';
COMMENT ON COLUMN info_article.share_count IS '分享数';
COMMENT ON COLUMN info_article.top_flag IS '置顶标志(0否 1是)';
COMMENT ON COLUMN info_article.top_date IS '置顶时间';
COMMENT ON COLUMN info_article.elite_flag IS '加精标志(0否 1是)';
COMMENT ON COLUMN info_article.elite_date IS '加精时间';
COMMENT ON COLUMN info_article.audit_status IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN info_article.audit_date IS '审核时间';
COMMENT ON COLUMN info_article.audit_user_id IS '审核人ID';
COMMENT ON COLUMN info_article.audit_remark IS '审核意见';
COMMENT ON COLUMN info_article.banner_flag IS '轮播标志(0否 1是，轮播数据源)';
COMMENT ON COLUMN info_article.video_type IS '视频类型(非空即视频文章)';
COMMENT ON COLUMN info_article.online_video IS '在线视频地址';
COMMENT ON COLUMN info_article.video_url IS '视频文件URL';
COMMENT ON COLUMN info_article.special IS '所属专题ID';
COMMENT ON COLUMN info_article.class_if_cation IS '文章分类关键词/归类';
COMMENT ON COLUMN info_article.catalogue IS '目录/汇编标识';
COMMENT ON COLUMN info_article.show_company_user IS '可见用户白名单(JSON，逗号分隔ID)';
COMMENT ON COLUMN info_article.show_company_dept IS '可见部门白名单(JSON)';
COMMENT ON COLUMN info_article.show_company_role IS '可见角色白名单(JSON)';
COMMENT ON COLUMN info_article.need_audit IS '是否需要审核(0直接发布 1待审核)';
COMMENT ON COLUMN info_article.audit_user_list IS '指定审核人列表(JSON)';

-- 文章高频查询索引（栏目/分类/用户/置顶加精/标题/轮播）
CREATE INDEX IF NOT EXISTS idx_info_article_column_del ON info_article(column_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_class_del ON info_article(class_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_user_del ON info_article(user_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_audit_del ON info_article(audit_status, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_top_elite ON info_article(top_flag, elite_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_banner_del ON info_article(banner_flag, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_title ON info_article(article_title);
CREATE INDEX IF NOT EXISTS idx_info_article_create_time ON info_article(create_time DESC);

-- ============================================================
-- 4. 信息回复表 info_article_reply（对齐 article_reply_info）
--    两级回复结构：reply_id 为空(''或0)时为一级回复，否则指向父回复。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_article_reply (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    article_id           VARCHAR(64)    NOT NULL,
    reply_id             VARCHAR(64)    DEFAULT NULL,
    user_id              VARCHAR(64)    NOT NULL,
    user_name            VARCHAR(100)   DEFAULT NULL,
    user_photo           VARCHAR(500)   DEFAULT NULL,
    top_flag             CHAR(1)        DEFAULT '0',
    top_date             TIMESTAMP      DEFAULT NULL,
    elite_flag           CHAR(1)        DEFAULT '0',
    elite_date           TIMESTAMP      DEFAULT NULL,
    audit_status         CHAR(1)        DEFAULT '1',
    audit_date           TIMESTAMP      DEFAULT NULL,
    audit_user_id        VARCHAR(64)    DEFAULT NULL,
    is_acception         CHAR(1)        DEFAULT '0',
    sort                 INTEGER        NOT NULL DEFAULT 0,
    create_by            VARCHAR(64)    DEFAULT '',
    create_time          TIMESTAMP      DEFAULT NULL,
    update_by            VARCHAR(64)    DEFAULT '',
    update_time          TIMESTAMP      DEFAULT NULL,
    del_flag             CHAR(1)        DEFAULT '0',
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_article_reply IS '信息回复表（对齐旧表 article_reply_info）';
COMMENT ON COLUMN info_article_reply.article_id IS '文章ID';
COMMENT ON COLUMN info_article_reply.reply_id IS '父回复ID(为空表示一级回复)';
COMMENT ON COLUMN info_article_reply.user_id IS '回复用户ID';
COMMENT ON COLUMN info_article_reply.user_name IS '回复用户名';
COMMENT ON COLUMN info_article_reply.user_photo IS '回复用户头像URL';
COMMENT ON COLUMN info_article_reply.top_flag IS '置顶标志(0否 1是)';
COMMENT ON COLUMN info_article_reply.elite_flag IS '加精标志(0否 1是)';
COMMENT ON COLUMN info_article_reply.audit_status IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN info_article_reply.is_acception IS '是否被采纳为最佳回复(0否 1是)';
COMMENT ON COLUMN info_article_reply.sort IS '排序号(同级回复内生效)';

-- 回复查询索引（按文章查全部回复树 / 按父回复查二级）
CREATE INDEX IF NOT EXISTS idx_info_reply_article_del ON info_article_reply(article_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_reply_parent_del ON info_article_reply(reply_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_reply_user_del ON info_article_reply(user_id, del_flag);

-- ============================================================
-- 5. 信息回复内容表 info_article_reply_content（对齐 article_reply_content）
--    与回复一对一的富文本内容（处理器格式化后的 HTML），独立成表与旧结构一致。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_article_reply_content (
    id                    BIGINT        NOT NULL PRIMARY KEY,
    handler_reply_content TEXT          NOT NULL,
    create_by             VARCHAR(64)   DEFAULT '',
    create_time           TIMESTAMP     DEFAULT NULL,
    update_by             VARCHAR(64)   DEFAULT '',
    update_time           TIMESTAMP     DEFAULT NULL,
    del_flag              CHAR(1)       DEFAULT '0'
);
COMMENT ON TABLE  info_article_reply_content IS '信息回复内容表（对齐旧表 article_reply_content）';
COMMENT ON COLUMN info_article_reply_content.id IS '主键ID（与回复表ID同值）';
COMMENT ON COLUMN info_article_reply_content.handler_reply_content IS '回复正文（富文本HTML）';

-- ============================================================
-- 6. 信息文章点赞表 info_article_like（对齐 community_article_like）
-- ============================================================
CREATE TABLE IF NOT EXISTS info_article_like (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    article_id           VARCHAR(64)    NOT NULL,
    user_id              VARCHAR(64)    NOT NULL,
    user_name            VARCHAR(100)   DEFAULT NULL,
    create_time          TIMESTAMP      DEFAULT NULL,
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_article_like IS '信息文章点赞表（对齐旧表 community_article_like）';
COMMENT ON COLUMN info_article_like.article_id IS '文章ID';
COMMENT ON COLUMN info_article_like.user_id IS '点赞用户ID';
COMMENT ON COLUMN info_article_like.user_name IS '点赞用户名';
COMMENT ON COLUMN info_article_like.create_time IS '点赞时间';

-- 幂等保护：同一用户对同一文章只能有一条点赞记录（部分唯一，仅对未删除数据生效）
CREATE INDEX IF NOT EXISTS idx_info_like_article ON info_article_like(article_id);
CREATE INDEX IF NOT EXISTS idx_info_like_user ON info_article_like(user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_like ON info_article_like(article_id, user_id);

-- ============================================================
-- 7. 信息文章收藏表 info_article_collection（对齐 community_article_collection）
-- ============================================================
CREATE TABLE IF NOT EXISTS info_article_collection (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    article_id           VARCHAR(64)    NOT NULL,
    user_id              VARCHAR(64)    NOT NULL,
    user_name            VARCHAR(100)   DEFAULT NULL,
    create_time          TIMESTAMP      DEFAULT NULL,
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_article_collection IS '信息文章收藏表（对齐旧表 community_article_collection）';
COMMENT ON COLUMN info_article_collection.article_id IS '文章ID';
COMMENT ON COLUMN info_article_collection.user_id IS '收藏用户ID';
COMMENT ON COLUMN info_article_collection.user_name IS '收藏用户名';
COMMENT ON COLUMN info_article_collection.create_time IS '收藏时间';

-- 幂等保护：同一用户对同一文章只能有一条收藏记录
CREATE INDEX IF NOT EXISTS idx_info_collection_article ON info_article_collection(article_id);
CREATE INDEX IF NOT EXISTS idx_info_collection_user ON info_article_collection(user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_collection ON info_article_collection(article_id, user_id);

-- ============================================================
-- 8. 信息文章阅读记录表 info_article_read（对齐 community_article_read）
--    用于"阅读去重 + 阅读人统计"，与 info_article.read_count 冗余计数配合。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_article_read (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    article_id           VARCHAR(64)    NOT NULL,
    user_id              VARCHAR(64)    NOT NULL,
    read_time            TIMESTAMP      DEFAULT NULL,
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_article_read IS '信息文章阅读记录表（对齐旧表 community_article_read）';
COMMENT ON COLUMN info_article_read.article_id IS '文章ID';
COMMENT ON COLUMN info_article_read.user_id IS '阅读用户ID';
COMMENT ON COLUMN info_article_read.read_time IS '阅读时间';

-- 同一用户阅读同一文章仅记一次（防刷阅读数）
CREATE INDEX IF NOT EXISTS idx_info_read_article ON info_article_read(article_id);
CREATE INDEX IF NOT EXISTS idx_info_read_user ON info_article_read(user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_read ON info_article_read(article_id, user_id);

-- ============================================================
-- 9. 信息通知公告表 info_notice（对齐 community_notice）
--    系统消息/公告，type 区分消息类别，source_type 区分来源域。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_notice (
    id                   BIGINT         NOT NULL PRIMARY KEY,
    type                 VARCHAR(20)    DEFAULT NULL,
    title                VARCHAR(200)   DEFAULT NULL,
    content              VARCHAR(1000)  DEFAULT NULL,
    source_type          VARCHAR(20)    DEFAULT NULL,
    source_id            VARCHAR(64)    DEFAULT NULL,
    source_user_id       VARCHAR(64)    DEFAULT NULL,
    source_user_name     VARCHAR(100)   DEFAULT NULL,
    target_user_id       VARCHAR(64)    DEFAULT NULL,
    url                  VARCHAR(500)   DEFAULT NULL,
    is_read              CHAR(1)        DEFAULT '0',
    read_time            TIMESTAMP      DEFAULT NULL,
    create_by            VARCHAR(64)    DEFAULT '',
    create_time          TIMESTAMP      DEFAULT NULL,
    update_by            VARCHAR(64)    DEFAULT '',
    update_time          TIMESTAMP      DEFAULT NULL,
    del_flag             CHAR(1)        DEFAULT '0',
    tenant_code          VARCHAR(20)    DEFAULT ''
);
COMMENT ON TABLE  info_notice IS '信息通知公告表（对齐旧表 community_notice）';
COMMENT ON COLUMN info_notice.type IS '消息类型(如notice公告/reply回复提醒等)';
COMMENT ON COLUMN info_notice.title IS '标题';
COMMENT ON COLUMN info_notice.content IS '内容';
COMMENT ON COLUMN info_notice.source_type IS '来源类型(如ARTICLE/REPLY等)';
COMMENT ON COLUMN info_notice.source_id IS '来源ID(如文章ID)';
COMMENT ON COLUMN info_notice.source_user_id IS '触发用户ID';
COMMENT ON COLUMN info_notice.source_user_name IS '触发用户名';
COMMENT ON COLUMN info_notice.target_user_id IS '接收用户ID(为空表示全员)';
COMMENT ON COLUMN info_notice.url IS '跳转链接';
COMMENT ON COLUMN info_notice.is_read IS '是否已读(0未读 1已读)';
COMMENT ON COLUMN info_notice.read_time IS '阅读时间';

-- 公告查询：按接收人查未读 / 全员公告
CREATE INDEX IF NOT EXISTS idx_info_notice_target_del ON info_notice(target_user_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_notice_type_del ON info_notice(type, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_notice_create_time ON info_notice(create_time DESC);

-- ============================================================
-- 10. 信息专题表 info_special（旧系统 article_setting / Special 域，全新表）
--     专题用于将分散的文章组织成主题页面，含封面与展示样式配置；
--     样式类字段保留旧前端 article_setting 语义，方便将来数据迁移。
-- ============================================================
CREATE TABLE IF NOT EXISTS info_special (
    id                          BIGINT        NOT NULL PRIMARY KEY,
    special_name                VARCHAR(200)  NOT NULL,
    topic_category              VARCHAR(64)   DEFAULT NULL,
    carousel_column             VARCHAR(64)   DEFAULT NULL,
    title                       VARCHAR(200)  DEFAULT NULL,
    color                       VARCHAR(20)   DEFAULT NULL,
    style                       CHAR(1)       DEFAULT '1',
    font_size                   VARCHAR(10)   DEFAULT NULL,
    title_background            CHAR(1)       DEFAULT '0',
    title_background_color      VARCHAR(200)  DEFAULT NULL,
    title_background_image_url  VARCHAR(500)  DEFAULT NULL,
    cover_image_url             VARCHAR(2000) DEFAULT NULL,
    logo_image_url              VARCHAR(500)  DEFAULT NULL,
    middle_image_url            TEXT          DEFAULT NULL,
    application                 TEXT          DEFAULT NULL,
    is_display                  CHAR(1)       DEFAULT '1',
    setting_background          CHAR(1)       DEFAULT '0',
    setting_background_color    VARCHAR(200)  DEFAULT NULL,
    setting_background_image_url VARCHAR(500) DEFAULT NULL,
    related_topic               TEXT          DEFAULT NULL,
    description                 TEXT          DEFAULT NULL,
    select_column_type          TEXT          DEFAULT NULL,
    create_name                 VARCHAR(100)  DEFAULT NULL,
    sort                        INTEGER       NOT NULL DEFAULT 0,
    status                      CHAR(1)       DEFAULT '1',
    create_by                   VARCHAR(64)   DEFAULT '',
    create_time                 TIMESTAMP     DEFAULT NULL,
    update_by                   VARCHAR(64)   DEFAULT '',
    update_time                 TIMESTAMP     DEFAULT NULL,
    del_flag                    CHAR(1)       DEFAULT '0',
    tenant_code                 VARCHAR(20)   DEFAULT ''
);
COMMENT ON TABLE  info_special IS '信息专题表（对齐旧系统专题域 article_setting/special）';
COMMENT ON COLUMN info_special.special_name IS '专题名称';
COMMENT ON COLUMN info_special.topic_category IS '专题分类';
COMMENT ON COLUMN info_special.carousel_column IS '轮播栏目ID';
COMMENT ON COLUMN info_special.title IS '专题页标题';
COMMENT ON COLUMN info_special.color IS '主题颜色';
COMMENT ON COLUMN info_special.style IS '展示样式(1图文 2列表等，对齐旧style)';
COMMENT ON COLUMN info_special.font_size IS '字体大小';
COMMENT ON COLUMN info_special.title_background IS '标题背景(0无 1色 2图)';
COMMENT ON COLUMN info_special.title_background_color IS '标题背景色(支持渐变JSON)';
COMMENT ON COLUMN info_special.title_background_image_url IS '标题背景图URL';
COMMENT ON COLUMN info_special.cover_image_url IS '封面图URL(多图逗号分隔)';
COMMENT ON COLUMN info_special.logo_image_url IS 'Logo图URL';
COMMENT ON COLUMN info_special.middle_image_url IS '中间展示图组(JSON数组[{img,url}])';
COMMENT ON COLUMN info_special.application IS '关联应用(JSON数组)';
COMMENT ON COLUMN info_special.is_display IS '是否显示(1显示 0隐藏)';
COMMENT ON COLUMN info_special.setting_background IS '应用区背景(0无 1色 2图)';
COMMENT ON COLUMN info_special.setting_background_color IS '应用区背景色(支持渐变JSON)';
COMMENT ON COLUMN info_special.setting_background_image_url IS '应用区背景图URL';
COMMENT ON COLUMN info_special.related_topic IS '关联专题ID列表(JSON数组)';
COMMENT ON COLUMN info_special.description IS '专题简介(富文本)';
COMMENT ON COLUMN info_special.select_column_type IS '选择栏目与分类配置(JSON数组[{columnId,classifyIds}])';
COMMENT ON COLUMN info_special.create_name IS '新建人姓名';
COMMENT ON COLUMN info_special.sort IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_special.status IS '状态(1启用 0停用，冗余is_display对齐运营语义)';

-- 专题查询索引
CREATE INDEX IF NOT EXISTS idx_info_special_display_del ON info_special(is_display, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_special_sort ON info_special(sort);

-- ============================================================
-- 初始化数据（幂等：仅当对应数据不存在时插入）
-- 默认信息平台模块：一个"综合信息"栏目 + 若干分类，保证开箱可用。
-- ============================================================
INSERT INTO info_column (id, module_id, name, sort, description, create_by, create_time, del_flag, tenant_code)
SELECT 101, 'INFO_MODULE', '综合信息', 1, '信息文章发布平台综合栏目', 'system', CURRENT_TIMESTAMP, '0', ''
WHERE NOT EXISTS (SELECT 1 FROM info_column WHERE module_id = 'INFO_MODULE' AND name = '综合信息' AND del_flag = '0');

INSERT INTO info_class (id, module_id, column_id, name, sort, description, create_by, create_time, del_flag, tenant_code)
SELECT 10101, 'INFO_MODULE', 101, '公司新闻', 1, '公司新闻动态', 'system', CURRENT_TIMESTAMP, '0', ''
WHERE NOT EXISTS (SELECT 1 FROM info_class WHERE module_id = 'INFO_MODULE' AND name = '公司新闻' AND del_flag = '0');

INSERT INTO info_class (id, module_id, column_id, name, sort, description, create_by, create_time, del_flag, tenant_code)
SELECT 10102, 'INFO_MODULE', 101, '通知公告', 2, '通知公告发布', 'system', CURRENT_TIMESTAMP, '0', ''
WHERE NOT EXISTS (SELECT 1 FROM info_class WHERE module_id = 'INFO_MODULE' AND name = '通知公告' AND del_flag = '0');

INSERT INTO info_class (id, module_id, column_id, name, sort, description, create_by, create_time, del_flag, tenant_code)
SELECT 10103, 'INFO_MODULE', 101, '行业资讯', 3, '行业资讯速递', 'system', CURRENT_TIMESTAMP, '0', ''
WHERE NOT EXISTS (SELECT 1 FROM info_class WHERE module_id = 'INFO_MODULE' AND name = '行业资讯' AND del_flag = '0');
COMMENT ON COLUMN info_column.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_column.module_id IS '模块ID（区分不同业务来源）';
COMMENT ON COLUMN info_column.name IS '栏目名称';
COMMENT ON COLUMN info_column.sort IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_column.manager_auth IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论，可组合)';
COMMENT ON COLUMN info_column.background_type IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN info_column.background_color IS '背景色';
COMMENT ON COLUMN info_column.background_image IS '背景图URL';
COMMENT ON COLUMN info_column.description IS '栏目简介';
COMMENT ON COLUMN info_column.logo IS 'Logo图标URL';
COMMENT ON COLUMN info_column.application IS '关联应用标识(JSON)';
COMMENT ON COLUMN info_column.application_name IS '关联应用名称(JSON，与application对应)';
COMMENT ON COLUMN info_column.title IS '展示标题';
COMMENT ON COLUMN info_column.font_size IS '字体大小';
COMMENT ON COLUMN info_column.font_color IS '字体颜色';
COMMENT ON COLUMN info_column.user_list IS '可见权限用户ID列表(JSON，兼容旧版权限配置)';
COMMENT ON COLUMN info_column.create_by IS '创建者';
COMMENT ON COLUMN info_column.create_time IS '创建时间';
COMMENT ON COLUMN info_column.update_by IS '更新者';
COMMENT ON COLUMN info_column.update_time IS '更新时间';
COMMENT ON COLUMN info_column.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_column.tenant_code IS '租户编码';
COMMENT ON COLUMN info_class.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_class.module_id IS '模块ID';
COMMENT ON COLUMN info_class.column_id IS '所属栏目ID';
COMMENT ON COLUMN info_class.name IS '分类名称';
COMMENT ON COLUMN info_class.sort IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_class.manager_auth IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论，可组合)';
COMMENT ON COLUMN info_class.background_type IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN info_class.background_color IS '背景色';
COMMENT ON COLUMN info_class.background_image IS '背景图URL';
COMMENT ON COLUMN info_class.description IS '分类简介';
COMMENT ON COLUMN info_class.logo IS 'Logo图标URL';
COMMENT ON COLUMN info_class.application IS '关联应用标识(JSON)';
COMMENT ON COLUMN info_class.application_name IS '关联应用名称(JSON，与application对应)';
COMMENT ON COLUMN info_class.title IS '展示标题';
COMMENT ON COLUMN info_class.font_size IS '字体大小';
COMMENT ON COLUMN info_class.font_color IS '字体颜色';
COMMENT ON COLUMN info_class.user_list IS '可见权限用户ID列表(JSON，兼容旧版权限配置)';
COMMENT ON COLUMN info_class.create_by IS '创建者';
COMMENT ON COLUMN info_class.create_time IS '创建时间';
COMMENT ON COLUMN info_class.update_by IS '更新者';
COMMENT ON COLUMN info_class.update_time IS '更新时间';
COMMENT ON COLUMN info_class.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_class.tenant_code IS '租户编码';
COMMENT ON COLUMN info_article.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article.article_title IS '文章标题';
COMMENT ON COLUMN info_article.article_content IS '文章正文（富文本HTML）';
COMMENT ON COLUMN info_article.module_id IS '模块ID';
COMMENT ON COLUMN info_article.column_id IS '栏目ID';
COMMENT ON COLUMN info_article.class_id IS '分类ID';
COMMENT ON COLUMN info_article.user_id IS '发布用户ID';
COMMENT ON COLUMN info_article.user_name IS '发布用户名';
COMMENT ON COLUMN info_article.user_photo IS '发布用户头像URL';
COMMENT ON COLUMN info_article.read_count IS '阅读数';
COMMENT ON COLUMN info_article.like_count IS '点赞数';
COMMENT ON COLUMN info_article.comment_count IS '评论数';
COMMENT ON COLUMN info_article.share_count IS '分享数';
COMMENT ON COLUMN info_article.top_flag IS '置顶标志(0否 1是)';
COMMENT ON COLUMN info_article.top_date IS '置顶时间';
COMMENT ON COLUMN info_article.elite_flag IS '加精标志(0否 1是)';
COMMENT ON COLUMN info_article.elite_date IS '加精时间';
COMMENT ON COLUMN info_article.audit_status IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN info_article.audit_date IS '审核时间';
COMMENT ON COLUMN info_article.audit_user_id IS '审核人ID';
COMMENT ON COLUMN info_article.audit_remark IS '审核意见';
COMMENT ON COLUMN info_article.banner_flag IS '轮播标志(0否 1是，轮播数据源)';
COMMENT ON COLUMN info_article.video_type IS '视频类型(非空即视频文章，如tudou/youku等)';
COMMENT ON COLUMN info_article.online_video IS '在线视频地址';
COMMENT ON COLUMN info_article.video_url IS '视频文件URL';
COMMENT ON COLUMN info_article.special IS '所属专题ID';
COMMENT ON COLUMN info_article.class_if_cation IS '文章分类关键词/归类';
COMMENT ON COLUMN info_article.catalogue IS '目录/汇编标识';
COMMENT ON COLUMN info_article.show_company_user IS '可见用户白名单(JSON，逗号分隔ID)';
COMMENT ON COLUMN info_article.show_company_dept IS '可见部门白名单(JSON)';
COMMENT ON COLUMN info_article.show_company_role IS '可见角色白名单(JSON)';
COMMENT ON COLUMN info_article.need_audit IS '是否需要审核(0直接发布 1待审核)，配合栏目配置';
COMMENT ON COLUMN info_article.audit_user_list IS '指定审核人列表(JSON)';
COMMENT ON COLUMN info_article.create_by IS '创建者';
COMMENT ON COLUMN info_article.create_time IS '创建时间';
COMMENT ON COLUMN info_article.update_by IS '更新者';
COMMENT ON COLUMN info_article.update_time IS '更新时间';
COMMENT ON COLUMN info_article.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article.tenant_code IS '租户编码';
COMMENT ON COLUMN info_article_reply.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_reply.article_id IS '文章ID';
COMMENT ON COLUMN info_article_reply.reply_id IS '父回复ID(为空表示一级回复)';
COMMENT ON COLUMN info_article_reply.user_id IS '回复用户ID';
COMMENT ON COLUMN info_article_reply.user_name IS '回复用户名';
COMMENT ON COLUMN info_article_reply.user_photo IS '回复用户头像URL';
COMMENT ON COLUMN info_article_reply.top_flag IS '置顶标志(0否 1是)';
COMMENT ON COLUMN info_article_reply.top_date IS '置顶时间';
COMMENT ON COLUMN info_article_reply.elite_flag IS '加精标志(0否 1是)';
COMMENT ON COLUMN info_article_reply.elite_date IS '加精时间';
COMMENT ON COLUMN info_article_reply.audit_status IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN info_article_reply.audit_date IS '审核时间';
COMMENT ON COLUMN info_article_reply.audit_user_id IS '审核人ID';
COMMENT ON COLUMN info_article_reply.is_acception IS '是否被采纳为最佳回复(0否 1是)';
COMMENT ON COLUMN info_article_reply.sort IS '排序号(同级回复内生效)';
COMMENT ON COLUMN info_article_reply.create_by IS '创建者';
COMMENT ON COLUMN info_article_reply.create_time IS '创建时间';
COMMENT ON COLUMN info_article_reply.update_by IS '更新者';
COMMENT ON COLUMN info_article_reply.update_time IS '更新时间';
COMMENT ON COLUMN info_article_reply.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article_reply.tenant_code IS '租户编码';
COMMENT ON COLUMN info_article_reply_content.id IS '主键ID（雪花算法生成，与回复表ID同值）';
COMMENT ON COLUMN info_article_reply_content.handler_reply_content IS '回复正文（富文本HTML）';
COMMENT ON COLUMN info_article_reply_content.create_by IS '创建者';
COMMENT ON COLUMN info_article_reply_content.create_time IS '创建时间';
COMMENT ON COLUMN info_article_reply_content.update_by IS '更新者';
COMMENT ON COLUMN info_article_reply_content.update_time IS '更新时间';
COMMENT ON COLUMN info_article_reply_content.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article_like.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_like.article_id IS '文章ID';
COMMENT ON COLUMN info_article_like.user_id IS '点赞用户ID';
COMMENT ON COLUMN info_article_like.user_name IS '点赞用户名';
COMMENT ON COLUMN info_article_like.create_time IS '点赞时间';
COMMENT ON COLUMN info_article_like.tenant_code IS '租户编码';
COMMENT ON COLUMN info_article_collection.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_collection.article_id IS '文章ID';
COMMENT ON COLUMN info_article_collection.user_id IS '收藏用户ID';
COMMENT ON COLUMN info_article_collection.user_name IS '收藏用户名';
COMMENT ON COLUMN info_article_collection.create_time IS '收藏时间';
COMMENT ON COLUMN info_article_collection.tenant_code IS '租户编码';
COMMENT ON COLUMN info_article_read.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_read.article_id IS '文章ID';
COMMENT ON COLUMN info_article_read.user_id IS '阅读用户ID';
COMMENT ON COLUMN info_article_read.read_time IS '阅读时间';
COMMENT ON COLUMN info_article_read.tenant_code IS '租户编码';
COMMENT ON COLUMN info_notice.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_notice.type IS '消息类型(如notice公告/reply回复提醒等)';
COMMENT ON COLUMN info_notice.title IS '标题';
COMMENT ON COLUMN info_notice.content IS '内容';
COMMENT ON COLUMN info_notice.source_type IS '来源类型(如ARTICLE/REPLY等)';
COMMENT ON COLUMN info_notice.source_id IS '来源ID(如文章ID)';
COMMENT ON COLUMN info_notice.source_user_id IS '触发用户ID';
COMMENT ON COLUMN info_notice.source_user_name IS '触发用户名';
COMMENT ON COLUMN info_notice.target_user_id IS '接收用户ID(为空表示全员)';
COMMENT ON COLUMN info_notice.url IS '跳转链接';
COMMENT ON COLUMN info_notice.is_read IS '是否已读(0未读 1已读)';
COMMENT ON COLUMN info_notice.read_time IS '阅读时间';
COMMENT ON COLUMN info_notice.create_by IS '创建者';
COMMENT ON COLUMN info_notice.create_time IS '创建时间';
COMMENT ON COLUMN info_notice.update_by IS '更新者';
COMMENT ON COLUMN info_notice.update_time IS '更新时间';
COMMENT ON COLUMN info_notice.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_notice.tenant_code IS '租户编码';
COMMENT ON COLUMN info_special.id IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_special.special_name IS '专题名称';
COMMENT ON COLUMN info_special.topic_category IS '专题分类';
COMMENT ON COLUMN info_special.carousel_column IS '轮播栏目ID';
COMMENT ON COLUMN info_special.title IS '专题页标题';
COMMENT ON COLUMN info_special.color IS '主题颜色';
COMMENT ON COLUMN info_special.style IS '展示样式(1图文 2列表等，对齐旧style)';
COMMENT ON COLUMN info_special.font_size IS '字体大小';
COMMENT ON COLUMN info_special.title_background IS '标题背景(0无 1色 2图)';
COMMENT ON COLUMN info_special.title_background_color IS '标题背景色(支持渐变JSON)';
COMMENT ON COLUMN info_special.title_background_image_url IS '标题背景图URL';
COMMENT ON COLUMN info_special.cover_image_url IS '封面图URL(多图逗号分隔)';
COMMENT ON COLUMN info_special.logo_image_url IS 'Logo图URL';
COMMENT ON COLUMN info_special.middle_image_url IS '中间展示图组(JSON数组[{img,url}])';
COMMENT ON COLUMN info_special.application IS '关联应用(JSON数组)';
COMMENT ON COLUMN info_special.is_display IS '是否显示(1显示 0隐藏)';
COMMENT ON COLUMN info_special.setting_background IS '应用区背景(0无 1色 2图)';
COMMENT ON COLUMN info_special.setting_background_color IS '应用区背景色(支持渐变JSON)';
COMMENT ON COLUMN info_special.setting_background_image_url IS '应用区背景图URL';
COMMENT ON COLUMN info_special.related_topic IS '关联专题ID列表(JSON数组)';
COMMENT ON COLUMN info_special.description IS '专题简介(富文本)';
COMMENT ON COLUMN info_special.select_column_type IS '选择栏目与分类配置(JSON数组[{columnId,classifyIds}])';
COMMENT ON COLUMN info_special.create_name IS '新建人姓名';
COMMENT ON COLUMN info_special.sort IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_special.status IS '状态(1启用 0停用，冗余is_display对齐运营语义)';
COMMENT ON COLUMN info_special.create_by IS '创建者';
COMMENT ON COLUMN info_special.create_time IS '创建时间';
COMMENT ON COLUMN info_special.update_by IS '更新者';
COMMENT ON COLUMN info_special.update_time IS '更新时间';
COMMENT ON COLUMN info_special.del_flag IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_special.tenant_code IS '租户编码';