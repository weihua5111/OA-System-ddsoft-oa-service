-- =============================================
-- FlowEngine 社区小组模块数据库表结构
-- 版本: 1.0
-- 创建时间: 2026-04-05
-- 描述: 社区小组功能相关表结构
-- =============================================

-- 1. 社区小组信息表
CREATE TABLE IF NOT EXISTS community_group (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group'::regclass),
    group_name      VARCHAR(50) NOT NULL COMMENT '小组名称',
    group_icon      VARCHAR(500) COMMENT '小组图标/头像',
    group_type      VARCHAR(10) NOT NULL DEFAULT '1' COMMENT '小组类型：1-公开 2-私有 3-邀请制',
    category_id     BIGINT COMMENT '小组分类ID',
    announcement    VARCHAR(500) COMMENT '小组公告',
    member_count    INTEGER NOT NULL DEFAULT 0 COMMENT '小组成员数量',
    max_member_count INTEGER NOT NULL DEFAULT 100 COMMENT '最大成员数量',
    follow_count    INTEGER NOT NULL DEFAULT 0 COMMENT '关注数量',
    article_count   INTEGER NOT NULL DEFAULT 0 COMMENT '文章数量',
    group_level     VARCHAR(10) COMMENT '小组等级',
    create_user_id  VARCHAR(64) NOT NULL COMMENT '创建人ID',
    create_user_name VARCHAR(100) COMMENT '创建人名称',
    status          VARCHAR(10) NOT NULL DEFAULT '0' COMMENT '状态：0-正常 1-禁用',
    top_sort        INTEGER DEFAULT 0 COMMENT '置顶排序',
    heat_value      INTEGER DEFAULT 0 COMMENT '热度值',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0存在 1删除）',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group IS '社区小组信息表';
COMMENT ON COLUMN community_group.group_name IS '小组名称';
COMMENT ON COLUMN community_group.group_icon IS '小组图标/头像';
COMMENT ON COLUMN community_group.group_type IS '小组类型：1-公开 2-私有 3-邀请制';
COMMENT ON COLUMN community_group.category_id IS '小组分类ID';
COMMENT ON COLUMN community_group.announcement IS '小组公告';
COMMENT ON COLUMN community_group.member_count IS '小组成员数量';
COMMENT ON COLUMN community_group.max_member_count IS '最大成员数量';
COMMENT ON COLUMN community_group.follow_count IS '关注数量';
COMMENT ON COLUMN community_group.article_count IS '文章数量';
COMMENT ON COLUMN community_group.group_level IS '小组等级';
COMMENT ON COLUMN community_group.create_user_id IS '创建人ID';
COMMENT ON COLUMN community_group.create_user_name IS '创建人名称';
COMMENT ON COLUMN community_group.status IS '状态：0-正常 1-禁用';
COMMENT ON COLUMN community_group.top_sort IS '置顶排序';
COMMENT ON COLUMN community_group.heat_value IS '热度值';

-- 2. 社区小组描述表
CREATE TABLE IF NOT EXISTS community_group_description (
    id                       BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_description'::regclass),
    group_id                BIGINT NOT NULL COMMENT '小组ID',
    description              TEXT COMMENT '小组描述内容（富文本）',
    description_handler      TEXT COMMENT '处理后的描述内容（纯文本）',
    create_by                VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time              TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by                VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time              TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag                 CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code              VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_description IS '社区小组描述表';
COMMENT ON COLUMN community_group_description.group_id IS '小组ID';
COMMENT ON COLUMN community_group_description.description IS '小组描述内容';
COMMENT ON COLUMN community_group_description.description_handler IS '处理后的描述内容';

-- 3. 社区小组成员表
CREATE TABLE IF NOT EXISTS community_group_member (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_member'::regclass),
    group_id       BIGINT NOT NULL COMMENT '小组ID',
    user_id         VARCHAR(64) NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    user_avatar     VARCHAR(500) COMMENT '用户头像',
    identity       VARCHAR(10) NOT NULL DEFAULT '3' COMMENT '身份：1-创建者 2-管理员 3-普通成员',
    discuss_count   INTEGER DEFAULT 0 COMMENT '讨论数',
    reply_count     INTEGER DEFAULT 0 COMMENT '回复数',
    mute_status     VARCHAR(10) DEFAULT '0' COMMENT '禁言状态：0-正常 1-禁言',
    mute_end_time   TIMESTAMP COMMENT '禁言结束时间',
    join_type       VARCHAR(10) COMMENT '加入方式：1-申请加入 2-邀请加入 3-创建',
    join_time       TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_member IS '社区小组成员表';
COMMENT ON COLUMN community_group_member.group_id IS '小组ID';
COMMENT ON COLUMN community_group_member.user_id IS '用户ID';
COMMENT ON COLUMN community_group_member.identity IS '身份：1-创建者 2-管理员 3-普通成员';
COMMENT ON COLUMN community_group_member.mute_status IS '禁言状态';
COMMENT ON COLUMN community_group_member.join_type IS '加入方式';

-- 4. 社区小组申请记录表
CREATE TABLE IF NOT EXISTS community_group_apply (
    id                    BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_apply'::regclass),
    group_id             BIGINT NOT NULL COMMENT '小组ID',
    user_id              VARCHAR(64) NOT NULL COMMENT '申请用户ID',
    user_name            VARCHAR(100) COMMENT '申请用户名称',
    invited_user_id       VARCHAR(64) COMMENT '被邀请用户ID',
    invited_user_name     VARCHAR(100) COMMENT '被邀请用户名称',
    apply_status         VARCHAR(10) NOT NULL COMMENT '申请状态',
    apply_type           VARCHAR(10) COMMENT '申请类型：1-用户申请 2-成员邀请 3-管理员邀请',
    apply_reason         VARCHAR(500) COMMENT '申请理由',
    handler_id           VARCHAR(64) COMMENT '处理人ID',
    handler_name         VARCHAR(100) COMMENT '处理人名称',
    handle_time          TIMESTAMP COMMENT '处理时间',
    handle_remark        VARCHAR(500) COMMENT '处理备注',
    create_by            VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time          TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by            VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time          TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag             CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code          VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_apply IS '社区小组申请记录表';
COMMENT ON COLUMN community_group_apply.apply_status IS '申请状态：1-申请中 2-已拒绝 3-已通过 4-成员邀请中 5-成员邀请已同意 6-成员邀请已拒绝 7-管理员邀请中 8-管理员邀请已同意 9-管理员邀请已拒绝 10-已在小组';
COMMENT ON COLUMN community_group_apply.apply_type IS '申请类型';

-- 5. 社区小组标签表
CREATE TABLE IF NOT EXISTS community_group_label (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_label'::regclass),
    group_id       BIGINT NOT NULL COMMENT '小组ID',
    label_name      VARCHAR(20) NOT NULL COMMENT '标签名称',
    label_color     VARCHAR(20) DEFAULT '#1890ff' COMMENT '标签颜色',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    article_count   INTEGER DEFAULT 0 COMMENT '关联文章数',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_label IS '社区小组标签表';
COMMENT ON COLUMN community_group_label.label_name IS '标签名称';
COMMENT ON COLUMN community_group_label.label_color IS '标签颜色';

-- 6. 社区小组标签关联表
CREATE TABLE IF NOT EXISTS community_group_label_rel (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_label_rel'::regclass),
    group_id       BIGINT NOT NULL COMMENT '小组ID',
    label_id       BIGINT NOT NULL COMMENT '标签ID',
    article_id     BIGINT NOT NULL COMMENT '文章ID',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_label_rel IS '社区小组标签关联表';

-- 7. 社区小组文章表
CREATE TABLE IF NOT EXISTS community_group_article (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_article'::regclass),
    group_id       BIGINT NOT NULL COMMENT '小组ID',
    article_id     BIGINT NOT NULL COMMENT '文章ID',
    user_id        VARCHAR(64) NOT NULL COMMENT '投稿用户ID',
    user_name      VARCHAR(100) COMMENT '投稿用户名称',
    audit_status   VARCHAR(10) DEFAULT '0' COMMENT '审核状态：0-待审核 1-已通过 2-已拒绝',
    auditor_id     VARCHAR(64) COMMENT '审核人ID',
    auditor_name   VARCHAR(100) COMMENT '审核人名称',
    audit_time     TIMESTAMP COMMENT '审核时间',
    audit_remark   VARCHAR(500) COMMENT '审核备注',
    top_flag       VARCHAR(10) DEFAULT '0' COMMENT '是否置顶：0-否 1-是',
    top_sort       INTEGER DEFAULT 0 COMMENT '置顶排序',
    recommend_flag VARCHAR(10) DEFAULT '0' COMMENT '是否推荐：0-否 1-是',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_article IS '社区小组文章表';
COMMENT ON COLUMN community_group_article.audit_status IS '审核状态：0-待审核 1-已通过 2-已拒绝';
COMMENT ON COLUMN community_group_article.top_flag IS '是否置顶';

-- 8. 社区小组关注表
CREATE TABLE IF NOT EXISTS community_group_follow (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_community_group_follow'::regclass),
    group_id       BIGINT NOT NULL COMMENT '小组ID',
    user_id         VARCHAR(64) NOT NULL COMMENT '用户ID',
    user_name       VARCHAR(100) COMMENT '用户名称',
    follow_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志',
    tenant_code     VARCHAR(12) DEFAULT 'default' COMMENT '租户编码'
);

COMMENT ON TABLE community_group_follow IS '社区小组关注表';

-- =============================================
-- 索引创建
-- =============================================

-- community_group 索引
CREATE INDEX idx_group_name ON community_group(group_name);
CREATE INDEX idx_group_type ON community_group(group_type);
CREATE INDEX idx_category_id ON community_group(category_id);
CREATE INDEX idx_create_user ON community_group(create_user_id);
CREATE INDEX idx_status ON community_group(status);
CREATE INDEX idx_heat_value ON community_group(heat_value);
CREATE INDEX idx_del_flag ON community_group(del_flag);

-- community_group_description 索引
CREATE INDEX idx_desc_group_id ON community_group_description(group_id);
CREATE INDEX idx_desc_del_flag ON community_group_description(del_flag);

-- community_group_member 索引
CREATE INDEX idx_member_group_id ON community_group_member(group_id);
CREATE INDEX idx_member_user_id ON community_group_member(user_id);
CREATE INDEX idx_member_identity ON community_group_member(identity);
CREATE INDEX idx_member_del_flag ON community_group_member(del_flag);
CREATE UNIQUE INDEX uk_member_group_user ON community_group_member(group_id, user_id) WHERE del_flag = '0';

-- community_group_apply 索引
CREATE INDEX idx_apply_group_id ON community_group_apply(group_id);
CREATE INDEX idx_apply_user_id ON community_group_apply(user_id);
CREATE INDEX idx_apply_status ON community_group_apply(apply_status);
CREATE INDEX idx_apply_type ON community_group_apply(apply_type);
CREATE INDEX idx_apply_del_flag ON community_group_apply(del_flag);

-- community_group_label 索引
CREATE INDEX idx_label_group_id ON community_group_label(group_id);
CREATE INDEX idx_label_del_flag ON community_group_label(del_flag);

-- community_group_label_rel 索引
CREATE INDEX idx_rel_group_id ON community_group_label_rel(group_id);
CREATE INDEX idx_rel_label_id ON community_group_label_rel(label_id);
CREATE INDEX idx_rel_article_id ON community_group_label_rel(article_id);
CREATE INDEX idx_rel_del_flag ON community_group_label_rel(del_flag);

-- community_group_article 索引
CREATE INDEX idx_article_group_id ON community_group_article(group_id);
CREATE INDEX idx_article_article_id ON community_group_article(article_id);
CREATE INDEX idx_article_user_id ON community_group_article(user_id);
CREATE INDEX idx_article_audit_status ON community_group_article(audit_status);
CREATE INDEX idx_article_top_flag ON community_group_article(top_flag);
CREATE INDEX idx_article_del_flag ON community_group_article(del_flag);
CREATE UNIQUE INDEX uk_article_group_article ON community_group_article(group_id, article_id) WHERE del_flag = '0';

-- community_group_follow 索引
CREATE INDEX idx_follow_group_id ON community_group_follow(group_id);
CREATE INDEX idx_follow_user_id ON community_group_follow(user_id);
CREATE INDEX idx_follow_del_flag ON community_group_follow(del_flag);
CREATE UNIQUE INDEX uk_follow_group_user ON community_group_follow(group_id, user_id) WHERE del_flag = '0';

-- =============================================
-- 序列创建
-- =============================================

CREATE SEQUENCE IF NOT EXISTS seq_community_group START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_description START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_member START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_apply START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_label START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_label_rel START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_article START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS seq_community_group_follow START WITH 1 INCREMENT BY 1;

-- =============================================
-- 字典数据
-- =============================================

-- 小组分类字典
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark) VALUES
('小组分类', 'community_group_category', '0', 'admin', CURRENT_TIMESTAMP, '社区小组分类');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time) VALUES
(1, '技术交流', '1', 'community_group_category', '', 'primary', 'Y', '0', 'admin', CURRENT_TIMESTAMP),
(2, '产品讨论', '2', 'community_group_category', '', 'success', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(3, '职场分享', '3', 'community_group_category', '', 'info', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(4, '兴趣爱好', '4', 'community_group_category', '', 'warning', 'N', '0', 'admin', CURRENT_TIMESTAMP);

-- 小组类型字典
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark) VALUES
('小组类型', 'community_group_type', '0', 'admin', CURRENT_TIMESTAMP, '社区小组类型');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time) VALUES
(1, '公开', '1', 'community_group_type', '', 'primary', 'Y', '0', 'admin', CURRENT_TIMESTAMP),
(2, '私有', '2', 'community_group_type', '', 'danger', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(3, '邀请制', '3', 'community_group_type', '', 'warning', 'N', '0', 'admin', CURRENT_TIMESTAMP);

-- 成员身份字典
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark) VALUES
('成员身份', 'community_member_identity', '0', 'admin', CURRENT_TIMESTAMP, '小组成员身份');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time) VALUES
(1, '创建者', '1', 'community_member_identity', '', 'danger', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(2, '管理员', '2', 'community_member_identity', '', 'warning', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(3, '普通成员', '3', 'community_member_identity', '', 'info', 'Y', '0', 'admin', CURRENT_TIMESTAMP);

-- 申请状态字典
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark) VALUES
('申请状态', 'community_apply_status', '0', 'admin', CURRENT_TIMESTAMP, '小组申请状态');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time) VALUES
(1, '申请中', '1', 'community_apply_status', '', 'primary', 'Y', '0', 'admin', CURRENT_TIMESTAMP),
(2, '已拒绝', '2', 'community_apply_status', '', 'danger', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(3, '已通过', '3', 'community_apply_status', '', 'success', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(4, '邀请中', '4', 'community_apply_status', '', 'warning', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(5, '已同意邀请', '5', 'community_apply_status', '', 'success', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(6, '已拒绝邀请', '6', 'community_apply_status', '', 'danger', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(7, '管理员邀请中', '7', 'community_apply_status', '', 'warning', 'N', '0', 'admin', CURRENT_TIMESTAMP);

-- 审核状态字典
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark) VALUES
('审核状态', 'community_audit_status', '0', 'admin', CURRENT_TIMESTAMP, '文章审核状态');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time) VALUES
(0, '待审核', '0', 'community_audit_status', '', 'warning', 'Y', '0', 'admin', CURRENT_TIMESTAMP),
(1, '已通过', '1', 'community_audit_status', '', 'success', 'N', '0', 'admin', CURRENT_TIMESTAMP),
(2, '已拒绝', '2', 'community_audit_status', '', 'danger', 'N', '0', 'admin', CURRENT_TIMESTAMP);

-- =============================================
-- 菜单权限配置（参考使用）
-- =============================================

-- 社区小组菜单 SQL（需要在实际系统中执行）
/*
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by, create_time) VALUES
('社区小组', '0', '10', 'community', NULL, 'M', '0', '0', '', 'community', 'admin', CURRENT_TIMESTAMP);

-- 小组管理子菜单
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by, create_time) VALUES
('小组管理', '小组父ID', '1', 'group', 'community/group/index', 'C', '0', '0', 'community:group:list', 'group', 'admin', CURRENT_TIMESTAMP);

-- 小组权限
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by, create_time) VALUES
('小组查询', '小组管理ID', '1', '', '', 'F', '0', '0', 'community:group:query', '#', 'admin', CURRENT_TIMESTAMP);
('小组新增', '小组管理ID', '2', '', '', 'F', '0', '0', 'community:group:add', '#', 'admin', CURRENT_TIMESTAMP);
('小组修改', '小组管理ID', '3', '', '', 'F', '0', '0', 'community:group:edit', '#', 'admin', CURRENT_TIMESTAMP);
('小组删除', '小组管理ID', '4', '', '', 'F', '0', '0', 'community:group:remove', '#', 'admin', CURRENT_TIMESTAMP);
('小组导出', '小组管理ID', '5', '', '', 'F', '0', '0', 'community:group:export', '#', 'admin', CURRENT_TIMESTAMP);
*/
