-- ============================================================================
-- V20261115_15 指标在线动态监测系统 schema（20261115-chenweihua）
--
-- 依据文档：oa-web/docs/20261115-指标在线动态监测系统-后端开发任务书.md §6 数据模型
-- 目标库  ：PostgreSQL 18.6 @ localhost:5432 / db=postgres
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，
--         在已执行过的库上重放安全，各语句跳过或空转。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN，避免重放毁数据。
--
-- 统一约定（与 okr 域一致）：
--   1. 内部行主键 bigint，应用层雪花算法（@TableId(type = IdType.ASSIGN_ID)）；
--      前端契约实体（指标/规则/工单等）主键 varchar(32)：前端 types/api/indicator.ts
--      的 id 一律 string 且种子为 I01/R01 等业务码，新建实体用雪花数字串，
--      保证 JSON 序列化后仍是字符串（bigint 会被序列化成 number，前端严格相等比较失败）。
--   2. 审计四字段 create_by/create_time/update_by/update_time，MyBatis-Plus 自动填充。
--   3. del_flag char(1)：'0' 未删 / '1' 已删。
--   4. tenant_id varchar(20) DEFAULT '000000' NOT NULL（tenant.enable=true，全表隔离）。
--   5. 契约里的日期时间字段（createdAt/foundAt 等）用 varchar 存 'YYYY-MM-DD HH:mm'
--      原样格式，避免时区/格式化漂移；审计字段才用 timestamp。
--   6. 金额/比率一律 numeric，不用 float。
--   7. precision/desc/table/field/from/to 等 SQL 敏感词一律换名
--      （precision_val/description/table_name/field_name/from_time/to_time），
--      PO 与 VO 的字段映射在 converter 里做。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 组织树（前端 Org：id/name/level/children，种子 HQ→5 省→16 供电局）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_org (
    id          varchar(32)  NOT NULL,
    name        varchar(64)  NOT NULL,
    level       integer      NOT NULL DEFAULT 1,
    parent_id   varchar(32),
    sort_no     integer      NOT NULL DEFAULT 0,
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    create_time timestamp,
    CONSTRAINT pk_ind_org PRIMARY KEY (id)
);
COMMENT ON TABLE ind_org IS '指标监测-组织树（集团/二级/三级单位）';
CREATE INDEX IF NOT EXISTS idx_ind_org_parent ON ind_org (parent_id);

