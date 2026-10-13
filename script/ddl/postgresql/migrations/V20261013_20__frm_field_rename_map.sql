-- =====================================================================
-- 20261013-chenweihua: 字段重命名/关联映射表（批次 B5 / F5.2）
--
-- 背景：用户第 5 条 ——「新建的列有数据后就不删除这个列」。
--       主干已由「一版本一表 + 列不删」解决，但有个残留坑：
--       删了组件又新建**同名**的组件，会新增一列空值，用户期望看到历史值却是空。
--
--       本表记录「新组件 → 历史退役字段」的显式关联。
--       关联后新组件直接读旧字段的列 ⇒ 历史值立即可见，**无需数据迁移**。
--
-- 🔴 默认不关联：两个都叫「备注」的字段语义可能完全不同，
--    自动合并是危险的推测。所以只存用户明确选择的关联。
--
-- ⚠️ 表名与清单原文不同：清单写 fe_frm_field_rename，
--    本脚本用 fe_frm_field_rename_map。
--    原因：fe_frm_field_meta 里已有 lifecycle='RETIRED' 的语义，
--    "rename" 容易被误读成"物理列改名"（我们并不改物理列名），
--    而本表实际语义是"新字段关联到旧字段"。_map 后缀更贴近语义。
-- =====================================================================

CREATE TABLE IF NOT EXISTS fe_frm_field_rename_map (
    id          BIGINT       PRIMARY KEY,
    form_key    VARCHAR(64)  NOT NULL,
    new_field   VARCHAR(64)  NOT NULL,   -- 新组件的 field 名
    old_field   VARCHAR(64)  NOT NULL,   -- 关联到的历史退役 field 名
    old_version INT          NOT NULL,   -- 历史字段所在版本
    old_db_column VARCHAR(64),           -- 历史字段的物理列名（冗余，避免每次回查元数据）
    created_by  VARCHAR(64),
    create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tenant_id   VARCHAR(20)  NOT NULL DEFAULT '000000',
    -- 同一 new_field 只能有一条映射：重建关联时先删后插，语义上"当前只有一条"
    CONSTRAINT uk_frm_rename_map_new UNIQUE (form_key, new_field),
    -- 🔴 不允许 new_field = old_field：自关联会让读取时把同一列当成两个字段，
    --    表现为字段值莫名重复，且不会有任何报错
    CONSTRAINT ck_frm_rename_map_diff CHECK (new_field <> old_field)
);

CREATE INDEX IF NOT EXISTS idx_frm_rename_map_old ON fe_frm_field_rename_map (form_key, old_field);

COMMENT ON TABLE fe_frm_field_rename_map IS '字段关联映射:新建同名字段关联到历史退役字段,历史值立即可见';
COMMENT ON COLUMN fe_frm_field_rename_map.new_field IS '新组件的 field 名(读数据时用它去查 old_field 对应的列)';
COMMENT ON COLUMN fe_frm_field_rename_map.old_field IS '关联到的历史退役 field 名';
COMMENT ON COLUMN fe_frm_field_rename_map.old_db_column IS '历史字段的物理列名(冗余快照,避免回查元数据)';

-- 🔴 大小写注意：本项目其他表用双引号包裹标识符时会被视为大小写敏感。
--    物理表实际列名是小写（如 f_Fabc 保留原样，但系统列都是小写），
--    所以这里不加引号，用 PG 默认的小写折叠规则，与既有 fe_frm_* 表保持一致。
