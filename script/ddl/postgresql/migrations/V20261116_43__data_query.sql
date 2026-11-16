-- ============================================================================
-- V20261116_43 数据查询系统：配置 / 行数据 / 次数计数 / 查询日志（4 表）
--
-- 依据：D:\dev\oa-web\docs\20261116-数据查询系统-需求与接口契约.md
--
-- 幂等：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS；
--   不写 BEGIN/COMMIT（Flyway 自动包事务）；不含 DROP。
--
-- 设计要点：
--   1) 行数据用「统一表 + JSONB」而非每个查询系统独立物理表：
--      一套配置的表格列由配置决定（列名可重复、顺序可变），动态建表需要 DDL 权限、
--      且删改配置时得同步改表结构；统一表把「列」降级成 JSON 的键（列下标），
--      配置变更只影响查询条件拼装，不动表结构。
--   2) 精确全匹配不做 JSONB 逐列过滤：入库时按「查询列」顺序把值归一化成
--      match_key（trim + 小写 + \u0001 分隔），查询时同序拼 key 走一条等值索引。
--      代价是查询列变更后需重建 match_key —— 由应用层在保存配置时整体重建。
--   3) match_key 取 varchar(600) 而非 text：btree 索引条目上限约 2704 字节
--      (/3 页)，600 个中文字符约 1800 字节，留足余量；超长由应用层拒绝并提示，
--      不允许「静默截断」——截断会让匹配结果悄悄出错。
--   4) 计数按「使用者」维度（登录用户 subject_type=user / 匿名 subject_type=ip），
--      不按全局累加：同一个公开链接被多人使用时，限制的是每个人的查询次数。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- fe_data_query 查询系统配置
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_data_query (
    id              bigint       NOT NULL,
    sys_name        varchar(50)  NOT NULL,
    logo_url        varchar(500),
    prompt_text     varchar(500),
    header_row      integer      NOT NULL DEFAULT 1,
    start_row       integer      NOT NULL DEFAULT 2,
    result_columns  jsonb        NOT NULL DEFAULT '[]'::jsonb,
    query_columns   jsonb        NOT NULL DEFAULT '[]'::jsonb,
    column_names    jsonb        NOT NULL DEFAULT '[]'::jsonb,
    query_limit     integer      NOT NULL DEFAULT 0,
    deadline        timestamp,
    anonymous_flag  char(1)      NOT NULL DEFAULT '1',
    status          char(1)      NOT NULL DEFAULT '1',
    access_code     varchar(16)  NOT NULL,
    file_name       varchar(255),
    data_row_count  integer      NOT NULL DEFAULT 0,
    del_flag        char(1)      NOT NULL DEFAULT '0',
    tenant_id       varchar(20)  NOT NULL DEFAULT '000000',
    version         integer      NOT NULL DEFAULT 1,
    remark          varchar(500),
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_data_query PRIMARY KEY (id)
);

COMMENT ON TABLE fe_data_query IS '数据查询系统配置';
COMMENT ON COLUMN fe_data_query.result_columns IS '结果列定义 [{"idx":0,"name":"姓名","letter":"A"}]，顺序即展示顺序';
COMMENT ON COLUMN fe_data_query.query_columns IS '查询列定义，顺序即 match_key 拼接顺序与查询页输入框顺序';
COMMENT ON COLUMN fe_data_query.query_limit IS '可查询次数，0=不限';
COMMENT ON COLUMN fe_data_query.anonymous_flag IS '1=匿名可查 / 0=需登录';
COMMENT ON COLUMN fe_data_query.status IS '1=启用 / 0=停用';
COMMENT ON COLUMN fe_data_query.access_code IS '公开查询链接短码';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_data_query_access_code ON fe_data_query (access_code);
CREATE INDEX IF NOT EXISTS idx_fe_data_query_list ON fe_data_query (del_flag, create_time DESC);

-- ----------------------------------------------------------------------------
-- fe_data_query_data 行数据（一套查询系统一行一条）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_data_query_data (
    id          bigint      NOT NULL,
    query_id    bigint      NOT NULL,
    row_no      integer     NOT NULL,
    vals        jsonb       NOT NULL DEFAULT '{}'::jsonb,
    match_key   varchar(600) NOT NULL DEFAULT '',
    tenant_id   varchar(20) NOT NULL DEFAULT '000000',
    create_time timestamp,
    CONSTRAINT pk_fe_data_query_data PRIMARY KEY (id)
);

COMMENT ON TABLE fe_data_query_data IS '查询系统的表格行数据';
COMMENT ON COLUMN fe_data_query_data.row_no IS '原始表格行号（1 起），便于溯源';
COMMENT ON COLUMN fe_data_query_data.vals IS '列下标 → 单元格文本，键为列序号字符串';
COMMENT ON COLUMN fe_data_query_data.match_key IS '查询列取值归一化拼接（trim+小写+\u0001 分隔），等值索引';

CREATE INDEX IF NOT EXISTS idx_fe_dqd_query_row ON fe_data_query_data (query_id, row_no);
CREATE INDEX IF NOT EXISTS idx_fe_dqd_query_match ON fe_data_query_data (query_id, match_key);

-- ----------------------------------------------------------------------------
-- fe_data_query_usage 使用者次数计数
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_data_query_usage (
    id           bigint      NOT NULL,
    query_id     bigint      NOT NULL,
    subject_type varchar(8)  NOT NULL,
    subject_key  varchar(64) NOT NULL,
    used_count   integer     NOT NULL DEFAULT 0,
    tenant_id    varchar(20) NOT NULL DEFAULT '000000',
    create_time  timestamp,
    update_time  timestamp,
    CONSTRAINT pk_fe_data_query_usage PRIMARY KEY (id)
);

COMMENT ON TABLE fe_data_query_usage IS '查询次数计数（按使用者）';
COMMENT ON COLUMN fe_data_query_usage.subject_type IS 'user=登录用户 / ip=匿名访问';
COMMENT ON COLUMN fe_data_query_usage.subject_key IS '用户 ID 或 IP';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_dqu_subject ON fe_data_query_usage (query_id, subject_type, subject_key);

-- ----------------------------------------------------------------------------
-- fe_data_query_log 查询日志
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_data_query_log (
    id           bigint       NOT NULL,
    query_id     bigint       NOT NULL,
    subject_type varchar(8),
    subject_key  varchar(64),
    conditions   jsonb        NOT NULL DEFAULT '[]'::jsonb,
    result_count integer      NOT NULL DEFAULT 0,
    deducted     char(1)      NOT NULL DEFAULT '0',
    outcome      varchar(24)  NOT NULL,
    elapsed_ms   integer,
    ip           varchar(64),
    create_time  timestamp,
    del_flag     char(1)      NOT NULL DEFAULT '0',
    tenant_id    varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_fe_data_query_log PRIMARY KEY (id)
);

COMMENT ON TABLE fe_data_query_log IS '数据查询系统查询日志';
COMMENT ON COLUMN fe_data_query_log.outcome IS 'success/no_match/limit_exceeded/expired/disabled/bad_request/too_frequent/login_required';
COMMENT ON COLUMN fe_data_query_log.deducted IS '1=本次已扣次数 / 0=未扣';

CREATE INDEX IF NOT EXISTS idx_fe_dql_query_time ON fe_data_query_log (query_id, create_time DESC);
