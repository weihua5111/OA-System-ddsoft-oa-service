-- =============================================
-- 知识库模块数据库表结构
-- 适用于 PostgreSQL 15+
-- 创建时间: 2026-04-05
-- 说明: 知识库模块包含栏目管理、分类管理、权限管理
-- =============================================

-- 创建序列
CREATE SEQUENCE IF NOT EXISTS knowledge_column_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS knowledge_class_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS knowledge_column_user_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS knowledge_class_user_seq START WITH 1 INCREMENT BY 1;

-- =============================================
-- 知识栏目表
-- =============================================
CREATE TABLE IF NOT EXISTS knowledge_column (
    id                  BIGINT          NOT NULL PRIMARY KEY DEFAULT NEXTVAL('knowledge_column_seq'),
    parent_id           VARCHAR(64)     DEFAULT NULL COMMENT '上级栏目ID',
    module_id           VARCHAR(64)     NOT NULL COMMENT '模块ID',
    name                VARCHAR(64)     NOT NULL COMMENT '栏目名称',
    sort                INTEGER         NOT NULL DEFAULT 0 COMMENT '排序号',
    manager_auth        VARCHAR(7)      DEFAULT NULL COMMENT '管理权限(1可加精2可置顶3删除评论4置顶评论)',
    background_type     INTEGER         DEFAULT NULL COMMENT '背景类型(1:背景色 2:背景图)',
    background_color    VARCHAR(20)     DEFAULT NULL COMMENT '背景色',
    background_image    VARCHAR(255)    DEFAULT NULL COMMENT '背景图',
    description         VARCHAR(500)    DEFAULT NULL COMMENT '简介',
    logo                VARCHAR(255)    DEFAULT NULL COMMENT 'Logo图标',
    application         VARCHAR(4000)  DEFAULT NULL COMMENT '应用标识(JSON)',
    title               VARCHAR(255)    DEFAULT NULL COMMENT '标题',
    font_size           VARCHAR(10)     DEFAULT NULL COMMENT '字体大小',
    font_color          VARCHAR(20)     DEFAULT NULL COMMENT '字体颜色',
    visibility          INTEGER         DEFAULT 0 COMMENT '可见性(0-公开 1-私有 2-指定用户)',
    create_by           VARCHAR(64)     DEFAULT NULL COMMENT '创建者',
    create_time         TIMESTAMP       DEFAULT NULL COMMENT '创建时间',
    update_by           VARCHAR(64)     DEFAULT NULL COMMENT '更新者',
    update_time         TIMESTAMP       DEFAULT NULL COMMENT '更新时间',
    del_flag            CHAR(1)         DEFAULT '0' COMMENT '删除标志(0-正常 1-删除)',
    tenant_code         VARCHAR(20)     DEFAULT NULL COMMENT '租户编码'
) COMMENT '知识栏目表';

-- 添加索引
CREATE INDEX idx_knowledge_column_module_id ON knowledge_column(module_id);
CREATE INDEX idx_knowledge_column_parent_id ON knowledge_column(parent_id);
CREATE INDEX idx_knowledge_column_del_flag ON knowledge_column(del_flag);
CREATE INDEX idx_knowledge_column_sort ON knowledge_column(sort);

-- =============================================
-- 知识分类表
-- =============================================
CREATE TABLE IF NOT EXISTS knowledge_class (
    id                  BIGINT          NOT NULL PRIMARY KEY DEFAULT NEXTVAL('knowledge_class_seq'),
    module_id           VARCHAR(64)     NOT NULL COMMENT '模块ID',
    column_id           VARCHAR(64)     NOT NULL COMMENT '栏目ID',
    name                VARCHAR(64)     NOT NULL COMMENT '分类名称',
    sort                INTEGER         NOT NULL DEFAULT 0 COMMENT '排序号',
    manager_auth        VARCHAR(7)      DEFAULT NULL COMMENT '管理权限(1可加精2可置顶3删除评论4置顶评论)',
    background_type     INTEGER         DEFAULT NULL COMMENT '背景类型(1:背景色 2:背景图)',
    background_color    VARCHAR(20)     DEFAULT NULL COMMENT '背景色',
    background_image    VARCHAR(255)    DEFAULT NULL COMMENT '背景图',
    description         VARCHAR(500)    DEFAULT NULL COMMENT '简介',
    logo                VARCHAR(255)    DEFAULT NULL COMMENT 'Logo图标',
    application         VARCHAR(4000)  DEFAULT NULL COMMENT '应用标识(JSON)',
    title               VARCHAR(255)    DEFAULT NULL COMMENT '标题',
    font_size           VARCHAR(10)     DEFAULT NULL COMMENT '字体大小',
    font_color          VARCHAR(20)     DEFAULT NULL COMMENT '字体颜色',
    create_by           VARCHAR(64)     DEFAULT NULL COMMENT '创建者',
    create_time         TIMESTAMP       DEFAULT NULL COMMENT '创建时间',
    update_by           VARCHAR(64)     DEFAULT NULL COMMENT '更新者',
    update_time         TIMESTAMP       DEFAULT NULL COMMENT '更新时间',
    del_flag            CHAR(1)         DEFAULT '0' COMMENT '删除标志(0-正常 1-删除)',
    tenant_code         VARCHAR(20)     DEFAULT NULL COMMENT '租户编码'
) COMMENT '知识分类表';

