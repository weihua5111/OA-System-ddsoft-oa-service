-- 20261108-chenweihua：超级表单实例的协作能力扩展（负责人 / 协作人 / 分享 / 日志 / 评论）
--
-- ① 配置表（super_form_config）：
--    show_title         实例详情页顶部的标题栏是否显示（默认开）
--    comment_enabled    是否开启评论（默认开）
--    comment_tags       评论标签（逗号分隔）：发表评论时的下拉选项
--    default_collaborator 默认协作人（用户ID逗号分隔）：新建实例时带入，可在实例上再改
--    default_owner      默认负责人（用户ID）：新建实例时带入；为空则用创建人（默认新建人）
-- ② 实例表（super_form_instance）：
--    owner_id           负责人（用户ID）：默认取创建人，可改；与创建人一样可编辑主表表单
--    collaborator_ids   协作人（用户ID逗号分隔）：可增删改查自己创建的数据、可评论
--
-- 存量数据处理：owner_id 为空的实例按创建人回填（没有创建人的保持为空），
-- show_title / comment_enabled 用默认值 '1'，等价于「标题栏显示 + 开启评论」。
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS show_title char(1) DEFAULT '1';
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS comment_enabled char(1) DEFAULT '1';
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS comment_tags varchar(500);
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS default_collaborator varchar(500);
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS default_owner varchar(64);

COMMENT ON COLUMN super_form_config.show_title IS '实例详情页标题栏是否显示（1显示 0不显示）';
COMMENT ON COLUMN super_form_config.comment_enabled IS '是否开启评论（1开启 0关闭）';
COMMENT ON COLUMN super_form_config.comment_tags IS '评论标签（逗号分隔）：发表评论时的下拉选项';
COMMENT ON COLUMN super_form_config.default_collaborator IS '默认协作人（用户ID逗号分隔）：新建实例时带入';
COMMENT ON COLUMN super_form_config.default_owner IS '默认负责人（用户ID）：为空则用创建人';

ALTER TABLE super_form_instance ADD COLUMN IF NOT EXISTS owner_id varchar(64);
ALTER TABLE super_form_instance ADD COLUMN IF NOT EXISTS collaborator_ids varchar(500);

COMMENT ON COLUMN super_form_instance.owner_id IS '负责人（用户ID）：默认创建人，可改';
COMMENT ON COLUMN super_form_instance.collaborator_ids IS '协作人（用户ID逗号分隔）';

UPDATE super_form_instance SET owner_id = create_by WHERE (owner_id IS NULL OR owner_id = '') AND (create_by IS NOT NULL AND create_by <> '');

CREATE TABLE IF NOT EXISTS super_form_instance_share (
    id          BIGINT        NOT NULL,
    instance_id BIGINT        NOT NULL,
    user_id     VARCHAR(64)   NOT NULL,
    shared_by   VARCHAR(64)   DEFAULT '',
    create_time TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag    CHAR(1)       DEFAULT '0',
    tenant_id   VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_instance_share PRIMARY KEY (id),
    CONSTRAINT uk_super_form_instance_share UNIQUE (instance_id, user_id)
);

COMMENT ON TABLE super_form_instance_share IS '超级表单实例的分享关系（被分享人可读）';
COMMENT ON COLUMN super_form_instance_share.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_instance_share.instance_id IS '超级表单实例ID';
COMMENT ON COLUMN super_form_instance_share.user_id IS '被分享人用户ID';
COMMENT ON COLUMN super_form_instance_share.shared_by IS '分享人用户ID';
COMMENT ON COLUMN super_form_instance_share.del_flag IS '逻辑删除标志（0存在 1删除）';

CREATE INDEX IF NOT EXISTS idx_super_form_instance_share_inst ON super_form_instance_share (instance_id);
CREATE INDEX IF NOT EXISTS idx_super_form_instance_share_user ON super_form_instance_share (user_id);

CREATE TABLE IF NOT EXISTS super_form_instance_log (
    id            BIGINT        NOT NULL,
    instance_id   BIGINT        NOT NULL,
    action        VARCHAR(20)   NOT NULL,
    target_type   VARCHAR(20)   DEFAULT 'instance',
    target_id     VARCHAR(64)   DEFAULT '',
    target_name   VARCHAR(200)  DEFAULT '',
    detail        TEXT,
    operator_id   VARCHAR(64)   DEFAULT '',
    operator_name VARCHAR(64)   DEFAULT '',
    create_time   TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    tenant_id     VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_instance_log PRIMARY KEY (id)
);

COMMENT ON TABLE super_form_instance_log IS '超级表单实例的操作日志（字段/业务记录/表格行的增删改 + 访问 + 分享）';
COMMENT ON COLUMN super_form_instance_log.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_instance_log.instance_id IS '超级表单实例ID';
COMMENT ON COLUMN super_form_instance_log.action IS '操作类型（create/update/delete/view/share）';
COMMENT ON COLUMN super_form_instance_log.target_type IS '操作对象类型（main=主表表单 record=业务记录 table=超级表格行 instance=实例）';
COMMENT ON COLUMN super_form_instance_log.operator_id IS '操作人用户ID';
COMMENT ON COLUMN super_form_instance_log.create_time IS '操作时间';

CREATE INDEX IF NOT EXISTS idx_super_form_instance_log_inst ON super_form_instance_log (instance_id, create_time);

CREATE TABLE IF NOT EXISTS super_form_comment (
    id           BIGINT        NOT NULL,
    instance_id  BIGINT        NOT NULL,
    content      TEXT          NOT NULL,
    mention_ids  VARCHAR(500)  DEFAULT '',
    mention_names VARCHAR(500) DEFAULT '',
    attachments  TEXT,
    tag          VARCHAR(50)   DEFAULT '',
    create_by    VARCHAR(64)   DEFAULT '',
    create_name  VARCHAR(64)   DEFAULT '',
    create_time  TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag     CHAR(1)       DEFAULT '0',
    tenant_id    VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_comment PRIMARY KEY (id)
);

COMMENT ON TABLE super_form_comment IS '超级表单实例的评论（内容 / @人员 / 附件 / 标签）';
COMMENT ON COLUMN super_form_comment.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_comment.instance_id IS '超级表单实例ID';
COMMENT ON COLUMN super_form_comment.content IS '评论正文';
COMMENT ON COLUMN super_form_comment.mention_ids IS '@人员用户ID（逗号分隔）';
COMMENT ON COLUMN super_form_comment.mention_names IS '@人员姓名（逗号分隔）';
COMMENT ON COLUMN super_form_comment.attachments IS '附件 JSON 数组：[{name,url,size}]';
COMMENT ON COLUMN super_form_comment.tag IS '评论标签（取配置里的评论标签）';
COMMENT ON COLUMN super_form_comment.create_by IS '评论人用户ID';

CREATE INDEX IF NOT EXISTS idx_super_form_comment_inst ON super_form_comment (instance_id, create_time);
