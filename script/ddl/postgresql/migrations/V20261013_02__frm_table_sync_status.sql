-- =====================================================================
-- 20261013-chenweihua: 物理表同步状态表
--
-- 为什么需要这张表（方案 §9.2 / 清单 B2）：
--   建表是异步的（设计器有 900ms 防抖自动保存，同步 DDL 会阻塞核心路径），
--   所以「保存成功」到「表建好」之间有一瞬间不一致窗口。
--   原实现 ensurePhysicalTableAsync 失败只打 log.warn，用户完全无感（E13）。
--   这张表让该窗口可被前端轮询观察，从而弹出
--   「正在新建物理表…」/「创建成功」/「失败但数据安全」三种提示。
--
-- 幂等性：CREATE TABLE IF NOT EXISTS + CREATE INDEX IF NOT EXISTS，可重复执行。
-- =====================================================================

CREATE TABLE IF NOT EXISTS fe_frm_table_sync_status (
    id              BIGINT       PRIMARY KEY,
    form_key        VARCHAR(64)  NOT NULL,
    form_version    INT          NOT NULL,
    table_name      VARCHAR(128),
    status          VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    error_message   VARCHAR(1000),

    -- 20261013-chenweihua: 前端提示文案所需统计（建表后回填，失败时为 NULL）
    total_fields    INT,
    added_fields    INT,
    retired_fields  INT,
    total_columns   INT,
    record_count    BIGINT,

    retry_count     INT          NOT NULL DEFAULT 0,
    created_by      VARCHAR(64),
    created_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- 🔴 必须 varchar(20)，不能 bigint。
    --   与 V20261013__frm_tenant_id_varchar.sql 同批修正：全库 700+ 表统一
    --   varchar(20) DEFAULT '000000'，若此处写 bigint，任何走 MyBatis-Plus
    --   租户拦截器的查询都会抛 invalid input syntax for type bigint。
    --   PlusTenantLineHandler 已对 fe_frm_<formKey>_v<n> 形态做前缀豁免，
    --   但这张元数据表不在豁免范围内（它需要正常租户隔离），所以类型必须对齐。
    tenant_id       VARCHAR(20)  NOT NULL DEFAULT '000000',

    CONSTRAINT uk_frm_sync_key_ver UNIQUE (form_key, form_version)
);

CREATE INDEX IF NOT EXISTS idx_frm_sync_status
    ON fe_frm_table_sync_status (status);

COMMENT ON TABLE fe_frm_table_sync_status
    IS '物理表同步状态:让异步DDL可观测,前端据此提示用户';

COMMENT ON COLUMN fe_frm_table_sync_status.status
    IS 'PENDING(已排队)/SYNCING(同步中)/SUCCESS(就绪)/FAILED(失败)/NOT_REQUIRED(无需建表)';

COMMENT ON COLUMN fe_frm_table_sync_status.error_message
    IS '失败原因,必须包含数据安全说明(表单内容已保存成功,不受影响)';

COMMENT ON COLUMN fe_frm_table_sync_status.tenant_id
    IS 'varchar(20) 对齐全库约定,禁止改为 bigint';

-- ⚠️ 主键不用 bigserial/sequence：
--   应用层用 MyBatis-Plus ASSIGN_ID（雪花）提供主键。
--   序列在多实例部署下会产生争用，且与 PO 的 IdType 不一致
--   （参见 fe_frm_ddl_log 的历史教训：id 是 bigserial 但 PO 用 ASSIGN_ID）。