-- 添加索引
CREATE INDEX idx_knowledge_class_module_id ON knowledge_class(module_id);
CREATE INDEX idx_knowledge_class_column_id ON knowledge_class(column_id);
CREATE INDEX idx_knowledge_class_del_flag ON knowledge_class(del_flag);
CREATE INDEX idx_knowledge_class_sort ON knowledge_class(sort);

-- =============================================
-- 知识栏目用户权限表
-- =============================================
CREATE TABLE IF NOT EXISTS knowledge_column_user (
    id                  BIGINT          NOT NULL PRIMARY KEY DEFAULT NEXTVAL('knowledge_column_user_seq'),
    column_id           VARCHAR(64)     NOT NULL COMMENT '栏目ID',
    user_id             VARCHAR(64)     NOT NULL COMMENT '用户ID',
    type                INTEGER         NOT NULL COMMENT '类型(1可发布2可查看3管理员4审批人员)',
    user_name           VARCHAR(100)    DEFAULT NULL COMMENT '用户名称(冗余字段)',
    create_by           VARCHAR(64)     DEFAULT NULL COMMENT '创建者',
    create_time         TIMESTAMP       DEFAULT NULL COMMENT '创建时间',
    update_by           VARCHAR(64)     DEFAULT NULL COMMENT '更新者',
    update_time         TIMESTAMP       DEFAULT NULL COMMENT '更新时间',
    del_flag            CHAR(1)         DEFAULT '0' COMMENT '删除标志(0-正常 1-删除)',
    tenant_code         VARCHAR(20)     DEFAULT NULL COMMENT '租户编码'
) COMMENT '知识栏目用户权限表';

-- 添加索引
CREATE INDEX idx_knowledge_column_user_column_id ON knowledge_column_user(column_id);
CREATE INDEX idx_knowledge_column_user_user_id ON knowledge_column_user(user_id);
CREATE INDEX idx_knowledge_column_user_del_flag ON knowledge_column_user(del_flag);
CREATE INDEX idx_knowledge_column_user_type ON knowledge_column_user(type);
-- 唯一索引: 防止重复权限
CREATE UNIQUE INDEX idx_knowledge_column_user_unique ON knowledge_column_user(column_id, user_id, type) WHERE del_flag = '0';

-- =============================================
-- 知识分类用户权限表
-- =============================================
CREATE TABLE IF NOT EXISTS knowledge_class_user (
    id                  BIGINT          NOT NULL PRIMARY KEY DEFAULT NEXTVAL('knowledge_class_user_seq'),
    class_id            VARCHAR(64)     NOT NULL COMMENT '分类ID',
    user_id             VARCHAR(64)     NOT NULL COMMENT '用户ID',
    type                INTEGER         NOT NULL COMMENT '类型(1可发布2可查看3管理员4审批人员)',
    user_name           VARCHAR(100)    DEFAULT NULL COMMENT '用户名称(冗余字段)',
    create_by           VARCHAR(64)     DEFAULT NULL COMMENT '创建者',
    create_time         TIMESTAMP       DEFAULT NULL COMMENT '创建时间',
    update_by           VARCHAR(64)     DEFAULT NULL COMMENT '更新者',
    update_time         TIMESTAMP       DEFAULT NULL COMMENT '更新时间',
    del_flag            CHAR(1)         DEFAULT '0' COMMENT '删除标志(0-正常 1-删除)',
    tenant_code         VARCHAR(20)     DEFAULT NULL COMMENT '租户编码'
) COMMENT '知识分类用户权限表';

