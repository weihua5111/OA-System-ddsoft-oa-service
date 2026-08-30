-- ============================================================================
-- 信息文章发布平台 DDL（PostgreSQL）
-- ----------------------------------------------------------------------------
-- 模块: flowengine-community (info)
-- 对齐旧系统: article_info / article_reply_info / article_reply_content /
--            community_article_like / community_article_collection /
--            community_article_read / knowledge_column / knowledge_class /
--            community_notice / article_setting(special)
-- 数据库: PostgreSQL 15+
-- 说明: 使用 IF NOT EXISTS 保证幂等, 可重复执行
-- 作者: flowengine
-- 日期: 2026-08-30
-- ============================================================================

-- ============================================================================
-- 1. info_column - 信息栏目表（对齐旧表 knowledge_column）
--    栏目是文章的顶级归类, 一个栏目下挂多个分类(info_class)
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_column (
    id              BIGINT       NOT NULL,
    module_id       VARCHAR(64) NOT NULL,
    name            VARCHAR(64) NOT NULL,
    sort            INTEGER      NOT NULL DEFAULT 0,
    manager_auth    VARCHAR(7),
    background_type INTEGER,
    background_color VARCHAR(20),
    background_image VARCHAR(500),
    description     VARCHAR(500),
    logo            VARCHAR(500),
    application     VARCHAR(4000),
    application_name VARCHAR(4000),
    title           VARCHAR(200),
    font_size       VARCHAR(10),
    font_color      VARCHAR(20),
    user_list       VARCHAR(4000),
    create_by       VARCHAR(64)  DEFAULT '',
    create_time     TIMESTAMP,
    update_by       VARCHAR(64)  DEFAULT '',
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      DEFAULT '0',
    tenant_code     VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_column IS '信息栏目表（对齐旧表 knowledge_column）';
COMMENT ON COLUMN info_column.id               IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_column.module_id        IS '模块ID（区分不同业务来源）';
COMMENT ON COLUMN info_column.name             IS '栏目名称';
COMMENT ON COLUMN info_column.sort             IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_column.manager_auth     IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论, 可组合)';
COMMENT ON COLUMN info_column.background_type  IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN info_column.background_color IS '背景色';
COMMENT ON COLUMN info_column.background_image IS '背景图URL';
COMMENT ON COLUMN info_column.description      IS '栏目简介';
COMMENT ON COLUMN info_column.logo             IS 'Logo图标URL';
COMMENT ON COLUMN info_column.application      IS '关联应用标识(JSON)';
COMMENT ON COLUMN info_column.application_name IS '关联应用名称(JSON, 与application对应)';
COMMENT ON COLUMN info_column.title            IS '展示标题';
COMMENT ON COLUMN info_column.font_size        IS '字体大小';
COMMENT ON COLUMN info_column.font_color       IS '字体颜色';
COMMENT ON COLUMN info_column.user_list        IS '可见权限用户ID列表(JSON, 兼容旧版权限配置)';
COMMENT ON COLUMN info_column.create_by        IS '创建者';
COMMENT ON COLUMN info_column.create_time      IS '创建时间';
COMMENT ON COLUMN info_column.update_by        IS '更新者';
COMMENT ON COLUMN info_column.update_time      IS '更新时间';
COMMENT ON COLUMN info_column.del_flag         IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_column.tenant_code      IS '租户编码';