-- ----------------------------------------------------------------------------
-- 指标主表（tech/semantics/boards 为嵌套 JSON，一指标一份，不拆子表）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_indicator (
    id              varchar(32)   NOT NULL,
    code            varchar(64)   NOT NULL,
    name            varchar(128)  NOT NULL,
    domain          varchar(32)   NOT NULL,
    unit            varchar(16)   NOT NULL,
    kind            varchar(8)    NOT NULL,
    dir             integer       NOT NULL DEFAULT 1,
    dept            varchar(64),
    base            numeric(18,4) NOT NULL DEFAULT 0,
    target          numeric(18,4) NOT NULL DEFAULT 0,
    source          varchar(32),
    cycle           varchar(16),
    definition      text,
    formula         text,
    precision_val   integer       NOT NULL DEFAULT 2,
    boards_json     text,
    levels          varchar(64),
    first_out       varchar(32),
    status          varchar(16)   NOT NULL DEFAULT '启用',
    monitor_status  varchar(16)   NOT NULL DEFAULT '监测中',
    ingest_status   varchar(16)   NOT NULL DEFAULT '已接入',
    owner_biz       varchar(64),
    owner_data      varchar(64),
    ind_level       varchar(16),
    data_updated_at varchar(32),
    tech_json       text,
    semantics_json  text,
    sort_no         integer       NOT NULL DEFAULT 0,
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_ind_indicator PRIMARY KEY (id)
);
COMMENT ON TABLE ind_indicator IS '指标监测-指标字典主表';
COMMENT ON COLUMN ind_indicator.kind IS 'amount 量指标 / rate 率指标';
COMMENT ON COLUMN ind_indicator.dir IS '1 正向（越大越好）/ -1 负向（越小越好）';
COMMENT ON COLUMN ind_indicator.precision_val IS '小数位（契约字段名 precision，SQL 敏感词换名）';
COMMENT ON COLUMN ind_indicator.ind_level IS '指标分层：一级/二级/三级（契约字段名 level）';
COMMENT ON COLUMN ind_indicator.data_updated_at IS '最近出数时间 YYYY-MM-DD HH:mm，空=从未出数';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_indicator_code ON ind_indicator (code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_ind_indicator_domain ON ind_indicator (domain);
CREATE INDEX IF NOT EXISTS idx_ind_indicator_status ON ind_indicator (status, monitor_status);

-- ----------------------------------------------------------------------------
-- 口径（当前态）与口径版本历史
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_caliber (
    id             varchar(32)  NOT NULL,
    indicator_id   varchar(32)  NOT NULL,
    name           varchar(64)  NOT NULL,
    is_default     char(1)      NOT NULL DEFAULT '0',
    enabled        char(1)      NOT NULL DEFAULT '1',
    ingested       char(1)      NOT NULL DEFAULT '0',
    note           varchar(512),
    version        varchar(16),
    effective_from varchar(16),
    effective_to   varchar(16),
    owner          varchar(64),
    additive       varchar(16),
    sort_no        integer      NOT NULL DEFAULT 0,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_caliber PRIMARY KEY (id)
);
COMMENT ON TABLE ind_caliber IS '指标监测-口径（当前态）';
COMMENT ON COLUMN ind_caliber.additive IS 'additive 可加 / semi 半可加 / non-additive 不可加';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_caliber_name ON ind_caliber (indicator_id, name) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS ind_caliber_version (
    id             bigint       NOT NULL,
    indicator_id   varchar(32)  NOT NULL,
    caliber_name   varchar(64)  NOT NULL,
    version        varchar(16)  NOT NULL,
    effective_from varchar(16),
    effective_to   varchar(16),
    note           varchar(512),
    operator       varchar(64),
    changed_at     timestamp,
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_caliber_version PRIMARY KEY (id)
);
COMMENT ON TABLE ind_caliber_version IS '指标监测-口径版本历史（按生效期复现历史口径）';
CREATE INDEX IF NOT EXISTS idx_ind_calver_ind ON ind_caliber_version (indicator_id, caliber_name);

-- ----------------------------------------------------------------------------
-- 月度序列（本年/去年/计划三值一行；唯一键 指标+组织+年+月）
-- 单位明细聚合（cur/cum/cumLast/planCum，units 端点直接消费）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_series_value (
    id           bigint        NOT NULL,
    indicator_id varchar(32)   NOT NULL,
    org_id       varchar(32)   NOT NULL DEFAULT 'HQ',
    stat_year    integer       NOT NULL,
    month_no     integer       NOT NULL,
    ty_value     numeric(18,4),
    ly_value     numeric(18,4),
    plan_value   numeric(18,4),
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    create_time  timestamp,
    update_time  timestamp,
    CONSTRAINT pk_ind_series_value PRIMARY KEY (id)
);
COMMENT ON TABLE ind_series_value IS '指标监测-月度序列（ty 本年当期值，未出数为 NULL；ly 去年当期值；plan 本年月度计划）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_series ON ind_series_value (indicator_id, org_id, stat_year, month_no);

CREATE TABLE IF NOT EXISTS ind_unit_value (
    id           bigint        NOT NULL,
    indicator_id varchar(32)   NOT NULL,
    org_id       varchar(32)   NOT NULL,
    cur_value    numeric(18,4) NOT NULL DEFAULT 0,
    cum_value    numeric(18,4) NOT NULL DEFAULT 0,
    cum_last     numeric(18,4) NOT NULL DEFAULT 0,
    plan_cum     numeric(18,4) NOT NULL DEFAULT 0,
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    update_time  timestamp,
    CONSTRAINT pk_ind_unit_value PRIMARY KEY (id)
);
COMMENT ON TABLE ind_unit_value IS '指标监测-单位口径聚合（当期/累计/去年同期累计/累计计划，采集链路刷新）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_unit_value ON ind_unit_value (indicator_id, org_id);

-- ----------------------------------------------------------------------------
-- 构成（单元>维度>因子；value 读时按累计×占比现算）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_compose (
    id           bigint       NOT NULL,
    indicator_id varchar(32)  NOT NULL,
    compose_type varchar(32)  NOT NULL,
    note         varchar(255),
    item_name    varchar(64)  NOT NULL,
    ratio        numeric(9,4) NOT NULL DEFAULT 0,
    sort_no      integer      NOT NULL DEFAULT 0,
    tenant_id    varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_compose PRIMARY KEY (id)
);
COMMENT ON TABLE ind_compose IS '指标监测-构成拆解（ratio 为百分比，value=累计×ratio/100 读时现算）';
CREATE INDEX IF NOT EXISTS idx_ind_compose_ind ON ind_compose (indicator_id);

-- ----------------------------------------------------------------------------
-- 指标关系 / 血缘 / 单位换算
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_relation (
    id           varchar(32)  NOT NULL,
    indicator_id varchar(32)  NOT NULL,
    rel_type     varchar(8)   NOT NULL,
    target_id    varchar(32)  NOT NULL,
    target_name  varchar(128),
    weight       numeric(9,4),
    note         varchar(255),
    del_flag     char(1)      NOT NULL DEFAULT '0',
    tenant_id    varchar(20)  NOT NULL DEFAULT '000000',
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_ind_relation PRIMARY KEY (id)
);
COMMENT ON TABLE ind_relation IS '指标监测-指标关系（构成/关联/层级）';
CREATE INDEX IF NOT EXISTS idx_ind_relation_ind ON ind_relation (indicator_id);

-- 节点 id（SYS-xxx/IND-xxx）跨指标共享，同一节点在每个指标的血缘图里各存一行，
-- 故主键是 (indicator_id, id) 而非 id 单独。
CREATE TABLE IF NOT EXISTS ind_lineage_node (
    id           varchar(64)  NOT NULL,
    indicator_id varchar(32)  NOT NULL,
    name         varchar(128) NOT NULL,
    kind         varchar(8)   NOT NULL,
    level        integer      NOT NULL DEFAULT 0,
    tenant_id    varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_lineage_node PRIMARY KEY (indicator_id, id)
);
COMMENT ON TABLE ind_lineage_node IS '指标监测-血缘节点（系统/表/字段/指标/看板/订阅/报告/API）';

CREATE TABLE IF NOT EXISTS ind_lineage_edge (
    id           bigint       NOT NULL,
    indicator_id varchar(32)  NOT NULL,
    from_id      varchar(64)  NOT NULL,
    to_id        varchar(64)  NOT NULL,
    rel          varchar(8)   NOT NULL,
    label        varchar(128),
    tenant_id    varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_lineage_edge PRIMARY KEY (id)
);
COMMENT ON TABLE ind_lineage_edge IS '指标监测-血缘边（来源/衍生/消费）';
CREATE INDEX IF NOT EXISTS idx_ind_linedge_ind ON ind_lineage_edge (indicator_id);

CREATE TABLE IF NOT EXISTS ind_unit_conversion (
    id        bigint        NOT NULL,
    from_unit varchar(16)   NOT NULL,
    to_unit   varchar(16)   NOT NULL,
    factor    numeric(18,6) NOT NULL DEFAULT 1,
    levels    varchar(64),
    tenant_id varchar(20)   NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_unit_conversion PRIMARY KEY (id)
);
COMMENT ON TABLE ind_unit_conversion IS '指标监测-单位换算（目标单位=源值×factor）';

-- ----------------------------------------------------------------------------
-- 预警：模板 / 规则 / 结果 / 静默 / 抑制 / 路由
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_rule_template (
    id        integer      NOT NULL,
    type      varchar(16)  NOT NULL,
    name      varchar(128) NOT NULL,
    tenant_id varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_rule_template PRIMARY KEY (id)
);
COMMENT ON TABLE ind_rule_template IS '指标监测-预警规则模板（id 为数字模板号，前端按 id-1 取名称）';

CREATE TABLE IF NOT EXISTS ind_alert_rule (
    id              varchar(32)  NOT NULL,
    indicator_id    varchar(32)  NOT NULL,
    indicator_name  varchar(128),
    caliber         varchar(64),
    scene           varchar(64),
    level           varchar(16),
    cycle           varchar(16),
    effective       varchar(32),
    valid           varchar(32),
    template_id     integer,
    template_name   varchar(128),
    enabled         char(1)      NOT NULL DEFAULT '1',
    monitor_item    varchar(32),
    thresholds_json varchar(255),
    levels          integer      NOT NULL DEFAULT 4,
    grouping        char(1),
    silence         varchar(32),
    inhibit         varchar(32),
    pending         integer,
    escalation      varchar(32),
    del_flag        char(1)      NOT NULL DEFAULT '0',
    tenant_id       varchar(20)  NOT NULL DEFAULT '000000',
    version         integer      NOT NULL DEFAULT 0,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_ind_alert_rule PRIMARY KEY (id)
);
COMMENT ON TABLE ind_alert_rule IS '指标监测-预警规则';
COMMENT ON COLUMN ind_alert_rule.levels IS '预警等级个数，业务限制 2~4';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_alert_rule ON ind_alert_rule (indicator_id, caliber, scene, level, effective, cycle) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_ind_alert_rule_ind ON ind_alert_rule (indicator_id);

CREATE TABLE IF NOT EXISTS ind_alert_result (
    id             varchar(32)   NOT NULL,
    indicator_id   varchar(32)   NOT NULL,
    indicator_name varchar(128),
    unit_id        varchar(32),
    unit_name      varchar(64),
    cycle          varchar(16),
    value          numeric(18,4),
    target         numeric(18,4),
    dev            numeric(18,4),
    level          varchar(8),
    streak         integer       NOT NULL DEFAULT 0,
    rule_id        varchar(32),
    precision_val  numeric(9,4),
    dir            integer       NOT NULL DEFAULT 1,
    group_id       varchar(64),
    silenced       char(1),
    inhibited      char(1),
    first_seen     varchar(32),
    runbook        varchar(512),
    del_flag       char(1)       NOT NULL DEFAULT '0',
    tenant_id      varchar(20)   NOT NULL DEFAULT '000000',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_alert_result PRIMARY KEY (id)
);
COMMENT ON TABLE ind_alert_result IS '指标监测-告警结果（level 同时是元监控的人工标签：warn/watch 正样本，normal/good 负样本）';
CREATE INDEX IF NOT EXISTS idx_ind_alert_result_ind ON ind_alert_result (indicator_id);
CREATE INDEX IF NOT EXISTS idx_ind_alert_result_unit ON ind_alert_result (unit_id);
CREATE INDEX IF NOT EXISTS idx_ind_alert_result_level ON ind_alert_result (level);

CREATE TABLE IF NOT EXISTS ind_alert_silence (
    id          varchar(32)  NOT NULL,
    name        varchar(128) NOT NULL,
    scope       varchar(128),
    reason      varchar(255),
    from_time   varchar(32),
    to_time     varchar(32),
    enabled     char(1)      NOT NULL DEFAULT '1',
    del_flag    char(1)      NOT NULL DEFAULT '0',
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_ind_alert_silence PRIMARY KEY (id)
);
COMMENT ON TABLE ind_alert_silence IS '指标监测-告警静默窗口';

CREATE TABLE IF NOT EXISTS ind_alert_inhibition (
    id          varchar(32)  NOT NULL,
    name        varchar(128) NOT NULL,
    source      varchar(64),
    target      varchar(64),
    scope       varchar(128),
    reason      varchar(255),
    enabled     char(1)      NOT NULL DEFAULT '1',
    del_flag    char(1)      NOT NULL DEFAULT '0',
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_ind_alert_inhibition PRIMARY KEY (id)
);
COMMENT ON TABLE ind_alert_inhibition IS '指标监测-告警抑制（上级抑制下级）';

CREATE TABLE IF NOT EXISTS ind_alert_route (
    id             varchar(32)  NOT NULL,
    level          varchar(8),
    scope          varchar(128),
    receivers_json text,
    channel        varchar(32),
    escalate_after varchar(32),
    escalation     varchar(64),
    enabled        char(1)      NOT NULL DEFAULT '1',
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_alert_route PRIMARY KEY (id)
);
COMMENT ON TABLE ind_alert_route IS '指标监测-告警通知路由';

-- ----------------------------------------------------------------------------
-- 工单与流转 / 督办
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_ticket (
    id             varchar(32)  NOT NULL,
    type           varchar(32)  NOT NULL,
    indicator_id   varchar(32),
    indicator_name varchar(128),
    unit_id        varchar(32),
    unit_name      varchar(64),
    title          varchar(255),
    initiator      varchar(64),
    created_at     varchar(32),
    status         varchar(16)  NOT NULL DEFAULT '待审批',
    level          varchar(8),
    feedback       text,
    await_confirm  char(1)      NOT NULL DEFAULT '0',
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_ticket PRIMARY KEY (id)
);
COMMENT ON TABLE ind_ticket IS '指标监测-处置工单（工单号后端发号）';
CREATE INDEX IF NOT EXISTS idx_ind_ticket_type ON ind_ticket (type, status);

CREATE TABLE IF NOT EXISTS ind_ticket_flow (
    id        bigint      NOT NULL,
    ticket_id varchar(32) NOT NULL,
    step      varchar(32) NOT NULL,
    actor     varchar(64),
    flow_time varchar(32),
    done      char(1)     NOT NULL DEFAULT '0',
    sort_no   integer     NOT NULL DEFAULT 0,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_ticket_flow PRIMARY KEY (id)
);
COMMENT ON TABLE ind_ticket_flow IS '指标监测-工单四步流转';
CREATE INDEX IF NOT EXISTS idx_ind_ticket_flow_t ON ind_ticket_flow (ticket_id);

CREATE TABLE IF NOT EXISTS ind_supervision (
    id          varchar(32)  NOT NULL,
    content     varchar(512),
    dept        varchar(64),
    unit_id     varchar(32),
    plan_date   varchar(16),
    status      varchar(16)  NOT NULL DEFAULT '进行中',
    progress    integer      NOT NULL DEFAULT 0,
    type        varchar(32),
    urged       integer      NOT NULL DEFAULT 0,
    del_flag    char(1)      NOT NULL DEFAULT '0',
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    version     integer      NOT NULL DEFAULT 0,
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_ind_supervision PRIMARY KEY (id)
);
COMMENT ON TABLE ind_supervision IS '指标监测-督办任务';

-- ----------------------------------------------------------------------------
-- 考核评分 / 场景 / 关注 / 收藏 / 提示语 / 订阅
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_assess_score (
    id            bigint       NOT NULL,
    unit_id       varchar(32)  NOT NULL,
    unit_name     varchar(64),
    eff           numeric(6,2) NOT NULL DEFAULT 0,
    qual          numeric(6,2) NOT NULL DEFAULT 0,
    coef          numeric(6,3) NOT NULL DEFAULT 1,
    leader_score  numeric(6,2),
    leader_remark varchar(512),
    stat_year     integer      NOT NULL,
    tenant_id     varchar(20)  NOT NULL DEFAULT '000000',
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_ind_assess_score PRIMARY KEY (id)
);
COMMENT ON TABLE ind_assess_score IS '指标监测-考核评分（total=eff×0.6+qual×0.4 读时现算并排名）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_assess_unit ON ind_assess_score (unit_id, stat_year);

CREATE TABLE IF NOT EXISTS ind_scene (
    id             varchar(32)  NOT NULL,
    name           varchar(128) NOT NULL,
    domain         varchar(32),
    cat            varchar(32),
    level          varchar(16),
    visits         integer      NOT NULL DEFAULT 0,
    applies        integer      NOT NULL DEFAULT 0,
    favorites      integer      NOT NULL DEFAULT 0,
    perm           char(1)      NOT NULL DEFAULT '1',
    indicators_json text,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_scene PRIMARY KEY (id)
);
COMMENT ON TABLE ind_scene IS '指标监测-监测场景';

CREATE TABLE IF NOT EXISTS ind_scene_follow (
    id          bigint      NOT NULL,
    scene_id    varchar(32) NOT NULL,
    user_id     bigint      NOT NULL,
    tenant_id   varchar(20) NOT NULL DEFAULT '000000',
    create_time timestamp,
    CONSTRAINT pk_ind_scene_follow PRIMARY KEY (id)
);
COMMENT ON TABLE ind_scene_follow IS '指标监测-场景关注（按用户）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_scene_follow ON ind_scene_follow (scene_id, user_id);

CREATE TABLE IF NOT EXISTS ind_favorite (
    id           bigint      NOT NULL,
    user_id      bigint      NOT NULL,
    indicator_id varchar(32) NOT NULL,
    tenant_id    varchar(20) NOT NULL DEFAULT '000000',
    create_time  timestamp,
    CONSTRAINT pk_ind_favorite PRIMARY KEY (id)
);
COMMENT ON TABLE ind_favorite IS '指标监测-指标收藏（按用户）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_favorite ON ind_favorite (user_id, indicator_id);

CREATE TABLE IF NOT EXISTS ind_hint (
    indicator_id varchar(32)   NOT NULL,
    text         varchar(1024),
    updated_by   bigint,
    updated_at   timestamp,
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_hint PRIMARY KEY (indicator_id)
);
COMMENT ON TABLE ind_hint IS '指标监测-业务部门手工提示语（详情页优先展示）';

CREATE TABLE IF NOT EXISTS ind_subscription (
    id             varchar(32)  NOT NULL,
    user_id        bigint       NOT NULL,
    name           varchar(128),
    target_type    varchar(8)   NOT NULL,
    target_id      varchar(32)  NOT NULL,
    target_name    varchar(128),
    condition      varchar(255),
    frequency      varchar(32),
    channels_json  varchar(255),
    receivers_json text,
    enabled        char(1)      NOT NULL DEFAULT '1',
    last_sent_at   varchar(32),
    next_at        varchar(32),
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_subscription PRIMARY KEY (id)
);
COMMENT ON TABLE ind_subscription IS '指标监测-订阅（同用户+同目标重复订阅覆盖不报错）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ind_subscription ON ind_subscription (user_id, target_type, target_id) WHERE del_flag = '0';

-- ----------------------------------------------------------------------------
-- 质量：矩阵 / 问题 / 规则
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_quality_matrix (
    id             bigint       NOT NULL,
    indicator_id   varchar(32)  NOT NULL,
    indicator_name varchar(128),
    unit_id        varchar(32),
    unit_name      varchar(64),
    cells_json     varchar(255) NOT NULL,
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    update_time    timestamp,
    CONSTRAINT pk_ind_quality_matrix PRIMARY KEY (id)
);
COMMENT ON TABLE ind_quality_matrix IS '指标监测-质量矩阵（四性单元格灯色 JSON）';
CREATE INDEX IF NOT EXISTS idx_ind_qmatrix_ind ON ind_quality_matrix (indicator_id);

CREATE TABLE IF NOT EXISTS ind_quality_issue (
    id             varchar(32)  NOT NULL,
    indicator_id   varchar(32),
    indicator_name varchar(128),
    unit_id        varchar(32),
    unit_name      varchar(64),
    nature         varchar(16),
    level          varchar(8),
    description    varchar(512),
    found_at       varchar(16),
    days           integer      NOT NULL DEFAULT 0,
    status         varchar(16)  NOT NULL DEFAULT '待整改',
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_ind_quality_issue PRIMARY KEY (id)
);
COMMENT ON TABLE ind_quality_issue IS '指标监测-质量问题清单（契约字段 desc → description）';
CREATE INDEX IF NOT EXISTS idx_ind_qissue_filter ON ind_quality_issue (nature, status, unit_id);

CREATE TABLE IF NOT EXISTS ind_quality_rule (
    id        bigint       NOT NULL,
    nature    varchar(16)  NOT NULL,
    rule      varchar(255),
    item      varchar(128),
    sort_no   integer      NOT NULL DEFAULT 0,
    tenant_id varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_quality_rule PRIMARY KEY (id)
);
COMMENT ON TABLE ind_quality_rule IS '指标监测-质量规则配置';

-- ----------------------------------------------------------------------------
-- 运营：接入情况 / 溯源轨迹 / 责任人 / 操作日志 / 公告 / 实时值
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_ops_ingest (
    id         bigint       NOT NULL,
    system     varchar(64)  NOT NULL,
    indicators integer      NOT NULL DEFAULT 0,
    direct     integer      NOT NULL DEFAULT 0,
    rate       numeric(6,2) NOT NULL DEFAULT 0,
    freq       varchar(32),
    status     varchar(16),
    sort_no    integer      NOT NULL DEFAULT 0,
    tenant_id  varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_ops_ingest PRIMARY KEY (id)
);
COMMENT ON TABLE ind_ops_ingest IS '指标监测-采集接入情况';

CREATE TABLE IF NOT EXISTS ind_ops_trace (
    id             bigint       NOT NULL,
    indicator_id   varchar(32),
    indicator_name varchar(128),
    src_system     varchar(64),
    real_src       varchar(64),
    table_name     varchar(64),
    field_name     varchar(64),
    way            varchar(32),
    freq           varchar(16),
    status         varchar(16),
    chain_json     varchar(128),
    sort_no        integer      NOT NULL DEFAULT 0,
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_ops_trace PRIMARY KEY (id)
);
COMMENT ON TABLE ind_ops_trace IS '指标监测-血缘溯源轨迹（契约字段 table/field → table_name/field_name）';

CREATE TABLE IF NOT EXISTS ind_meta_user (
    id         bigint      NOT NULL,
    name       varchar(64) NOT NULL,
    role       varchar(64),
    unit       varchar(64),
    last_login varchar(32),
    sort_no    integer     NOT NULL DEFAULT 0,
    tenant_id  varchar(20) NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_meta_user PRIMARY KEY (id)
);
COMMENT ON TABLE ind_meta_user IS '指标监测-责任人清单（运营台账）';

CREATE TABLE IF NOT EXISTS ind_ops_log (
    id          bigint       NOT NULL,
    user_id     bigint,
    user_name   varchar(64),
    dept        varchar(64),
    action      varchar(255) NOT NULL,
    object_type varchar(32),
    object_id   varchar(64),
    before_json text,
    after_json  text,
    ip          varchar(64),
    created_at  timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_ops_log PRIMARY KEY (id)
);
COMMENT ON TABLE ind_ops_log IS '指标监测-写操作审计留痕（所有写操作必写，查询不写）';
CREATE INDEX IF NOT EXISTS idx_ind_ops_log_time ON ind_ops_log (created_at);

CREATE TABLE IF NOT EXISTS ind_notice (
    id          bigint       NOT NULL,
    type        varchar(32),
    text        varchar(512),
    notice_date varchar(16),
    sort_no     integer      NOT NULL DEFAULT 0,
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_notice PRIMARY KEY (id)
);
COMMENT ON TABLE ind_notice IS '指标监测-通知公告（契约字段 date → notice_date）';

CREATE TABLE IF NOT EXISTS ind_realtime (
    id          varchar(32)   NOT NULL,
    name        varchar(64)   NOT NULL,
    unit        varchar(16),
    value       numeric(18,4) NOT NULL DEFAULT 0,
    yoy         numeric(9,4)  NOT NULL DEFAULT 0,
    curve_json  varchar(1024),
    updated_at  timestamp,
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_realtime PRIMARY KEY (id)
);
COMMENT ON TABLE ind_realtime IS '指标监测-实时值（curve 为 24 点序列，SSE 推送与轮询兜底同源）';

-- ----------------------------------------------------------------------------
-- 首页统计快照 / 待办配置
-- 首页统计是企业级口径（全量指标库 1872 条），字典模块只承载样例指标，
-- 统计快照由采集链路定期刷新；待办里工单类计数读时现算，其余为配置基数。
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ind_home_stat (
    id               integer     NOT NULL,
    total            integer     NOT NULL DEFAULT 0,
    ingested         integer     NOT NULL DEFAULT 0,
    direct           integer     NOT NULL DEFAULT 0,
    manual           integer     NOT NULL DEFAULT 0,
    monitored        integer     NOT NULL DEFAULT 0,
    dept_stats_json  text,
    unit_ingest_json text,
    tenant_id        varchar(20) NOT NULL DEFAULT '000000',
    update_time      timestamp,
    CONSTRAINT pk_ind_home_stat PRIMARY KEY (id)
);
COMMENT ON TABLE ind_home_stat IS '指标监测-首页统计快照（rate=ingested/total×100 读时现算）';

CREATE TABLE IF NOT EXISTS ind_todo_config (
    id          bigint      NOT NULL,
    type        varchar(64) NOT NULL,
    base_count  integer     NOT NULL DEFAULT 0,
    route       varchar(64),
    ticket_type varchar(32),
    sort_no     integer     NOT NULL DEFAULT 0,
    tenant_id   varchar(20) NOT NULL DEFAULT '000000',
    CONSTRAINT pk_ind_todo_config PRIMARY KEY (id)
);
COMMENT ON TABLE ind_todo_config IS '指标监测-待办配置（ticket_type 非空时计数=该类型未完成工单数，否则取 base_count）';