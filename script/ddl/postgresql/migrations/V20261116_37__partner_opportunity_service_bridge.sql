-- ============================================================================
-- V20261116_37 伙伴关系管理 · 05 卷机会服务与治理域：通用桥接 7 表（纯 DDL，无业务种子）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.1（通用桥接资源表名建议）+ 附录 A.29/A.30/A.31/A.43/A.44/A.45/A.48。
-- 真源：oa-web src/views/partner/demo/business.ts（bdb 简化形状，source.ts datasets 回填）。
-- 口径与 V20261116_30 完全一致（varchar 审计 / owner 档归属列 / 幂等 DDL）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 7 新表（全部 owner 档；partner/supplier 为名称文本列，与 04 卷 dealer 先例同口径）：
--   fe_partner_performance        绩效快照（A.31，supplier+Q/C/D/S 四维+total/grade/trend）
--   fe_partner_ticket             工单快照（A.29，priority high/medium/low，status open/assigned/resolved）
--   fe_partner_training           培训记录快照（A.30；§5.1 建议名 fe_partner_training_plan
--                                 由专项培训计划富形状占用，桥接改用本名，见 05 卷 §5.13）
--   fe_partner_certification      认证快照（A.43，status active/expiring/expired）
--   fe_partner_deal_registration  商机报备快照（A.44，status protected/expired/conflict/won）
--   fe_partner_commission         佣金快照（A.45，rate 0–1，status calc/approved/paid）
--   fe_partner_joint_opportunity  联合商机快照（A.48，stage lead/proposal/negotiation/won/lost）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 桥接 7 资源与专项族是两套形状（bdb vs pdb/sdb/trdb/odb），各自独立建表不复用：
--     专项记分卡 fe_partner_scorecard / 专项工单 fe_partner_service_ticket /
--     专项培训计划 fe_partner_training_plan 在后续迁移建立。
--   * training.date 避 SQL 关键字 ⇒ training_date 列，Converter 显式映射。
--   * joint_opportunity.owner 为业务负责人文本列（与归属 owner_id 并存，marketingCampaign 先例）。
--   * 无业务种子：运行期数据经 CRUD 端点创建（与 01~04 卷无种子口径一致）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、绩效快照 fe_partner_performance（owner 档，business.ts Performance）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_performance (
    id                bigint        NOT NULL,
    supplier          varchar(128)  NOT NULL,
    q                 numeric(5,1)  NOT NULL DEFAULT 0,
    c                 numeric(5,1)  NOT NULL DEFAULT 0,
    d                 numeric(5,1)  NOT NULL DEFAULT 0,
    s                 numeric(5,1)  NOT NULL DEFAULT 0,
    total             numeric(5,1)  NOT NULL DEFAULT 0,
    grade             varchar(8)    NOT NULL DEFAULT '',
    trend             numeric(5,1)  NOT NULL DEFAULT 0,
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_performance PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_performance IS '绩效快照（05 卷 §5.1 桥接 performance，business.ts Performance；与专项记分卡 fe_partner_scorecard 两套形状）';
COMMENT ON COLUMN fe_partner_performance.supplier IS '供应商名称文本（bdb 形状无 partnerId）';
COMMENT ON COLUMN fe_partner_performance.q IS '质量得分 0–100';
COMMENT ON COLUMN fe_partner_performance.c IS '成本得分 0–100';
COMMENT ON COLUMN fe_partner_performance.d IS '交付得分 0–100';
COMMENT ON COLUMN fe_partner_performance.s IS '服务得分 0–100';
COMMENT ON COLUMN fe_partner_performance.total IS '总分 0–100';
COMMENT ON COLUMN fe_partner_performance.grade IS '绩效等级文本（A–E）';
COMMENT ON COLUMN fe_partner_performance.trend IS '环比变化（可为负）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_performance_owner ON fe_partner_performance (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_performance_dept ON fe_partner_performance (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 二、工单快照 fe_partner_ticket（owner 档，business.ts Ticket）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_ticket (
    id                bigint        NOT NULL,
    partner           varchar(128)  NOT NULL,
    type              varchar(64)   NOT NULL,
    title             varchar(256)  NOT NULL,
    priority          varchar(16)   NOT NULL DEFAULT 'medium',
    status            varchar(16)   NOT NULL DEFAULT 'open',
    assignee          varchar(64)   NOT NULL DEFAULT '',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_ticket PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_ticket IS '工单快照（05 卷 §5.1 桥接 ticket，business.ts Ticket；与专项 SLA 工单 fe_partner_service_ticket 两套形状）';
COMMENT ON COLUMN fe_partner_ticket.partner IS '伙伴名称文本';
COMMENT ON COLUMN fe_partner_ticket.type IS '工单类型自由文本';
COMMENT ON COLUMN fe_partner_ticket.priority IS 'high 高 / medium 中 / low 低';
COMMENT ON COLUMN fe_partner_ticket.status IS 'open 待处理 / assigned 已指派 / resolved 已解决';
COMMENT ON COLUMN fe_partner_ticket.assignee IS '处理人姓名文本';
CREATE INDEX IF NOT EXISTS idx_fe_partner_ticket_owner ON fe_partner_ticket (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_ticket_dept ON fe_partner_ticket (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_ticket_status ON fe_partner_ticket (del_flag, status);


-- ----------------------------------------------------------------------------
-- 三、培训记录快照 fe_partner_training（owner 档，business.ts Training）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_training (
    id                bigint        NOT NULL,
    partner           varchar(128)  NOT NULL,
    course            varchar(128)  NOT NULL,
    score             numeric(5,1)  NOT NULL DEFAULT 0,
    certified         boolean       NOT NULL DEFAULT false,
    training_date     date,
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_training PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_training IS '培训记录快照（05 卷 §5.1 桥接 training，business.ts Training；建议名 fe_partner_training_plan 由专项培训计划占用）';
COMMENT ON COLUMN fe_partner_training.partner IS '伙伴名称文本';
COMMENT ON COLUMN fe_partner_training.course IS '课程名称文本';
COMMENT ON COLUMN fe_partner_training.score IS '考试得分';
COMMENT ON COLUMN fe_partner_training.certified IS '是否已认证';
COMMENT ON COLUMN fe_partner_training.training_date IS '培训日期（demo 字段 date，避关键字改名）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_training_owner ON fe_partner_training (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_training_dept ON fe_partner_training (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 四、认证快照 fe_partner_certification（owner 档，business.ts Certification）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_certification (
    id                bigint        NOT NULL,
    partner           varchar(128)  NOT NULL,
    level             varchar(64)   NOT NULL,
    valid_to          date,
    status            varchar(16)   NOT NULL DEFAULT 'active',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_certification PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_certification IS '认证快照（05 卷 §5.1 桥接 certification，business.ts Certification；与专项生态认证 fe_partner_eco_cert 两套形状）';
COMMENT ON COLUMN fe_partner_certification.partner IS '伙伴名称文本';
COMMENT ON COLUMN fe_partner_certification.level IS '认证等级自由文本';
COMMENT ON COLUMN fe_partner_certification.valid_to IS '有效期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_certification.status IS 'active 有效 / expiring 临期 / expired 已过期';
CREATE INDEX IF NOT EXISTS idx_fe_partner_certification_owner ON fe_partner_certification (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_certification_dept ON fe_partner_certification (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_certification_status ON fe_partner_certification (del_flag, status);


-- ----------------------------------------------------------------------------
-- 五、商机报备快照 fe_partner_deal_registration（owner 档，business.ts DealReg）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_deal_registration (
    id                bigint        NOT NULL,
    partner           varchar(128)  NOT NULL,
    customer          varchar(128)  NOT NULL,
    project           varchar(256)  NOT NULL,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    expected_date     date,
    protect_until     date,
    status            varchar(16)   NOT NULL DEFAULT 'protected',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_deal_registration PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_deal_registration IS '商机报备快照（05 卷 §5.1 桥接 dealReg，business.ts DealReg；与专项商机 fe_partner_opportunity 两套形状）';
COMMENT ON COLUMN fe_partner_deal_registration.partner IS '伙伴名称文本';
COMMENT ON COLUMN fe_partner_deal_registration.customer IS '客户名称文本';
COMMENT ON COLUMN fe_partner_deal_registration.project IS '项目名称文本';
COMMENT ON COLUMN fe_partner_deal_registration.amount IS '预计金额（万元）';
COMMENT ON COLUMN fe_partner_deal_registration.expected_date IS '预计成交日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_deal_registration.protect_until IS '保护期截止 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_deal_registration.status IS 'protected 保护中 / expired 已过期 / conflict 冲突 / won 已赢单';
CREATE INDEX IF NOT EXISTS idx_fe_partner_deal_registration_owner ON fe_partner_deal_registration (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_deal_registration_dept ON fe_partner_deal_registration (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_deal_registration_status ON fe_partner_deal_registration (del_flag, status);


-- ----------------------------------------------------------------------------
-- 六、佣金快照 fe_partner_commission（owner 档，business.ts Commission）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_commission (
    id                bigint        NOT NULL,
    partner           varchar(128)  NOT NULL,
    deal              varchar(128)  NOT NULL,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    rate              numeric(10,4) NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'calc',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_commission PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_commission IS '佣金快照（05 卷 §5.1 桥接 commission，business.ts Commission）';
COMMENT ON COLUMN fe_partner_commission.partner IS '伙伴名称文本';
COMMENT ON COLUMN fe_partner_commission.deal IS '关联商机名称文本';
COMMENT ON COLUMN fe_partner_commission.amount IS '佣金金额（万元）';
COMMENT ON COLUMN fe_partner_commission.rate IS '佣金比率 0–1（契约铁律）';
COMMENT ON COLUMN fe_partner_commission.status IS 'calc 待确认 / approved 已批准 / paid 已支付';
CREATE INDEX IF NOT EXISTS idx_fe_partner_commission_owner ON fe_partner_commission (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_commission_dept ON fe_partner_commission (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_commission_status ON fe_partner_commission (del_flag, status);


-- ----------------------------------------------------------------------------
-- 七、联合商机快照 fe_partner_joint_opportunity（owner 档，business.ts JointOpp）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_joint_opportunity (
    id                bigint        NOT NULL,
    partner           varchar(128)  NOT NULL,
    name              varchar(256)  NOT NULL,
    stage             varchar(16)   NOT NULL DEFAULT 'lead',
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    owner             varchar(64)   NOT NULL DEFAULT '',
    crm_opp           varchar(64)   NOT NULL DEFAULT '',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_joint_opportunity PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_joint_opportunity IS '联合商机快照（05 卷 §5.1 桥接 jointOpp，business.ts JointOpp；与专项商机 fe_partner_opportunity 两套形状）';
COMMENT ON COLUMN fe_partner_joint_opportunity.partner IS '伙伴名称文本';
COMMENT ON COLUMN fe_partner_joint_opportunity.name IS '联合商机名称';
COMMENT ON COLUMN fe_partner_joint_opportunity.stage IS 'lead 线索 / proposal 方案 / negotiation 商务 / won 赢单 / lost 丢单';
COMMENT ON COLUMN fe_partner_joint_opportunity.amount IS '预计金额（万元）';
COMMENT ON COLUMN fe_partner_joint_opportunity.owner IS '业务负责人姓名文本（与归属 owner_id 并存）';
COMMENT ON COLUMN fe_partner_joint_opportunity.crm_opp IS 'CRM 商机号文本';
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_opportunity_owner ON fe_partner_joint_opportunity (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_opportunity_dept ON fe_partner_joint_opportunity (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_opportunity_stage ON fe_partner_joint_opportunity (del_flag, stage);