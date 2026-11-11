-- ============================================================================
-- 开发时间：2026-11-11  作者：chenweihua
-- oa-office quire 表单模式（B 线 T0-11）：文档 ↔ 物理表绑定、组件列快照、编辑密码、
-- 流程环节级字段权限。
--
-- 背景：
--   quire 文档里的表单组件以 w:sdt + w:tag(JSON) 承载，发布后要能：
--     1) 落到宽表 fe_frm_oaq_<fileId>_v1（每组件一列 f_<componentId>），供流程/报表取数；
--     2) 记住「这份文档发布成了哪张表、哪张视图、字段快照是什么」；
--     3) 记住编辑密码（只存哈希，密码本身绝不写进 docx）；
--     4) 记住某流程定义、某版本、某步骤上每个组件是否可写/可见/可复制。
--
-- 影响面：
--   * 纯新增两张表，不改任何存量表，存量流程零回填。
--   * 物理表与三列视图由应用在 publish 时动态创建（列随组件变化），不写进本脚本。
--   * 不建外键：与既有 OKR/表单域表口径一致，归档分库时外键是负担，引用完整性由应用层兜。
--   * 幂等：应用此刻可能在跑，脚本可重复执行，故全部 IF NOT EXISTS；
--     重复执行时若表已存在，只补索引，不会报错。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 文档级登记：一份 docx 一行
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS oa_quire_doc (
    id            BIGINT       PRIMARY KEY,
    file_id       BIGINT       NOT NULL,
    form_key      VARCHAR(64)  NOT NULL,
    table_name    VARCHAR(64)  NOT NULL,
    view_name     VARCHAR(64)  NOT NULL,
    column_json   TEXT,
    schema_hash   VARCHAR(64),
    pwd_hash      VARCHAR(255),
    pwd_salt      VARCHAR(64),
    pwd_iter      INT          DEFAULT 120000,
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    create_by     BIGINT,
    create_time   TIMESTAMP,
    update_by     BIGINT,
    update_time   TIMESTAMP,
    del_flag      CHAR(1)      DEFAULT '0',
    tenant_id     VARCHAR(20)  DEFAULT '000000'
);

-- 同一文件只允许一条有效登记；用部分唯一索引是因为 del_flag 逻辑删除后要能重新登记。
-- 注意：ON CONFLICT 不能直接命中「部分唯一索引」而不带谓词，因此应用侧一律「先 UPDATE 再 INSERT」。
CREATE UNIQUE INDEX IF NOT EXISTS uk_oa_quire_doc_file
    ON oa_quire_doc (file_id) WHERE del_flag = '0';

COMMENT ON TABLE oa_quire_doc IS 'oa-office quire 文档表单：物理表绑定与编辑密码';
COMMENT ON COLUMN oa_quire_doc.id IS '雪花 bigint，应用层生成，不建 identity';
COMMENT ON COLUMN oa_quire_doc.file_id IS '文档 ID，对齐 fe_file_manager.id';
COMMENT ON COLUMN oa_quire_doc.form_key IS '表单 key：oaq_<fileId>，同时写进物理表的 form_key 列';
COMMENT ON COLUMN oa_quire_doc.table_name IS '物理宽表名：fe_frm_oaq_<fileId>_v1';
COMMENT ON COLUMN oa_quire_doc.view_name IS '三列明细视图名：v_oaq_<fileId>';
COMMENT ON COLUMN oa_quire_doc.column_json IS '组件列快照 [{componentId,label,type,dbColumn,required}]，用于重建视图';
COMMENT ON COLUMN oa_quire_doc.schema_hash IS '组件 id+type 排序后的 MD5，未变则跳过建表';
COMMENT ON COLUMN oa_quire_doc.pwd_hash IS 'PBKDF2WithHmacSHA256 密码哈希（Base64），为空表示未设密码';
COMMENT ON COLUMN oa_quire_doc.pwd_salt IS 'PBKDF2 盐（Base64，16 字节）';
COMMENT ON COLUMN oa_quire_doc.pwd_iter IS 'PBKDF2 迭代次数，固定 120000；落库是为了以后可平滑升级参数';
COMMENT ON COLUMN oa_quire_doc.status IS '登记状态：ACTIVE 正常';
COMMENT ON COLUMN oa_quire_doc.del_flag IS '逻辑删除：0 未删 / 1 已删';

-- ----------------------------------------------------------------------------
-- 环节级字段权限：fileId + 流程定义 + 版本 + 步骤 + 组件 唯一
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS oa_quire_field_perm (
    id              BIGINT       PRIMARY KEY,
    file_id         BIGINT       NOT NULL,
    definition_id   VARCHAR(64)  NOT NULL,
    proc_version    INT          NOT NULL,
    model_key       VARCHAR(128),
    step_id         VARCHAR(128) NOT NULL,
    component_id    VARCHAR(64)  NOT NULL,
    component_label VARCHAR(255),
    is_writable     SMALLINT     NOT NULL DEFAULT 1,
    is_visible      SMALLINT     NOT NULL DEFAULT 1,
    is_copyable     SMALLINT     NOT NULL DEFAULT 1,
    create_time     TIMESTAMP,
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      DEFAULT '0',
    tenant_id       VARCHAR(20)  DEFAULT '000000'
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_oa_quire_perm
    ON oa_quire_field_perm (file_id, definition_id, proc_version, step_id, component_id)
    WHERE del_flag = '0';

-- 运行时按「定义 + 版本 + 步骤」一次取全量，文件 ID 放在后面做过滤
CREATE INDEX IF NOT EXISTS idx_oa_quire_perm_step
    ON oa_quire_field_perm (definition_id, proc_version, step_id);

COMMENT ON TABLE oa_quire_field_perm IS 'oa-office quire 表单组件的流程步骤级权限';
COMMENT ON COLUMN oa_quire_field_perm.id IS '雪花 bigint，应用层生成';
COMMENT ON COLUMN oa_quire_field_perm.definition_id IS '流程定义 ID（fe_wf_definition.id 的字符串形式）';
COMMENT ON COLUMN oa_quire_field_perm.proc_version IS '流程定义版本，与 fe_wf_step_setting 口径一致';
COMMENT ON COLUMN oa_quire_field_perm.model_key IS '流程模型 key，便于排查配置来源';
COMMENT ON COLUMN oa_quire_field_perm.step_id IS '流程步骤 ID；独立文档场景为 _doc';
COMMENT ON COLUMN oa_quire_field_perm.component_id IS 'docx w:tag 里的组件 ID：fld_xxxxxx';
COMMENT ON COLUMN oa_quire_field_perm.component_label IS '保存时的组件中文名快照，组件改名后配置页仍可读';
COMMENT ON COLUMN oa_quire_field_perm.is_writable IS '1 可写 / 0 只读（只读组件提交的值会被 rejected）';
COMMENT ON COLUMN oa_quire_field_perm.is_visible IS '1 可见 / 0 隐藏';
COMMENT ON COLUMN oa_quire_field_perm.is_copyable IS '1 可复制 / 0 禁止复制';
COMMENT ON COLUMN oa_quire_field_perm.del_flag IS '逻辑删除：0 未删 / 1 已删';
