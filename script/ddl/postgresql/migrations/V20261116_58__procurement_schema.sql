-- =============================================================================
-- 伙伴关系管理系统 · 06 卷 · 采购门户域 F0 表结构（20261117-chenweihua）
-- 契约：06-采购门户域.md §6.0–§6.10；附录 A.100.25（procurement 族）；demo procurement.ts
-- 模块：并入既有 partner 模块包 org.flowengine.partner.procurement.*（契约 §6.0.6 第二选项）
-- 表前缀 fe_tender_（契约 §6.0.6）；控制器路径仍 /partner/procurement。
-- 裁决：
--   1) 12 核心表 + 5 首页内容表（news/document/help/feedback/contact）。指标字典 28 项为静态元数据，
--      硬编码于 ProcurementMetricDictionary，不建表；驾驶舱 8 组指标实时计算，不建表。
--   2) id 一律雪花 bigint（字符串出参）；种子用固定 bigint 段（95xxx/96xxx），运行期 ASSIGN_ID。
--   3) orgId 外部组织引用键 varchar（demo org01–org06，非本域实体）；supplierId/expertId/winnerId
--      引用本域 fe_tender_supplier/fe_tender_expert 雪花 id（bigint）。
--   4) 金额 numeric(18,2) 万元；比率/权重 numeric(9,6)（0–1）；保证金利息 numeric(18,4)（×0.0005 四位）；
--      信用分 integer（0–100）。
--   5) 时间粒度：createdAt/公示起止/publicityUntil/资质有效期/制度生效日 date（yyyy-MM-dd）；
--      报名/投标截止带小时、各动作 At、审计 at、资讯发布时间 timestamp（yyyy-MM-dd HH:mm:ss）。
--      demo day() 输出 ISO，后端按契约铁律规范化为 yyyy-MM-dd / yyyy-MM-dd HH:mm:ss。
--   6) 内嵌数组（milestones/lotIds/attachments/documents/clarifications/records/disqualified/
--      committee/scores/deviations/objections/qualifications/categories/avoidHistory）一律 text 列存 JSON，
--      实体 String + JsonTextSerializer 出参数组；weights 用四个 numeric 列（lot/evaluation）；
--      handover 可选对象 text 列（实体类型化子对象，null 安全）。
--   7) version 仅 fe_tender_bid 列（附录 Bid 列 version，递交递增 + 乐观锁）；其余资源附录未列 version ⇒ 无 version 列。
--   8) help.desc 对外字段名 desc，DB 列名 description（避 SQL 保留字），converter 映射。
--   9) 逻辑删 del_flag '0'/'1' 显式条件；审计列 create_by/create_time/update_by/update_time；tenant_id 默认 000000。
-- 幂等：CREATE TABLE IF NOT EXISTS + CREATE INDEX IF NOT EXISTS；无 BEGIN/COMMIT/DROP。
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. 招标项目 fe_tender_project
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_project (
    id           bigint        NOT NULL,
    code         varchar(64)   NOT NULL,
    name         varchar(200)  NOT NULL,
    category     varchar(40)   NOT NULL,
    method       varchar(40)   NOT NULL,
    budget       numeric(18,2) NOT NULL DEFAULT 0,
    estimate     numeric(18,2) NOT NULL DEFAULT 0,
    cap          numeric(18,2) NOT NULL DEFAULT 0,
    status       varchar(20)   NOT NULL,
    org_id       varchar(64),
    org_name     varchar(200),
    plan_year    integer       NOT NULL DEFAULT 2026,
    owner        varchar(64),
    created_at   date          NOT NULL,
    description  text,
    milestones   text,
    lot_ids      text,
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_tender_project PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_project_status   ON fe_tender_project (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_tender_project_category ON fe_tender_project (del_flag, category);
CREATE INDEX IF NOT EXISTS idx_tender_project_org      ON fe_tender_project (del_flag, org_id);
CREATE INDEX IF NOT EXISTS idx_tender_project_created  ON fe_tender_project (created_at);
COMMENT ON TABLE  fe_tender_project IS '招标项目（06 卷 §6.5，附录 TenderProject）';
COMMENT ON COLUMN fe_tender_project.code IS '项目编号 ZB2026NNNN';
COMMENT ON COLUMN fe_tender_project.category IS '五分类 goods_operating/service_operating/goods_engineering/service_engineering/construction_engineering';
COMMENT ON COLUMN fe_tender_project.method IS '采购方式 public_tender/invited_tender/competitive_negotiation/single_source/inquiry';
COMMENT ON COLUMN fe_tender_project.budget IS '预算金额（万元）';
COMMENT ON COLUMN fe_tender_project.estimate IS '招标估算价（万元），保证金上限基数';
COMMENT ON COLUMN fe_tender_project.cap IS '最高限价（万元）';
COMMENT ON COLUMN fe_tender_project.status IS '项目状态 13 态（含 cancelled/failed 旁路）';
COMMENT ON COLUMN fe_tender_project.org_id IS '采购人组织引用键（org01–org06）';
COMMENT ON COLUMN fe_tender_project.plan_year IS '计划年度';
COMMENT ON COLUMN fe_tender_project.owner IS '采购负责人';
COMMENT ON COLUMN fe_tender_project.created_at IS '立项日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_tender_project.milestones IS '里程碑 Milestone[] JSON';
COMMENT ON COLUMN fe_tender_project.lot_ids IS '标段 id 列表 string[] JSON';

-- ---------------------------------------------------------------------------
-- 2. 标段 fe_tender_lot
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_lot (
    id                bigint        NOT NULL,
    project_id        bigint        NOT NULL,
    lot_no            varchar(40)   NOT NULL,
    title             varchar(200)  NOT NULL,
    item_count        integer       NOT NULL DEFAULT 0,
    budget            numeric(18,2) NOT NULL DEFAULT 0,
    cap               numeric(18,2) NOT NULL DEFAULT 0,
    eval_method       varchar(40)   NOT NULL,
    weight_price      numeric(9,6)  NOT NULL DEFAULT 0,
    weight_tech       numeric(9,6)  NOT NULL DEFAULT 0,
    weight_commercial numeric(9,6)  NOT NULL DEFAULT 0,
    weight_delivery   numeric(9,6)  NOT NULL DEFAULT 0,
    register_deadline timestamp,
    bid_deadline      timestamp,
    status            varchar(20)   NOT NULL,
    winner_id         bigint,
    award_amount      numeric(18,2),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_tender_lot PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_lot_project ON fe_tender_lot (del_flag, project_id);
CREATE INDEX IF NOT EXISTS idx_tender_lot_status  ON fe_tender_lot (del_flag, status);
COMMENT ON TABLE  fe_tender_lot IS '标段（06 卷 §6.5，附录 TenderLot）';
COMMENT ON COLUMN fe_tender_lot.eval_method IS '评标办法 evaluated_lowest/comprehensive/lowest_price';
COMMENT ON COLUMN fe_tender_lot.weight_price IS '价格权重（0–1，四项合计 1）';
COMMENT ON COLUMN fe_tender_lot.register_deadline IS '报名截止 yyyy-MM-dd HH:mm:ss';
COMMENT ON COLUMN fe_tender_lot.bid_deadline IS '投标截止 yyyy-MM-dd HH:mm:ss';
COMMENT ON COLUMN fe_tender_lot.winner_id IS '中标供应商 id（定标后）';
COMMENT ON COLUMN fe_tender_lot.award_amount IS '中标金额（万元）';

-- ---------------------------------------------------------------------------
-- 3. 公告 fe_tender_notice
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_notice (
    id                bigint        NOT NULL,
    project_id        bigint        NOT NULL,
    lot_id            bigint,
    type              varchar(40)   NOT NULL,
    title             varchar(200)  NOT NULL,
    body              text,
    publish_at        timestamp,
    publicity_until   date,
    register_deadline timestamp,
    status            varchar(20)   NOT NULL DEFAULT 'draft',
    scope             varchar(20)   NOT NULL DEFAULT 'public',
    attachments       text,
    related_notice_id bigint,
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_tender_notice PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_notice_project ON fe_tender_notice (del_flag, project_id);
CREATE INDEX IF NOT EXISTS idx_tender_notice_lot     ON fe_tender_notice (del_flag, lot_id);
CREATE INDEX IF NOT EXISTS idx_tender_notice_status  ON fe_tender_notice (del_flag, status, scope);
CREATE INDEX IF NOT EXISTS idx_tender_notice_publish ON fe_tender_notice (publish_at);
COMMENT ON TABLE  fe_tender_notice IS '招标公告（06 卷 §6.5，附录 TenderNotice）';
COMMENT ON COLUMN fe_tender_notice.type IS '公告类型 11 类 tender/prequalification/change/clarification/candidate/result/discard/comparison/sale/inquiry/sale_result';
COMMENT ON COLUMN fe_tender_notice.status IS 'draft/published/archived';
COMMENT ON COLUMN fe_tender_notice.scope IS 'public/invited（对外只返回 published 且 public）';
COMMENT ON COLUMN fe_tender_notice.publicity_until IS '公示截止 yyyy-MM-dd（结果类公告）';
COMMENT ON COLUMN fe_tender_notice.attachments IS '附件 {name,size}[] JSON';
COMMENT ON COLUMN fe_tender_notice.related_notice_id IS '关联公告 id（变更/澄清指向原公告）';

-- ---------------------------------------------------------------------------
-- 4. 报名 fe_tender_registration
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_registration (
    id             bigint        NOT NULL,
    project_id     bigint        NOT NULL,
    lot_id         bigint        NOT NULL,
    supplier_id    bigint        NOT NULL,
    applied_at     timestamp,
    status         varchar(20)   NOT NULL DEFAULT 'applied',
    channel        varchar(20)   NOT NULL DEFAULT 'public',
    qualify_result varchar(20),
    reject_reason  varchar(500),
    documents      text,
    deposit_id     bigint,
    remark         varchar(500),
    del_flag       char(1)       NOT NULL DEFAULT '0',
    tenant_id      varchar(20)   NOT NULL DEFAULT '000000',
    create_by      varchar(64),
    create_time    timestamp,
    update_by      varchar(64),
    update_time    timestamp,
    CONSTRAINT pk_fe_tender_registration PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_reg_lot      ON fe_tender_registration (del_flag, lot_id);
CREATE INDEX IF NOT EXISTS idx_tender_reg_supplier ON fe_tender_registration (del_flag, supplier_id);
CREATE INDEX IF NOT EXISTS idx_tender_reg_status   ON fe_tender_registration (del_flag, status);
COMMENT ON TABLE  fe_tender_registration IS '投标报名（06 卷 §6.5，附录 Registration）';
COMMENT ON COLUMN fe_tender_registration.status IS 'applied/qualifying/qualified/rejected';
COMMENT ON COLUMN fe_tender_registration.channel IS 'invited/public（定向邀请/公开报名）';
COMMENT ON COLUMN fe_tender_registration.qualify_result IS '资格审查结论（qualified/rejected）';
COMMENT ON COLUMN fe_tender_registration.reject_reason IS '驳回原因（仅本人可见）';
COMMENT ON COLUMN fe_tender_registration.documents IS '报名资料 string[] JSON';
COMMENT ON COLUMN fe_tender_registration.deposit_id IS '关联保证金 id';

-- ---------------------------------------------------------------------------
-- 5. 保证金 fe_tender_deposit
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_deposit (
    id              bigint        NOT NULL,
    registration_id bigint        NOT NULL,
    method          varchar(20)   NOT NULL,
    amount          numeric(18,2) NOT NULL DEFAULT 0,
    cap_ratio       numeric(9,6)  NOT NULL DEFAULT 0,
    paid_at         timestamp,
    verified_at     timestamp,
    refund_due_at   timestamp,
    refunded_at     timestamp,
    interest        numeric(18,4) NOT NULL DEFAULT 0,
    status          varchar(20)   NOT NULL DEFAULT 'unpaid',
    forfeit_reason  varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_tender_deposit PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_deposit_reg    ON fe_tender_deposit (del_flag, registration_id);
CREATE INDEX IF NOT EXISTS idx_tender_deposit_status ON fe_tender_deposit (del_flag, status);
COMMENT ON TABLE  fe_tender_deposit IS '投标保证金（06 卷 §6.5，附录 Deposit）';
COMMENT ON COLUMN fe_tender_deposit.method IS '缴纳方式 cash/transfer/guarantee/insurance';
COMMENT ON COLUMN fe_tender_deposit.amount IS '保证金金额（万元），上限=项目估算价×2%';
COMMENT ON COLUMN fe_tender_deposit.cap_ratio IS '占估算价比例（0–1）';
COMMENT ON COLUMN fe_tender_deposit.interest IS '退还利息（万元）=金额×0.0005，四位小数';
COMMENT ON COLUMN fe_tender_deposit.status IS 'unpaid/paid/verified/refunded/forfeited';
COMMENT ON COLUMN fe_tender_deposit.refund_due_at IS '应退日期（逾期未退指标源）';

-- ---------------------------------------------------------------------------
-- 6. 投标 fe_tender_bid（唯一带 version 的核心资源）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_bid (
    id              bigint        NOT NULL,
    registration_id bigint        NOT NULL,
    project_id      bigint        NOT NULL,
    lot_id          bigint        NOT NULL,
    supplier_id     bigint        NOT NULL,
    tech_file       varchar(200),
    biz_file        varchar(200),
    encrypted_at    timestamp,
    submitted_at    timestamp,
    version         integer       NOT NULL DEFAULT 1,
    status          varchar(20)   NOT NULL DEFAULT 'draft',
    quote_amount    numeric(18,2) NOT NULL DEFAULT 0,
    clarifications  text,
    reject_reason   varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_tender_bid PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_bid_lot      ON fe_tender_bid (del_flag, lot_id);
CREATE INDEX IF NOT EXISTS idx_tender_bid_supplier ON fe_tender_bid (del_flag, supplier_id);
CREATE INDEX IF NOT EXISTS idx_tender_bid_reg      ON fe_tender_bid (del_flag, registration_id);
CREATE INDEX IF NOT EXISTS idx_tender_bid_status   ON fe_tender_bid (del_flag, status);
COMMENT ON TABLE  fe_tender_bid IS '投标文件（06 卷 §6.5，附录 Bid；version 递交递增 + 乐观锁）';
COMMENT ON COLUMN fe_tender_bid.status IS 'draft/encrypted/submitted/opened/withdrawn/rejected/disqualified';
COMMENT ON COLUMN fe_tender_bid.quote_amount IS '投标报价（万元）';
COMMENT ON COLUMN fe_tender_bid.version IS '乐观锁版本号（新建 1，递交递增）';
COMMENT ON COLUMN fe_tender_bid.clarifications IS '澄清往来 JSON 数组';
COMMENT ON COLUMN fe_tender_bid.reject_reason IS '拒收/废标原因（仅本人可见）';

-- ---------------------------------------------------------------------------
-- 7. 开标记录 fe_tender_opening
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_opening (
    id           bigint        NOT NULL,
    project_id   bigint        NOT NULL,
    lot_id       bigint        NOT NULL,
    opened_at    timestamp,
    host         varchar(64),
    records      text,
    disqualified text,
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_tender_opening PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_opening_lot ON fe_tender_opening (del_flag, lot_id);
COMMENT ON TABLE  fe_tender_opening IS '开标记录（06 卷 §6.5，附录 OpeningRecord）';
COMMENT ON COLUMN fe_tender_opening.records IS '唱标记录 {supplierName,quoteAmount,at}[] JSON';
COMMENT ON COLUMN fe_tender_opening.disqualified IS '废标 {supplierName,reason}[] JSON';

-- ---------------------------------------------------------------------------
-- 8. 评标 fe_tender_evaluation
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_evaluation (
    id                bigint        NOT NULL,
    project_id        bigint        NOT NULL,
    lot_id            bigint        NOT NULL,
    method            varchar(40)   NOT NULL,
    weight_price      numeric(9,6)  NOT NULL DEFAULT 0,
    weight_tech       numeric(9,6)  NOT NULL DEFAULT 0,
    weight_commercial numeric(9,6)  NOT NULL DEFAULT 0,
    weight_delivery   numeric(9,6)  NOT NULL DEFAULT 0,
    committee         text,
    scores            text,
    deviations        text,
    report            text,
    status            varchar(20)   NOT NULL DEFAULT 'committee_formed',
    draw_batch        varchar(64),
    draw_seed         integer,
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_tender_evaluation PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_eval_lot    ON fe_tender_evaluation (del_flag, lot_id);
CREATE INDEX IF NOT EXISTS idx_tender_eval_status ON fe_tender_evaluation (del_flag, status);
COMMENT ON TABLE  fe_tender_evaluation IS '评标记录（06 卷 §6.5，附录 Evaluation；开标后预建）';
COMMENT ON COLUMN fe_tender_evaluation.committee IS '委员会 CommitteeMember[] JSON';
COMMENT ON COLUMN fe_tender_evaluation.scores IS '打分 EvalScore[] JSON';
COMMENT ON COLUMN fe_tender_evaluation.deviations IS '打分偏离 ScoreDeviation[] JSON';
COMMENT ON COLUMN fe_tender_evaluation.status IS 'committee_formed/reviewing/scored/reported';
COMMENT ON COLUMN fe_tender_evaluation.draw_batch IS '抽取批次 DR-{lotId}-{seed}';
COMMENT ON COLUMN fe_tender_evaluation.draw_seed IS '抽取伪随机种子（缺省 20261115，可复现）';

-- ---------------------------------------------------------------------------
-- 9. 定标与公示 fe_tender_award
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_award (
    id              bigint        NOT NULL,
    project_id      bigint        NOT NULL,
    lot_id          bigint        NOT NULL,
    winner_id       bigint        NOT NULL,
    supplier_name   varchar(200),
    award_amount    numeric(18,2) NOT NULL DEFAULT 0,
    approved_by     varchar(64),
    approved_at     timestamp,
    notice_id       bigint,
    publicity_start date,
    publicity_end   date,
    status          varchar(20)   NOT NULL DEFAULT 'approving',
    objections      text,
    handover        text,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_tender_award PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_award_lot    ON fe_tender_award (del_flag, lot_id);
CREATE INDEX IF NOT EXISTS idx_tender_award_status ON fe_tender_award (del_flag, status);
COMMENT ON TABLE  fe_tender_award IS '定标与公示（06 卷 §6.5，附录 Award）';
COMMENT ON COLUMN fe_tender_award.status IS 'approving/approved/notified/publicity/objected/archived';
COMMENT ON COLUMN fe_tender_award.publicity_start IS '公示开始 yyyy-MM-dd（公示期≥3 日）';
COMMENT ON COLUMN fe_tender_award.publicity_end IS '公示结束 yyyy-MM-dd';
COMMENT ON COLUMN fe_tender_award.objections IS '异议 {at,reason,result?}[] JSON';
COMMENT ON COLUMN fe_tender_award.handover IS '移交 {contractId?,orderId?,at} JSON 对象（可空）';

-- ---------------------------------------------------------------------------
-- 10. 投标供应商 fe_tender_supplier
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_supplier (
    id             bigint        NOT NULL,
    name           varchar(200)  NOT NULL,
    short_name     varchar(100),
    categories     text,
    qualifications text,
    grade          varchar(4)    NOT NULL DEFAULT 'C',
    credit_score   integer       NOT NULL DEFAULT 0,
    blacklisted    boolean       NOT NULL DEFAULT false,
    contact        varchar(100),
    org_type       varchar(40),
    remark         varchar(500),
    del_flag       char(1)       NOT NULL DEFAULT '0',
    tenant_id      varchar(20)   NOT NULL DEFAULT '000000',
    create_by      varchar(64),
    create_time    timestamp,
    update_by      varchar(64),
    update_time    timestamp,
    CONSTRAINT pk_fe_tender_supplier PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_supplier_grade ON fe_tender_supplier (del_flag, grade);
CREATE INDEX IF NOT EXISTS idx_tender_supplier_black ON fe_tender_supplier (del_flag, blacklisted);
COMMENT ON TABLE  fe_tender_supplier IS '投标供应商（06 卷 §6.5，附录 TenderSupplier）';
COMMENT ON COLUMN fe_tender_supplier.categories IS '准入品类 ProjectCategory[] JSON';
COMMENT ON COLUMN fe_tender_supplier.qualifications IS '资质 {name,validTo}[] JSON';
COMMENT ON COLUMN fe_tender_supplier.grade IS '等级 A/B/C/D';
COMMENT ON COLUMN fe_tender_supplier.credit_score IS '信用分 0–100';
COMMENT ON COLUMN fe_tender_supplier.blacklisted IS '风险黑名单（报名拦截源）';
COMMENT ON COLUMN fe_tender_supplier.org_type IS '组织类型 制造商/贸易商/服务商';

-- ---------------------------------------------------------------------------
-- 11. 评标专家 fe_tender_expert
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_expert (
    id            bigint        NOT NULL,
    name          varchar(100)  NOT NULL,
    org           varchar(200),
    major         varchar(100),
    title         varchar(100),
    status        varchar(20)   NOT NULL DEFAULT 'active',
    draw_count    integer       NOT NULL DEFAULT 0,
    avoid_history text,
    remark        varchar(500),
    del_flag      char(1)       NOT NULL DEFAULT '0',
    tenant_id     varchar(20)   NOT NULL DEFAULT '000000',
    create_by     varchar(64),
    create_time   timestamp,
    update_by     varchar(64),
    update_time   timestamp,
    CONSTRAINT pk_fe_tender_expert PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_expert_status ON fe_tender_expert (del_flag, status);
COMMENT ON TABLE  fe_tender_expert IS '评标专家（06 卷 §6.5，附录 TenderExpert）';
COMMENT ON COLUMN fe_tender_expert.status IS 'active/idle/disabled';
COMMENT ON COLUMN fe_tender_expert.draw_count IS '累计抽取次数（抽取成功 +1）';
COMMENT ON COLUMN fe_tender_expert.avoid_history IS '回避历史 {supplierId,reason}[] JSON';

-- ---------------------------------------------------------------------------
-- 12. 流程审计 fe_tender_audit（只增不改不删）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_audit (
    id          bigint        NOT NULL,
    at          timestamp     NOT NULL,
    actor       varchar(64),
    role        varchar(20),
    action      varchar(64),
    target      varchar(64),
    result      varchar(20)   NOT NULL DEFAULT 'success',
    ip          varchar(64),
    trace_id    varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_tender_audit PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_audit_result ON fe_tender_audit (del_flag, result);
CREATE INDEX IF NOT EXISTS idx_tender_audit_action ON fe_tender_audit (del_flag, action);
CREATE INDEX IF NOT EXISTS idx_tender_audit_at     ON fe_tender_audit (at);
COMMENT ON TABLE  fe_tender_audit IS '采购流程审计（06 卷 §6.10，附录 AuditEntry；成功与拦截都写）';
COMMENT ON COLUMN fe_tender_audit.at IS '操作时间 yyyy-MM-dd HH:mm:ss';
COMMENT ON COLUMN fe_tender_audit.actor IS '操作人（token 派生，不接收客户端自报）';
COMMENT ON COLUMN fe_tender_audit.result IS 'success/blocked';
COMMENT ON COLUMN fe_tender_audit.trace_id IS '链路追踪 id';

-- ---------------------------------------------------------------------------
-- 13. 门户资讯 fe_tender_news（附录 PortalNewsItem）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_news (
    id          bigint        NOT NULL,
    title       varchar(200)  NOT NULL,
    tag         varchar(20)   NOT NULL,
    publish_at  date          NOT NULL,
    summary     text,
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_tender_news PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_news_publish ON fe_tender_news (del_flag, publish_at);
COMMENT ON TABLE  fe_tender_news IS '门户资讯（06 卷 §6.8，附录 PortalNewsItem，按 publishAt 倒序）';
COMMENT ON COLUMN fe_tender_news.tag IS '资讯标签 NewsTag（政策动态/平台公告/行业观察）';

-- ---------------------------------------------------------------------------
-- 14. 制度文件 fe_tender_document（附录 PortalDocument，对外 no/name/scope/effective）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_document (
    id          bigint        NOT NULL,
    no          varchar(64)   NOT NULL,
    name        varchar(200)  NOT NULL,
    scope       varchar(200),
    effective   date,
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_tender_document PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_tender_document IS '制度文件目录（06 卷 §6.8，附录 PortalDocument）';
COMMENT ON COLUMN fe_tender_document.no IS '文件编号';
COMMENT ON COLUMN fe_tender_document.scope IS '适用范围';
COMMENT ON COLUMN fe_tender_document.effective IS '生效日期 yyyy-MM-dd';

-- ---------------------------------------------------------------------------
-- 15. 帮助中心 fe_tender_help（附录 PortalHelpItem，对外 label/desc/link）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_help (
    id          bigint        NOT NULL,
    label       varchar(100)  NOT NULL,
    description text,
    link        varchar(200),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_tender_help PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_tender_help IS '帮助中心（06 卷 §6.8，附录 PortalHelpItem；desc 列名 description 避保留字）';

-- ---------------------------------------------------------------------------
-- 16. 投诉建议 fe_tender_feedback（附录 FeedbackRecord = FeedbackInput + id/at/status/reply）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_feedback (
    id           bigint        NOT NULL,
    kind         varchar(20)   NOT NULL,
    title        varchar(100)  NOT NULL,
    content      text          NOT NULL,
    contact      varchar(100),
    project_code varchar(64),
    at           timestamp     NOT NULL,
    status       varchar(20)   NOT NULL DEFAULT 'accepted',
    reply        text,
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_tender_feedback PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_tender_feedback_status ON fe_tender_feedback (del_flag, status);
COMMENT ON TABLE  fe_tender_feedback IS '投诉建议（06 卷 §6.8，附录 FeedbackRecord）';
COMMENT ON COLUMN fe_tender_feedback.kind IS '类型 FeedbackKind（投诉/建议/咨询）';
COMMENT ON COLUMN fe_tender_feedback.status IS 'FeedbackStatus accepted/processing/replied';
COMMENT ON COLUMN fe_tender_feedback.contact IS '联系方式（可空）';
COMMENT ON COLUMN fe_tender_feedback.project_code IS '关联项目编号（可空）';

-- ---------------------------------------------------------------------------
-- 17. 门户联系信息 fe_tender_contact（附录 PortalContact，单行配置）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_tender_contact (
    id          bigint        NOT NULL,
    hotline     varchar(64),
    email       varchar(100),
    address     varchar(200),
    hours       varchar(100),
    note        varchar(500),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_tender_contact PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_tender_contact IS '门户联系信息（06 卷 §6.8，附录 PortalContact，单行；生产由后台配置）';