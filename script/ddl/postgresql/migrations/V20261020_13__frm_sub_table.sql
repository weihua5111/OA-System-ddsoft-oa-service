-- ============================================================================
-- 20261003 作者:chenweihua  G2 行级子表物理化 —— 子表元数据登记表
-- ----------------------------------------------------------------------------
-- 意图：G2 在 form_content 中为 tableForm/table 子表组件标记 physical:true 后，
--       后端在保存数据时按字段物理化为独立子表 fe_frm_<key>_<field>_v<n>。
--       本脚本只建"子表登记表"，用于：
--         1. 幂等防重：同一 (form_key, field_name, form_version) 只建一次子表
--         2. 审计可查：运维/管理端能看到哪些表单启用了物理子表及对应物理表名
--         3. 增量列同步：后续 schema 增列时以登记表为依据做 ADD COLUMN
--       子表本身的 CREATE TABLE 为动态 DDL，由 FormSubTableManagerService 生成，
--       本脚本不建任何 fe_frm_* 物理子表（那是运行时的行为）。
-- 幂等：IF NOT EXISTS，可重复执行。
-- ============================================================================

CREATE TABLE IF NOT EXISTS fe_frm_sub_table (
    id            BIGSERIAL PRIMARY KEY,
    form_key      VARCHAR(64)  NOT NULL,
    field_name    VARCHAR(50)  NOT NULL,
    form_version  INT          NOT NULL,
    table_name    VARCHAR(60)  NOT NULL,
    status        SMALLINT     NOT NULL DEFAULT 1,   -- 1=启用 0=停用
    schema_json   JSONB        NOT NULL DEFAULT '[]', -- 子表列 schema 快照（防字段漂移）
    created_by    VARCHAR(64),
    created_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(64),
    updated_time  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_frm_sub_table UNIQUE (form_key, field_name, form_version)
);

COMMENT ON TABLE fe_frm_sub_table IS 'G2 物理子表登记表：标记 physical 的子表组件在此登记，保证建表幂等与列同步';
COMMENT ON COLUMN fe_frm_sub_table.table_name IS '物理子表名 fe_frm_<key>_<field>_v<n>';
COMMENT ON COLUMN fe_frm_sub_table.schema_json IS '子表列定义快照（FieldSchema 序列化），供增量加列比对';

-- 高频查询索引：按 inst_id 关联主表单行查询子表数据时走 form_key+version
CREATE INDEX IF NOT EXISTS idx_frm_sub_table_key_ver ON fe_frm_sub_table (form_key, form_version);