-- 主键
DO $$ BEGIN ALTER TABLE info_column ADD CONSTRAINT info_column_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
-- 索引
CREATE INDEX IF NOT EXISTS idx_info_column_module_del ON info_column (module_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_column_sort        ON info_column (sort);

-- ============================================================================
-- 2. info_class - 信息分类表（对齐旧表 knowledge_class）
--    分类挂在栏目下, 文章可直接归属到分类
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_class (
    id               BIGINT       NOT NULL,
    module_id        VARCHAR(64) NOT NULL,
    column_id        VARCHAR(64) NOT NULL,
    name             VARCHAR(64) NOT NULL,
    sort             INTEGER      NOT NULL DEFAULT 0,
    manager_auth     VARCHAR(7),
    background_type  INTEGER,
    background_color VARCHAR(20),
    background_image VARCHAR(500),
    description      VARCHAR(500),
    logo             VARCHAR(500),
    application      VARCHAR(4000),
    application_name VARCHAR(4000),
    title            VARCHAR(200),
    font_size        VARCHAR(10),
    font_color       VARCHAR(20),
    user_list        VARCHAR(4000),
    create_by        VARCHAR(64)  DEFAULT '',
    create_time      TIMESTAMP,
    update_by        VARCHAR(64)  DEFAULT '',
    update_time      TIMESTAMP,
    del_flag         CHAR(1)      DEFAULT '0',
    tenant_code      VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_class IS '信息分类表（对齐旧表 knowledge_class）';
COMMENT ON COLUMN info_class.id               IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_class.module_id        IS '模块ID';
COMMENT ON COLUMN info_class.column_id        IS '所属栏目ID';
COMMENT ON COLUMN info_class.name             IS '分类名称';
COMMENT ON COLUMN info_class.sort             IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_class.manager_auth     IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论, 可组合)';
COMMENT ON COLUMN info_class.background_type  IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN info_class.background_color IS '背景色';
COMMENT ON COLUMN info_class.background_image IS '背景图URL';
COMMENT ON COLUMN info_class.description      IS '分类简介';
COMMENT ON COLUMN info_class.logo             IS 'Logo图标URL';
COMMENT ON COLUMN info_class.application      IS '关联应用标识(JSON)';
COMMENT ON COLUMN info_class.application_name IS '关联应用名称(JSON, 与application对应)';
COMMENT ON COLUMN info_class.title            IS '展示标题';
COMMENT ON COLUMN info_class.font_size        IS '字体大小';
COMMENT ON COLUMN info_class.font_color       IS '字体颜色';
COMMENT ON COLUMN info_class.user_list        IS '可见权限用户ID列表(JSON, 兼容旧版权限配置)';
COMMENT ON COLUMN info_class.create_by        IS '创建者';
COMMENT ON COLUMN info_class.create_time      IS '创建时间';
COMMENT ON COLUMN info_class.update_by        IS '更新者';
COMMENT ON COLUMN info_class.update_time      IS '更新时间';
COMMENT ON COLUMN info_class.del_flag         IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_class.tenant_code      IS '租户编码';

DO $$ BEGIN ALTER TABLE info_class ADD CONSTRAINT info_class_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE INDEX IF NOT EXISTS idx_info_class_column_del ON info_class (column_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_class_module_del ON info_class (module_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_class_sort        ON info_class (sort);

-- ============================================================================
-- 3. info_article - 信息文章表（对齐旧表 article_info）
--    信息平台核心主表: 文章 + 运营属性 + 发布可见范围
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article (
    id                 BIGINT        NOT NULL,
    article_title      VARCHAR(200)  NOT NULL,
    article_content    TEXT           NOT NULL,
    module_id          VARCHAR(64),
    column_id          VARCHAR(64),
    class_id           VARCHAR(64),
    user_id            VARCHAR(64),
    user_name          VARCHAR(100),
    user_photo         VARCHAR(500),
    read_count         INTEGER       NOT NULL DEFAULT 0,
    like_count         INTEGER       NOT NULL DEFAULT 0,
    comment_count      INTEGER       NOT NULL DEFAULT 0,
    share_count        INTEGER       NOT NULL DEFAULT 0,
    top_flag           CHAR(1)       DEFAULT '0',
    top_date           TIMESTAMP,
    elite_flag         CHAR(1)       DEFAULT '0',
    elite_date         TIMESTAMP,
    audit_status       CHAR(1)       DEFAULT '0',
    audit_date         TIMESTAMP,
    audit_user_id      VARCHAR(64),
    audit_remark       VARCHAR(500),
    banner_flag        CHAR(1)       DEFAULT '0',
    video_type         VARCHAR(20),
    online_video       VARCHAR(500),
    video_url          VARCHAR(500),
    special            VARCHAR(64),
    class_if_cation    VARCHAR(64),
    catalogue          VARCHAR(64),
    show_company_user  VARCHAR(4000),
    show_company_dept  VARCHAR(4000),
    show_company_role  VARCHAR(4000),
    need_audit         CHAR(1)       DEFAULT '1',
    audit_user_list    VARCHAR(4000),
    create_by          VARCHAR(64)   DEFAULT '',
    create_time        TIMESTAMP,
    update_by          VARCHAR(64)   DEFAULT '',
    update_time        TIMESTAMP,
    del_flag           CHAR(1)       DEFAULT '0',
    tenant_code        VARCHAR(20)   DEFAULT ''
);

-- ---- 20260826 对齐旧表 cms_article 字段补回 ----
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS link              VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS color             VARCHAR(20);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS image            VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS keywords         VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS description      VARCHAR(1000);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS weight           INTEGER      DEFAULT 0;
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS weight_date      TIMESTAMP;
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS hits             INTEGER      DEFAULT 0;
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS posid            VARCHAR(100);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS custom_content_view VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS view_config      VARCHAR(2000);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS begin_date       TIMESTAMP;
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS end_date         TIMESTAMP;

-- ---- 20260826 对齐旧 article_info 字段（发布文章图截图 1:1 还原）----
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS cover_type       VARCHAR(50);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS tags             VARCHAR(4000);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS is_sticky        CHAR(1)      DEFAULT '0';
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS app_list         VARCHAR(4000);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS app_type         VARCHAR(50);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_flag   CHAR(1)      DEFAULT '0';
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS release_scope    VARCHAR(20);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS cover_bg_type    VARCHAR(10);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS cover_bg_color   VARCHAR(20);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS cover_bg_image   VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS select_article   VARCHAR(4000);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS files            TEXT;

-- ---- 20260826 活动/视频联动字段 ----
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_name         VARCHAR(200);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_location    VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_start       VARCHAR(50);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_end         VARCHAR(50);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_reward      VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_max_join    INTEGER DEFAULT 0;
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS activity_join_deadline VARCHAR(50);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS video_cover         VARCHAR(500);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS video_duration      INTEGER DEFAULT 0;
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS video_intro          VARCHAR(1000);

-- ---- 20260827 二次对齐旧 article_info 字段（评论/活动作品/视频级联）----
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS comment_switch      CHAR(1)      DEFAULT '0';
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS upload_works_flag   CHAR(1)      DEFAULT '0';
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS layout_style        VARCHAR(20);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS selected_menu       VARCHAR(64);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS new_video_type     VARCHAR(10);
ALTER TABLE info_article ADD COLUMN IF NOT EXISTS new_video_type_content VARCHAR(4000);

COMMENT ON TABLE  info_article IS '信息文章表（对齐旧表 article_info）';
COMMENT ON COLUMN info_article.id                 IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article.article_title      IS '文章标题';
COMMENT ON COLUMN info_article.article_content    IS '文章正文（富文本HTML）';
COMMENT ON COLUMN info_article.module_id          IS '模块ID';
COMMENT ON COLUMN info_article.column_id          IS '栏目ID';
COMMENT ON COLUMN info_article.class_id           IS '分类ID';
COMMENT ON COLUMN info_article.user_id            IS '发布用户ID';
COMMENT ON COLUMN info_article.user_name          IS '发布用户名';
COMMENT ON COLUMN info_article.user_photo         IS '发布用户头像URL';
COMMENT ON COLUMN info_article.read_count         IS '阅读数（冗余计数, 阅读记录表去重）';
COMMENT ON COLUMN info_article.like_count         IS '点赞数（冗余计数）';
COMMENT ON COLUMN info_article.comment_count      IS '评论数（冗余计数）';
COMMENT ON COLUMN info_article.share_count        IS '分享数（冗余计数）';
COMMENT ON COLUMN info_article.top_flag          IS '置顶标志(0否 1是)';
COMMENT ON COLUMN info_article.top_date          IS '置顶时间';
COMMENT ON COLUMN info_article.elite_flag        IS '加精标志(0否 1是)';
COMMENT ON COLUMN info_article.elite_date        IS '加精时间';
COMMENT ON COLUMN info_article.audit_status      IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN info_article.audit_date        IS '审核时间';
COMMENT ON COLUMN info_article.audit_user_id     IS '审核人ID';
COMMENT ON COLUMN info_article.audit_remark      IS '审核意见';
COMMENT ON COLUMN info_article.banner_flag      IS '轮播标志(0否 1是, 轮播数据源)';
COMMENT ON COLUMN info_article.video_type        IS '视频类型(非空即视频文章, 如tudou/youku等)';
COMMENT ON COLUMN info_article.online_video      IS '在线视频地址';
COMMENT ON COLUMN info_article.video_url        IS '视频文件URL';
COMMENT ON COLUMN info_article.special           IS '所属专题ID';
COMMENT ON COLUMN info_article.class_if_cation  IS '文章分类关键词/归类';
COMMENT ON COLUMN info_article.catalogue        IS '目录/汇编标识';
COMMENT ON COLUMN info_article.show_company_user IS '可见用户白名单(JSON, 逗号分隔ID)';
COMMENT ON COLUMN info_article.show_company_dept IS '可见部门白名单(JSON)';
COMMENT ON COLUMN info_article.show_company_role IS '可见角色白名单(JSON)';
COMMENT ON COLUMN info_article.need_audit       IS '是否需要审核(0直接发布 1待审核), 配合栏目配置';
COMMENT ON COLUMN info_article.audit_user_list  IS '指定审核人列表(JSON)';
COMMENT ON COLUMN info_article.create_by        IS '创建者';
COMMENT ON COLUMN info_article.create_time      IS '创建时间';
COMMENT ON COLUMN info_article.update_by        IS '更新者';
COMMENT ON COLUMN info_article.update_time      IS '更新时间';
COMMENT ON COLUMN info_article.del_flag          IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article.tenant_code      IS '租户编码';
COMMENT ON COLUMN info_article.link             IS '外部链接（CMS外链文章, 填了直接跳转而非展示正文）';
COMMENT ON COLUMN info_article.color            IS '标题颜色（red/green/blue/yellow/orange 或 hex）';
COMMENT ON COLUMN info_article.image           IS '文章图片（封面图, 独立于articleContent内的img）';
COMMENT ON COLUMN info_article.keywords         IS '关键字（SEO标签, 逗号分隔）';
COMMENT ON COLUMN info_article.description      IS '描述/摘要（用于SEO和列表预览）';
COMMENT ON COLUMN info_article.weight           IS '权重（越大越靠前, 配合weightDate期限使用, 默认0）';
COMMENT ON COLUMN info_article.weight_date      IS '权重期限（超过此时间后weight自动失效）';
COMMENT ON COLUMN info_article.hits            IS '点击数（与readCount冗余, 旧cms字段名保留以对齐接口）';
COMMENT ON COLUMN info_article.posid           IS '推荐位（多选, 逗号分隔：1首页焦点图 2栏目页文章推荐）';
COMMENT ON COLUMN info_article.custom_content_view IS '自定义内容视图（自定义模板路径）';
COMMENT ON COLUMN info_article.view_config      IS '视图参数（JSON字符串, 配合customContentView使用）';
COMMENT ON COLUMN info_article.begin_date      IS '生效开始时间（NULL表示立即生效）';
COMMENT ON COLUMN info_article.end_date        IS '生效结束时间（NULL表示长期有效）';
COMMENT ON COLUMN info_article.cover_type      IS '封面类型（none无图 attach附图 big大图 three三图 cover_big封面大图 title_h标题横图 comment_open评论审批开 comment_close评论关闭）';
COMMENT ON COLUMN info_article.tags            IS '标签（JSON数组[{id,name}]）';
COMMENT ON COLUMN info_article.is_sticky       IS '置顶滚动（0否 1是）';
COMMENT ON COLUMN info_article.app_list        IS '选择应用（JSON数组[appId,...]）';
COMMENT ON COLUMN info_article.app_type       IS '应用样式（square方样式/circle圆样式/...）';
COMMENT ON COLUMN info_article.activity_flag   IS '活动标志（0否 1是）';
COMMENT ON COLUMN info_article.release_scope  IS '发布范围（public公开 dept部门 role角色 user用户）';
COMMENT ON COLUMN info_article.cover_bg_type  IS '封面背景类型（1颜色 2图片）';
COMMENT ON COLUMN info_article.cover_bg_color IS '封面背景颜色（hex）';
COMMENT ON COLUMN info_article.cover_bg_image IS '封面背景图片URL（与coverBgColor二选一）';
COMMENT ON COLUMN info_article.select_article  IS '关联文章ID（多用于专题聚合）';
COMMENT ON COLUMN info_article.files           IS '附件列表（JSON数组[{name,url,size,type}]）';
COMMENT ON COLUMN info_article.activity_name    IS '活动名称';
COMMENT ON COLUMN info_article.activity_location IS '活动地点';
COMMENT ON COLUMN info_article.activity_start   IS '活动开始时间（ISO）';
COMMENT ON COLUMN info_article.activity_end    IS '活动结束时间（ISO）';
COMMENT ON COLUMN info_article.activity_reward IS '活动奖励描述';
COMMENT ON COLUMN info_article.activity_max_join IS '最多参与人数（0=不限）';
COMMENT ON COLUMN info_article.activity_join_deadline IS '活动报名截止时间（ISO）';
COMMENT ON COLUMN info_article.video_cover     IS '视频封面图URL';
COMMENT ON COLUMN info_article.video_duration  IS '视频时长（秒）';
COMMENT ON COLUMN info_article.video_intro     IS '视频简介';
COMMENT ON COLUMN info_article.comment_switch   IS '评论开关（0开 1关, 独立于needAudit审核开关）';
COMMENT ON COLUMN info_article.upload_works_flag IS '活动允许上传作品（0否 1是）';
COMMENT ON COLUMN info_article.layout_style    IS '视频详情样式（样式1/样式2）';
COMMENT ON COLUMN info_article.selected_menu    IS '视频选择菜单ID（指向菜单树节点）';
COMMENT ON COLUMN info_article.new_video_type  IS '视频类型（1本地上传 2第三方嵌入 3轮播图）';
COMMENT ON COLUMN info_article.new_video_type_content IS '视频类型内容（本地上传URL/第三方嵌入链接/轮播图ID）';

DO $$ BEGIN ALTER TABLE info_article ADD CONSTRAINT info_article_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE INDEX IF NOT EXISTS idx_info_article_audit_del    ON info_article (audit_status, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_banner_del    ON info_article (banner_flag, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_class_del     ON info_article (class_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_column_del    ON info_article (column_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_create_time   ON info_article (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_info_article_title         ON info_article (article_title);
CREATE INDEX IF NOT EXISTS idx_info_article_top_elite     ON info_article (top_flag, elite_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_user_del      ON info_article (user_id, del_flag);

-- ============================================================================
-- 4. info_article_reply - 信息回复表（对齐旧表 article_reply_info）
--    两级回复结构: reply_id 为空时为一级回复, 否则指向父回复ID
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article_reply (
    id             BIGINT       NOT NULL,
    article_id     VARCHAR(64) NOT NULL,
    reply_id       VARCHAR(64),
    user_id        VARCHAR(64) NOT NULL,
    user_name      VARCHAR(100),
    user_photo     VARCHAR(500),
    top_flag       CHAR(1)      DEFAULT '0',
    top_date       TIMESTAMP,
    elite_flag     CHAR(1)      DEFAULT '0',
    elite_date     TIMESTAMP,
    audit_status   CHAR(1)      DEFAULT '1',
    audit_date     TIMESTAMP,
    audit_user_id  VARCHAR(64),
    is_acception   CHAR(1)      DEFAULT '0',
    sort           INTEGER      NOT NULL DEFAULT 0,
    create_by      VARCHAR(64)  DEFAULT '',
    create_time    TIMESTAMP,
    update_by      VARCHAR(64)  DEFAULT '',
    update_time    TIMESTAMP,
    del_flag       CHAR(1)      DEFAULT '0',
    tenant_code    VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_article_reply IS '信息回复表（对齐旧表 article_reply_info）';
COMMENT ON COLUMN info_article_reply.id             IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_reply.article_id     IS '文章ID';
COMMENT ON COLUMN info_article_reply.reply_id       IS '父回复ID(为空表示一级回复)';
COMMENT ON COLUMN info_article_reply.user_id        IS '回复用户ID';
COMMENT ON COLUMN info_article_reply.user_name      IS '回复用户名';
COMMENT ON COLUMN info_article_reply.user_photo     IS '回复用户头像URL';
COMMENT ON COLUMN info_article_reply.top_flag       IS '置顶标志(0否 1是)';
COMMENT ON COLUMN info_article_reply.top_date       IS '置顶时间';
COMMENT ON COLUMN info_article_reply.elite_flag     IS '加精标志(0否 1是)';
COMMENT ON COLUMN info_article_reply.elite_date     IS '加精时间';
COMMENT ON COLUMN info_article_reply.audit_status   IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN info_article_reply.audit_date     IS '审核时间';
COMMENT ON COLUMN info_article_reply.audit_user_id  IS '审核人ID';
COMMENT ON COLUMN info_article_reply.is_acception   IS '是否被采纳为最佳回复(0否 1是)';
COMMENT ON COLUMN info_article_reply.sort           IS '排序号(同级回复内生效)';
COMMENT ON COLUMN info_article_reply.create_by      IS '创建者';
COMMENT ON COLUMN info_article_reply.create_time    IS '创建时间';
COMMENT ON COLUMN info_article_reply.update_by      IS '更新者';
COMMENT ON COLUMN info_article_reply.update_time    IS '更新时间';
COMMENT ON COLUMN info_article_reply.del_flag       IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article_reply.tenant_code    IS '租户编码';

DO $$ BEGIN ALTER TABLE info_article_reply ADD CONSTRAINT info_article_reply_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE INDEX IF NOT EXISTS idx_info_reply_article_del ON info_article_reply (article_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_reply_parent_del   ON info_article_reply (reply_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_reply_user_del     ON info_article_reply (user_id, del_flag);

-- ============================================================================
-- 5. info_article_reply_content - 信息回复内容表（对齐旧表 article_reply_content）
--    与回复一对一的富文本内容, 主键与回复表ID同值（由应用层编码保证）
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article_reply_content (
    id                    BIGINT      NOT NULL,
    handler_reply_content TEXT        NOT NULL,
    create_by             VARCHAR(64) DEFAULT '',
    create_time           TIMESTAMP,
    update_by             VARCHAR(64) DEFAULT '',
    update_time           TIMESTAMP,
    del_flag              CHAR(1)     DEFAULT '0'
);

-- 补齐基类字段（CommunityBasePO 定义了 tenant_code）
ALTER TABLE info_article_reply_content ADD COLUMN IF NOT EXISTS tenant_code VARCHAR(20) DEFAULT '';

COMMENT ON TABLE  info_article_reply_content IS '信息回复内容表（对齐旧表 article_reply_content）';
COMMENT ON COLUMN info_article_reply_content.id                    IS '主键ID（雪花算法生成, 与回复表ID同值）';
COMMENT ON COLUMN info_article_reply_content.handler_reply_content IS '回复正文（富文本HTML）';
COMMENT ON COLUMN info_article_reply_content.create_by             IS '创建者';
COMMENT ON COLUMN info_article_reply_content.create_time           IS '创建时间';
COMMENT ON COLUMN info_article_reply_content.update_by             IS '更新者';
COMMENT ON COLUMN info_article_reply_content.update_time           IS '更新时间';
COMMENT ON COLUMN info_article_reply_content.del_flag              IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article_reply_content.tenant_code           IS '租户编码';

DO $$ BEGIN ALTER TABLE info_article_reply_content ADD CONSTRAINT info_article_reply_content_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;

-- ============================================================================
-- 6. info_article_reply_like - 信息回复点赞表（对齐旧系统回复点赞功能）
--    幂等保护: 同一用户对同一回复仅一条记录
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article_reply_like (
    id          BIGINT      NOT NULL,
    reply_id    BIGINT      NOT NULL,
    user_id     VARCHAR(64) NOT NULL,
    user_name   VARCHAR(128),
    create_time TIMESTAMP   DEFAULT CURRENT_TIMESTAMP,
    del_flag    CHAR(1)     DEFAULT '0'
);

-- 补齐基类字段（CommunityBasePO 定义了 create_by/update_by/update_time/tenant_code）
ALTER TABLE info_article_reply_like ADD COLUMN IF NOT EXISTS create_by   VARCHAR(64) DEFAULT '';
ALTER TABLE info_article_reply_like ADD COLUMN IF NOT EXISTS update_by   VARCHAR(64) DEFAULT '';
ALTER TABLE info_article_reply_like ADD COLUMN IF NOT EXISTS update_time  TIMESTAMP;
ALTER TABLE info_article_reply_like ADD COLUMN IF NOT EXISTS tenant_code VARCHAR(20) DEFAULT '';

COMMENT ON TABLE  info_article_reply_like IS '信息回复点赞表（对齐旧系统回复点赞功能）';
COMMENT ON COLUMN info_article_reply_like.id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_reply_like.reply_id    IS '回复ID';
COMMENT ON COLUMN info_article_reply_like.user_id     IS '点赞用户ID';
COMMENT ON COLUMN info_article_reply_like.user_name   IS '点赞用户名';
COMMENT ON COLUMN info_article_reply_like.create_time IS '点赞时间';
COMMENT ON COLUMN info_article_reply_like.del_flag    IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_article_reply_like.create_by   IS '创建者';
COMMENT ON COLUMN info_article_reply_like.update_by   IS '更新者';
COMMENT ON COLUMN info_article_reply_like.update_time IS '更新时间';
COMMENT ON COLUMN info_article_reply_like.tenant_code IS '租户编码';

DO $$ BEGIN ALTER TABLE info_article_reply_like ADD CONSTRAINT info_article_reply_like_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
DO $$ BEGIN ALTER TABLE info_article_reply_like ADD CONSTRAINT info_article_reply_like_reply_id_user_id_key UNIQUE (reply_id, user_id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE INDEX IF NOT EXISTS idx_reply_like_reply_id ON info_article_reply_like (reply_id);
CREATE INDEX IF NOT EXISTS idx_reply_like_user_id   ON info_article_reply_like (user_id);

-- ============================================================================
-- 7. info_article_like - 信息文章点赞表（对齐旧表 community_article_like）
--    幂等保护: 同一用户对同一文章仅一条记录
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article_like (
    id          BIGINT       NOT NULL,
    article_id  VARCHAR(64)  NOT NULL,
    user_id     VARCHAR(64)  NOT NULL,
    user_name   VARCHAR(100),
    create_time TIMESTAMP,
    tenant_code VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_article_like IS '信息文章点赞表（对齐旧表 community_article_like）';
COMMENT ON COLUMN info_article_like.id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_like.article_id  IS '文章ID';
COMMENT ON COLUMN info_article_like.user_id     IS '点赞用户ID';
COMMENT ON COLUMN info_article_like.user_name   IS '点赞用户名';
COMMENT ON COLUMN info_article_like.create_time IS '点赞时间';
COMMENT ON COLUMN info_article_like.tenant_code IS '租户编码';

DO $$ BEGIN ALTER TABLE info_article_like ADD CONSTRAINT info_article_like_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_like ON info_article_like (article_id, user_id);
CREATE INDEX IF NOT EXISTS idx_info_like_article       ON info_article_like (article_id);
CREATE INDEX IF NOT EXISTS idx_info_like_user          ON info_article_like (user_id);

-- ============================================================================
-- 8. info_article_collection - 信息文章收藏表（对齐旧表 community_article_collection）
--    幂等保护: 同一用户对同一文章仅一条记录
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article_collection (
    id          BIGINT       NOT NULL,
    article_id  VARCHAR(64)  NOT NULL,
    user_id     VARCHAR(64)  NOT NULL,
    user_name   VARCHAR(100),
    create_time TIMESTAMP,
    tenant_code VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_article_collection IS '信息文章收藏表（对齐旧表 community_article_collection）';
COMMENT ON COLUMN info_article_collection.id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_collection.article_id  IS '文章ID';
COMMENT ON COLUMN info_article_collection.user_id     IS '收藏用户ID';
COMMENT ON COLUMN info_article_collection.user_name   IS '收藏用户名';
COMMENT ON COLUMN info_article_collection.create_time IS '收藏时间';
COMMENT ON COLUMN info_article_collection.tenant_code IS '租户编码';

DO $$ BEGIN ALTER TABLE info_article_collection ADD CONSTRAINT info_article_collection_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_collection ON info_article_collection (article_id, user_id);
CREATE INDEX IF NOT EXISTS idx_info_collection_article      ON info_article_collection (article_id);
CREATE INDEX IF NOT EXISTS idx_info_collection_user         ON info_article_collection (user_id);

-- ============================================================================
-- 9. info_article_read - 信息文章阅读记录表（对齐旧表 community_article_read）
--    同一用户阅读同一文章仅记一次（唯一索引防刷阅读数）
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_article_read (
    id          BIGINT       NOT NULL,
    article_id  VARCHAR(64)  NOT NULL,
    user_id     VARCHAR(64)  NOT NULL,
    read_time   TIMESTAMP,
    tenant_code VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_article_read IS '信息文章阅读记录表（对齐旧表 community_article_read）';
COMMENT ON COLUMN info_article_read.id          IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_article_read.article_id  IS '文章ID';
COMMENT ON COLUMN info_article_read.user_id     IS '阅读用户ID';
COMMENT ON COLUMN info_article_read.read_time   IS '阅读时间';
COMMENT ON COLUMN info_article_read.tenant_code IS '租户编码';

DO $$ BEGIN ALTER TABLE info_article_read ADD CONSTRAINT info_article_read_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_read ON info_article_read (article_id, user_id);
CREATE INDEX IF NOT EXISTS idx_info_read_article       ON info_article_read (article_id);
CREATE INDEX IF NOT EXISTS idx_info_read_user          ON info_article_read (user_id);

-- ============================================================================
-- 10. info_notice - 信息通知公告表（对齐旧表 community_notice）
--     系统消息/公告, type 区分消息类别, source_type 区分来源域
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_notice (
    id               BIGINT       NOT NULL,
    type             VARCHAR(20),
    title            VARCHAR(200),
    content          VARCHAR(1000),
    source_type      VARCHAR(20),
    source_id        VARCHAR(64),
    source_user_id   VARCHAR(64),
    source_user_name VARCHAR(100),
    target_user_id   VARCHAR(64),
    url              VARCHAR(500),
    is_read          CHAR(1)      DEFAULT '0',
    read_time        TIMESTAMP,
    create_by        VARCHAR(64)  DEFAULT '',
    create_time      TIMESTAMP,
    update_by        VARCHAR(64)  DEFAULT '',
    update_time      TIMESTAMP,
    del_flag         CHAR(1)      DEFAULT '0',
    tenant_code      VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_notice IS '信息通知公告表（对齐旧表 community_notice）';
COMMENT ON COLUMN info_notice.id               IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_notice.type             IS '消息类型(如notice公告/reply回复提醒等)';
COMMENT ON COLUMN info_notice.title            IS '标题';
COMMENT ON COLUMN info_notice.content          IS '内容';
COMMENT ON COLUMN info_notice.source_type      IS '来源类型(如ARTICLE/REPLY等)';
COMMENT ON COLUMN info_notice.source_id        IS '来源ID(如文章ID)';
COMMENT ON COLUMN info_notice.source_user_id   IS '触发用户ID';
COMMENT ON COLUMN info_notice.source_user_name IS '触发用户名';
COMMENT ON COLUMN info_notice.target_user_id   IS '接收用户ID(为空表示全员)';
COMMENT ON COLUMN info_notice.url              IS '跳转链接';
COMMENT ON COLUMN info_notice.is_read          IS '是否已读(0未读 1已读)';
COMMENT ON COLUMN info_notice.read_time        IS '阅读时间';
COMMENT ON COLUMN info_notice.create_by        IS '创建者';
COMMENT ON COLUMN info_notice.create_time      IS '创建时间';
COMMENT ON COLUMN info_notice.update_by        IS '更新者';
COMMENT ON COLUMN info_notice.update_time      IS '更新时间';
COMMENT ON COLUMN info_notice.del_flag         IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_notice.tenant_code      IS '租户编码';

DO $$ BEGIN ALTER TABLE info_notice ADD CONSTRAINT info_notice_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE INDEX IF NOT EXISTS idx_info_notice_create_time ON info_notice (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_info_notice_target_del   ON info_notice (target_user_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_notice_type_del     ON info_notice (type, del_flag);

-- ============================================================================
-- 11. info_special - 信息专题表（对齐旧系统专题域 article_setting/special）
--     专题用于将分散的文章组织成主题页面, 含封面与展示样式配置
-- ============================================================================
CREATE TABLE IF NOT EXISTS info_special (
    id                          BIGINT       NOT NULL,
    special_name                VARCHAR(200) NOT NULL,
    topic_category              VARCHAR(64),
    carousel_column             VARCHAR(64),
    title                       VARCHAR(200),
    color                       VARCHAR(20),
    style                       CHAR(1)      DEFAULT '1',
    font_size                   VARCHAR(10),
    title_background            CHAR(1)      DEFAULT '0',
    title_background_color      VARCHAR(200),
    title_background_image_url  VARCHAR(500),
    cover_image_url             VARCHAR(2000),
    logo_image_url              VARCHAR(500),
    middle_image_url            TEXT,
    application                 TEXT,
    is_display                  CHAR(1)      DEFAULT '1',
    setting_background          CHAR(1)      DEFAULT '0',
    setting_background_color    VARCHAR(200),
    setting_background_image_url VARCHAR(500),
    related_topic               TEXT,
    description                 TEXT,
    select_column_type          TEXT,
    create_name                 VARCHAR(100),
    sort                        INTEGER      NOT NULL DEFAULT 0,
    status                      CHAR(1)      DEFAULT '1',
    create_by                   VARCHAR(64)  DEFAULT '',
    create_time                 TIMESTAMP,
    update_by                   VARCHAR(64)  DEFAULT '',
    update_time                 TIMESTAMP,
    del_flag                    CHAR(1)      DEFAULT '0',
    tenant_code                 VARCHAR(20)  DEFAULT ''
);

COMMENT ON TABLE  info_special IS '信息专题表（对齐旧系统专题域 article_setting/special）';
COMMENT ON COLUMN info_special.id                           IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN info_special.special_name                  IS '专题名称';
COMMENT ON COLUMN info_special.topic_category               IS '专题分类';
COMMENT ON COLUMN info_special.carousel_column              IS '轮播栏目ID';
COMMENT ON COLUMN info_special.title                        IS '专题页标题';
COMMENT ON COLUMN info_special.color                        IS '主题颜色';
COMMENT ON COLUMN info_special.style                        IS '展示样式(1图文 2列表等, 对齐旧style)';
COMMENT ON COLUMN info_special.font_size                    IS '字体大小';
COMMENT ON COLUMN info_special.title_background             IS '标题背景(0无 1色 2图)';
COMMENT ON COLUMN info_special.title_background_color       IS '标题背景色(支持渐变JSON)';
COMMENT ON COLUMN info_special.title_background_image_url   IS '标题背景图URL';
COMMENT ON COLUMN info_special.cover_image_url              IS '封面图URL(多图逗号分隔)';
COMMENT ON COLUMN info_special.logo_image_url               IS 'Logo图URL';
COMMENT ON COLUMN info_special.middle_image_url             IS '中间展示图组(JSON数组[{img,url}])';
COMMENT ON COLUMN info_special.application                  IS '关联应用(JSON数组)';
COMMENT ON COLUMN info_special.is_display                   IS '是否显示(1显示 0隐藏)';
COMMENT ON COLUMN info_special.setting_background           IS '应用区背景(0无 1色 2图)';
COMMENT ON COLUMN info_special.setting_background_color     IS '应用区背景色(支持渐变JSON)';
COMMENT ON COLUMN info_special.setting_background_image_url IS '应用区背景图URL';
COMMENT ON COLUMN info_special.related_topic                IS '关联专题ID列表(JSON数组)';
COMMENT ON COLUMN info_special.description                  IS '专题简介(富文本)';
COMMENT ON COLUMN info_special.select_column_type           IS '选择栏目与分类配置(JSON数组[{columnId,classifyIds}])';
COMMENT ON COLUMN info_special.create_name                  IS '新建人姓名';
COMMENT ON COLUMN info_special.sort                          IS '排序号（越小越靠前）';
COMMENT ON COLUMN info_special.status                       IS '状态(1启用 0停用, 冗余is_display对齐运营语义)';
COMMENT ON COLUMN info_special.create_by                    IS '创建者';
COMMENT ON COLUMN info_special.create_time                  IS '创建时间';
COMMENT ON COLUMN info_special.update_by                    IS '更新者';
COMMENT ON COLUMN info_special.update_time                  IS '更新时间';
COMMENT ON COLUMN info_special.del_flag                     IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN info_special.tenant_code                  IS '租户编码';

DO $$ BEGIN ALTER TABLE info_special ADD CONSTRAINT info_special_pkey PRIMARY KEY (id); EXCEPTION WHEN OTHERS THEN NULL; END $$;
CREATE INDEX IF NOT EXISTS idx_info_special_display_del ON info_special (is_display, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_special_sort        ON info_special (sort);

-- ============================================================================
-- End of info_platform_ddl.sql
-- ============================================================================