-- 添加索引
CREATE INDEX idx_knowledge_class_user_class_id ON knowledge_class_user(class_id);
CREATE INDEX idx_knowledge_class_user_user_id ON knowledge_class_user(user_id);
CREATE INDEX idx_knowledge_class_user_del_flag ON knowledge_class_user(del_flag);
CREATE INDEX idx_knowledge_class_user_type ON knowledge_class_user(type);
-- 唯一索引: 防止重复权限
CREATE UNIQUE INDEX idx_knowledge_class_user_unique ON knowledge_class_user(class_id, user_id, type) WHERE del_flag = '0';

-- =============================================
-- 初始化数据
-- =============================================

-- 插入默认知识模块栏目（知识库模块）
INSERT INTO knowledge_column (id, module_id, name, sort, description, visibility, create_by, create_time, del_flag)
SELECT NEXTVAL('knowledge_column_seq'), 'KNOWLEDGE_MODULE', '知识库', 1, '企业知识库主栏目', 0, 'system', CURRENT_TIMESTAMP, '0'
WHERE NOT EXISTS (SELECT 1 FROM knowledge_column WHERE module_id = 'KNOWLEDGE_MODULE' AND name = '知识库' AND del_flag = '0');

-- 插入默认分类
INSERT INTO knowledge_class (id, module_id, column_id, name, sort, description, create_by, create_time, del_flag)
SELECT NEXTVAL('knowledge_class_seq'),
       'KNOWLEDGE_MODULE',
       c.id,
       '技术文档',
       1,
       '技术相关文档',
       'system',
       CURRENT_TIMESTAMP,
       '0'
FROM knowledge_column c
WHERE c.module_id = 'KNOWLEDGE_MODULE' AND c.name = '知识库' AND c.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM knowledge_class kc
      WHERE kc.column_id = c.id AND kc.name = '技术文档' AND kc.del_flag = '0'
  );

INSERT INTO knowledge_class (id, module_id, column_id, name, sort, description, create_by, create_time, del_flag)
SELECT NEXTVAL('knowledge_class_seq'),
       'KNOWLEDGE_MODULE',
       c.id,
       '管理制度',
       2,
       '企业管理制度文档',
       'system',
       CURRENT_TIMESTAMP,
       '0'
FROM knowledge_column c
WHERE c.module_id = 'KNOWLEDGE_MODULE' AND c.name = '知识库' AND c.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM knowledge_class kc
      WHERE kc.column_id = c.id AND kc.name = '管理制度' AND kc.del_flag = '0'
  );

INSERT INTO knowledge_class (id, module_id, column_id, name, sort, description, create_by, create_time, del_flag)
SELECT NEXTVAL('knowledge_class_seq'),
       'KNOWLEDGE_MODULE',
       c.id,
       '常见问题',
       3,
       '常见问题解答',
       'system',
       CURRENT_TIMESTAMP,
       '0'
FROM knowledge_column c
WHERE c.module_id = 'KNOWLEDGE_MODULE' AND c.name = '知识库' AND c.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM knowledge_class kc
      WHERE kc.column_id = c.id AND kc.name = '常见问题' AND kc.del_flag = '0'
  );

-- =============================================
-- 权限配置说明
-- =============================================
-- 权限类型说明(type字段):
-- 1 - 可发布: 用户可以在该栏目/分类下发布内容
-- 2 - 可查看: 用户可以查看该栏目/分类下的内容
-- 3 - 管理员: 用户具有该栏目/分类的管理权限
-- 4 - 审批人员: 用户可以审批该栏目/分类下的内容

-- 可见性说明(visibility字段，仅栏目):
-- 0 - 公开: 所有用户都可以查看
-- 1 - 私有: 只有栏目管理员和指定用户可以查看
-- 2 - 指定用户: 只有被授权的用户可以查看(需要配合knowledge_column_user表)

-- =============================================
-- 性能优化建议
-- =============================================
-- 1. 对于高频查询字段建立适当索引
-- 2. 定期清理过期数据
-- 3. 监控慢查询并进行优化
-- 4. 考虑对大表进行分区
