-- ============================================================================
-- V20261026_01 CRM 客户关系管理中台 schema（20261026-chenweihua）
--
-- 依据原型：D:\dev\oa-web\TEM013 - AxureUX客户关系管理系统中台原型模板 v1.1(AxureShop) 2
-- 依据文档：docs/20261026-CMR模块-前后端对接契约.md（唯一契约基准）
-- 目标库  ：PostgreSQL 18.6 @ localhost:5432 / db=postgres
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，
--         在已执行过的库上重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN。
--
-- 🔴 统一约定（与 fe_okr_* 一致，规范 §1.3）：
--   1. 主键统一 bigint，由应用层雪花算法生成（@TableId(type = IdType.ASSIGN_ID)），不建 identity
--   2. 审计四字段 create_by/create_time/update_by/update_time，由 MyBatis-Plus 自动填充
--   3. del_flag char(1)：'0' 未删 / '1' 已删
--   4. tenant_id varchar(20) DEFAULT '000000'，多租户隔离列，NOT NULL
--   5. version int 乐观锁
--   6. 金额一律 numeric(18,2)，禁止 float/double
--   7. 名单/标签类结构化字段用 jsonb（team/products/attachments/form_data…），
--      不另建关联表：这些字段随主记录整体读写，不存在独立生命周期
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、客户主数据域
-- ----------------------------------------------------------------------------

-- 客户：CRM 的核心主体。is_public 区分「我的客户 / 公海客户」，
-- is_key 区分重点客户，protect_flag 为客户保护（保护期内禁止转移与删除）。
CREATE TABLE IF NOT EXISTS fe_crm_customer (
    id                  bigint        NOT NULL,
    customer_no         varchar(64)   NOT NULL,
    customer_name       varchar(200)  NOT NULL,
    customer_type       varchar(32)   NOT NULL DEFAULT 'enterprise',
    source              varchar(32),
    level               integer       NOT NULL DEFAULT 3,
    status              varchar(32)   NOT NULL DEFAULT 'potential',
    industry            varchar(64),
    scale               varchar(32),
    province            varchar(64),
    city                varchar(64),
    district            varchar(64),
    address             varchar(255),
    website             varchar(255),
    legal_person        varchar(64),
    register_capital    numeric(18,2),
    establish_date      date,
    tax_no              varchar(64),
    bank_name           varchar(128),
    bank_account        varchar(64),
    owner_id            bigint        NOT NULL,
    owner_name          varchar(64),
    dept_id             bigint,
    dept_name           varchar(64),
    team                jsonb         NOT NULL DEFAULT '[]'::jsonb,
    is_public           char(1)       NOT NULL DEFAULT '0',
    is_key              char(1)       NOT NULL DEFAULT '0',
    protect_flag        char(1)       NOT NULL DEFAULT '0',
    protect_expire_date date,
    followup_count      integer       NOT NULL DEFAULT 0,
    deal_count          integer       NOT NULL DEFAULT 0,
    total_amount        numeric(18,2) NOT NULL DEFAULT 0,
    last_followup_time  timestamp,
    next_followup_time  timestamp,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_customer PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_customer IS 'CRM 客户';
COMMENT ON COLUMN fe_crm_customer.customer_type IS 'enterprise 企业 / individual 个人';
COMMENT ON COLUMN fe_crm_customer.source IS '客户来源：visit 拜访 / phone 电话 / online 线上 / referral 转介绍 / exhibition 展会 / other 其它';
COMMENT ON COLUMN fe_crm_customer.level IS '客户星级 1~5';
COMMENT ON COLUMN fe_crm_customer.status IS 'potential 潜在 / following 跟进中 / active 成交 / lost 流失';
COMMENT ON COLUMN fe_crm_customer.team IS '协作人列表 [{userId, name}]';
COMMENT ON COLUMN fe_crm_customer.is_public IS '1 公海客户（owner_id 无意义）';
COMMENT ON COLUMN fe_crm_customer.is_key IS '1 重点客户';
COMMENT ON COLUMN fe_crm_customer.protect_flag IS '1 客户保护中，保护期内禁止转移/删除';

CREATE INDEX IF NOT EXISTS idx_crm_customer_owner   ON fe_crm_customer (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_customer_dept    ON fe_crm_customer (dept_id);
CREATE INDEX IF NOT EXISTS idx_crm_customer_status  ON fe_crm_customer (status);
CREATE INDEX IF NOT EXISTS idx_crm_customer_public  ON fe_crm_customer (is_public);
CREATE INDEX IF NOT EXISTS idx_crm_customer_name    ON fe_crm_customer (customer_name);
CREATE INDEX IF NOT EXISTS idx_crm_customer_no      ON fe_crm_customer (customer_no);
CREATE INDEX IF NOT EXISTS idx_crm_customer_next    ON fe_crm_customer (next_followup_time);

-- 销售线索：转客户前的不完整主体，converted_customer_id 指向转化的客户。
CREATE TABLE IF NOT EXISTS fe_crm_lead (
    id                  bigint        NOT NULL,
    lead_no             varchar(64)   NOT NULL,
    lead_name           varchar(200)  NOT NULL,
    customer_name       varchar(200),
    source              varchar(32),
    status              varchar(32)   NOT NULL DEFAULT 'new',
    level               integer       NOT NULL DEFAULT 3,
    contact_name        varchar(64),
    contact_phone       varchar(32),
    contact_email       varchar(128),
    industry            varchar(64),
    city                varchar(64),
    owner_id            bigint        NOT NULL,
    owner_name          varchar(64),
    dept_id             bigint,
    is_public           char(1)       NOT NULL DEFAULT '0',
    converted_customer_id bigint,
    convert_time        timestamp,
    followup_count      integer       NOT NULL DEFAULT 0,
    last_followup_time  timestamp,
    next_followup_time  timestamp,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_lead PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_lead IS 'CRM 销售线索';
COMMENT ON COLUMN fe_crm_lead.status IS 'new 新线索 / following 跟进中 / converted 已转客户 / invalid 无效';
COMMENT ON COLUMN fe_crm_lead.is_public IS '1 公共线索';

CREATE INDEX IF NOT EXISTS idx_crm_lead_owner   ON fe_crm_lead (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_lead_dept    ON fe_crm_lead (dept_id);
CREATE INDEX IF NOT EXISTS idx_crm_lead_status  ON fe_crm_lead (status);
CREATE INDEX IF NOT EXISTS idx_crm_lead_public  ON fe_crm_lead (is_public);
CREATE INDEX IF NOT EXISTS idx_crm_lead_name    ON fe_crm_lead (lead_name);

-- 联系人：归属于客户的自然人，可有多个联系人记录。
CREATE TABLE IF NOT EXISTS fe_crm_contact (
    id                  bigint        NOT NULL,
    contact_no          varchar(64),
    contact_name        varchar(64)   NOT NULL,
    gender              varchar(16),
    birthday            date,
    position            varchar(64),
    phone               varchar(32),
    wechat              varchar(64),
    email               varchar(128),
    customer_id         bigint,
    customer_name       varchar(200),
    is_key              char(1)       NOT NULL DEFAULT '0',
    owner_id            bigint,
    owner_name          varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_contact PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_contact IS 'CRM 联系人';
COMMENT ON COLUMN fe_crm_contact.is_key IS '1 关键联系人';

CREATE INDEX IF NOT EXISTS idx_crm_contact_customer ON fe_crm_contact (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_contact_owner    ON fe_crm_contact (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_contact_name     ON fe_crm_contact (contact_name);

-- 跟进记录：四类业务对象（线索/客户/商机/订单）共用一张表，用 biz_type + biz_id 区分。
CREATE TABLE IF NOT EXISTS fe_crm_followup (
    id                  bigint        NOT NULL,
    biz_type            varchar(32)   NOT NULL,
    biz_id              bigint        NOT NULL,
    biz_name            varchar(200),
    follow_type         varchar(32)   NOT NULL DEFAULT 'phone',
    content             text          NOT NULL,
    follow_time         timestamp     NOT NULL,
    next_followup_time  timestamp,
    next_content        varchar(1000),
    attachments         jsonb         NOT NULL DEFAULT '[]'::jsonb,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_followup PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_followup IS 'CRM 跟进记录';
COMMENT ON COLUMN fe_crm_followup.biz_type IS 'lead 线索 / customer 客户 / opportunity 商机 / order 订单';
COMMENT ON COLUMN fe_crm_followup.follow_type IS 'visit 到访 / phone 电话 / wechat 微信 / sms 短信 / email 邮件 / qq QQ / other 其它';
COMMENT ON COLUMN fe_crm_followup.attachments IS '附件列表 [{id, name, url}]';

CREATE INDEX IF NOT EXISTS idx_crm_followup_biz   ON fe_crm_followup (biz_type, biz_id);
CREATE INDEX IF NOT EXISTS idx_crm_followup_time  ON fe_crm_followup (follow_time);
CREATE INDEX IF NOT EXISTS idx_crm_followup_creator ON fe_crm_followup (creator_id);


-- ----------------------------------------------------------------------------
-- 二、商机与订单域
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_crm_opportunity (
    id                    bigint        NOT NULL,
    opp_no                varchar(64)   NOT NULL,
    opp_name              varchar(200)  NOT NULL,
    customer_id           bigint        NOT NULL,
    customer_name         varchar(200),
    contact_id            bigint,
    contact_name          varchar(64),
    amount                numeric(18,2) NOT NULL DEFAULT 0,
    stage                 varchar(32)   NOT NULL DEFAULT 'initial',
    probability           integer       NOT NULL DEFAULT 0,
    status                varchar(32)   NOT NULL DEFAULT 'open',
    products              jsonb         NOT NULL DEFAULT '[]'::jsonb,
    expected_close_date   date,
    actual_close_date     date,
    loss_reason           varchar(255),
    owner_id              bigint        NOT NULL,
    owner_name            varchar(64),
    dept_id               bigint,
    team                  jsonb         NOT NULL DEFAULT '[]'::jsonb,
    remark                varchar(1000),
    del_flag              char(1)       NOT NULL DEFAULT '0',
    tenant_id             varchar(20)   NOT NULL DEFAULT '000000',
    version               integer       NOT NULL DEFAULT 0,
    create_by             bigint,
    create_time           timestamp,
    update_by             bigint,
    update_time           timestamp,
    CONSTRAINT pk_fe_crm_opportunity PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_opportunity IS 'CRM 商机';
COMMENT ON COLUMN fe_crm_opportunity.stage IS '销售阶段：initial 初步接洽 / need 需求确认 / quote 报价中 / negotiate 谈判中 / won 赢单 / lost 输单';
COMMENT ON COLUMN fe_crm_opportunity.status IS 'open 进行中 / won 赢单 / lost 输单';
COMMENT ON COLUMN fe_crm_opportunity.probability IS '赢率百分比 0~100';
COMMENT ON COLUMN fe_crm_opportunity.products IS '产品报价 [{productId, productName, price, quantity, amount}]';

CREATE INDEX IF NOT EXISTS idx_crm_opp_owner    ON fe_crm_opportunity (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_opp_dept     ON fe_crm_opportunity (dept_id);
CREATE INDEX IF NOT EXISTS idx_crm_opp_customer ON fe_crm_opportunity (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_opp_stage    ON fe_crm_opportunity (stage);
CREATE INDEX IF NOT EXISTS idx_crm_opp_status   ON fe_crm_opportunity (status);

CREATE TABLE IF NOT EXISTS fe_crm_order (
    id                  bigint        NOT NULL,
    order_no            varchar(64)   NOT NULL,
    order_name          varchar(200)  NOT NULL,
    customer_id         bigint        NOT NULL,
    customer_name       varchar(200),
    opportunity_id      bigint,
    opportunity_name    varchar(200),
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    products            jsonb         NOT NULL DEFAULT '[]'::jsonb,
    order_status        varchar(32)   NOT NULL DEFAULT 'unsubmitted',
    pay_status          varchar(32)   NOT NULL DEFAULT 'unpaid',
    delivery_status     varchar(32)   NOT NULL DEFAULT 'undelivered',
    order_date          date          NOT NULL,
    delivery_date       date,
    owner_id            bigint        NOT NULL,
    owner_name          varchar(64),
    dept_id             bigint,
    team                jsonb         NOT NULL DEFAULT '[]'::jsonb,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_order PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_order IS 'CRM 订单';
COMMENT ON COLUMN fe_crm_order.order_status IS 'unsubmitted 未提交 / approving 审批中 / approved 已通过 / revoked 已撤销 / rejected 被否决 / returned 被驳回';
COMMENT ON COLUMN fe_crm_order.pay_status IS 'unpaid 未付款 / partial 部分付款 / paid 已付款';
COMMENT ON COLUMN fe_crm_order.delivery_status IS 'undelivered 未交付 / delivering 交付中 / delivered 已交付';

CREATE INDEX IF NOT EXISTS idx_crm_order_owner    ON fe_crm_order (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_order_dept     ON fe_crm_order (dept_id);
CREATE INDEX IF NOT EXISTS idx_crm_order_customer ON fe_crm_order (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_order_status   ON fe_crm_order (order_status);
CREATE INDEX IF NOT EXISTS idx_crm_order_date     ON fe_crm_order (order_date);


-- ----------------------------------------------------------------------------
-- 三、审批与财务域
-- ----------------------------------------------------------------------------

-- 审批单：订单/回款/退款/报销/请假/出差/借款/请示/拜访 共用一张表，
-- 用 biz_type 区分来源业务，避免每种单据各建一张审批表。
CREATE TABLE IF NOT EXISTS fe_crm_approval (
    id                      bigint        NOT NULL,
    serial_no              varchar(64)   NOT NULL,
    biz_type                varchar(32)   NOT NULL,
    biz_id                  bigint,
    biz_name                varchar(200),
    biz_amount              numeric(18,2),
    applicant_id            bigint        NOT NULL,
    applicant_name          varchar(64),
    dept_id                 bigint,
    status                  varchar(32)   NOT NULL DEFAULT 'approving',
    current_approver_id     bigint,
    current_approver_name   varchar(64),
    apply_time              timestamp     NOT NULL,
    approve_time            timestamp,
    approve_remark          varchar(1000),
    form_data               jsonb         NOT NULL DEFAULT '{}'::jsonb,
    del_flag                char(1)       NOT NULL DEFAULT '0',
    tenant_id               varchar(20)   NOT NULL DEFAULT '000000',
    version                 integer       NOT NULL DEFAULT 0,
    create_by               bigint,
    create_time             timestamp,
    update_by               bigint,
    update_time             timestamp,
    CONSTRAINT pk_fe_crm_approval PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_approval IS 'CRM 审批单（通用）';
COMMENT ON COLUMN fe_crm_approval.biz_type IS 'order 订单 / payment 回款 / refund 退款 / reimbursement 报销 / leave 请假 / travel 出差 / loan 借款 / request 请示 / visit 拜访';
COMMENT ON COLUMN fe_crm_approval.status IS 'approving 审批中 / approved 已通过 / rejected 被否决 / revoked 已撤销 / returned 被驳回';

CREATE INDEX IF NOT EXISTS idx_crm_approval_biz       ON fe_crm_approval (biz_type, biz_id);
CREATE INDEX IF NOT EXISTS idx_crm_approval_status    ON fe_crm_approval (status);
CREATE INDEX IF NOT EXISTS idx_crm_approval_applicant ON fe_crm_approval (applicant_id);
CREATE INDEX IF NOT EXISTS idx_crm_approval_approver  ON fe_crm_approval (current_approver_id);

CREATE TABLE IF NOT EXISTS fe_crm_payment_plan (
    id                  bigint        NOT NULL,
    plan_no             varchar(64)   NOT NULL,
    customer_id         bigint        NOT NULL,
    customer_name       varchar(200),
    order_id            bigint,
    order_no            varchar(64),
    plan_amount         numeric(18,2) NOT NULL DEFAULT 0,
    received_amount     numeric(18,2) NOT NULL DEFAULT 0,
    plan_date           date          NOT NULL,
    status              varchar(32)   NOT NULL DEFAULT 'pending',
    owner_id            bigint,
    owner_name          varchar(64),
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_payment_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_payment_plan IS 'CRM 回款计划';
COMMENT ON COLUMN fe_crm_payment_plan.status IS 'pending 待回款 / partial 部分回款 / received 已回款 / overdue 逾期';

CREATE INDEX IF NOT EXISTS idx_crm_plan_customer ON fe_crm_payment_plan (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_plan_status   ON fe_crm_payment_plan (status);
CREATE INDEX IF NOT EXISTS idx_crm_plan_date     ON fe_crm_payment_plan (plan_date);

CREATE TABLE IF NOT EXISTS fe_crm_payment (
    id                  bigint        NOT NULL,
    payment_no          varchar(64)   NOT NULL,
    customer_id         bigint,
    customer_name       varchar(200),
    order_id            bigint,
    order_no            varchar(64),
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    payment_date        date          NOT NULL,
    method              varchar(32)   NOT NULL DEFAULT 'transfer',
    status              varchar(32)   NOT NULL DEFAULT 'approving',
    approval_id         bigint,
    owner_id            bigint,
    owner_name          varchar(64),
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_payment PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_payment IS 'CRM 回款单';
COMMENT ON COLUMN fe_crm_payment.method IS 'transfer 转账 / cash 现金 / check 支票 / other 其它';
COMMENT ON COLUMN fe_crm_payment.status IS 'approving 审批中 / approved 已通过 / rejected 被否决 / revoked 已撤销 / returned 被驳回';

CREATE INDEX IF NOT EXISTS idx_crm_payment_customer ON fe_crm_payment (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_payment_status   ON fe_crm_payment (status);
CREATE INDEX IF NOT EXISTS idx_crm_payment_date     ON fe_crm_payment (payment_date);

CREATE TABLE IF NOT EXISTS fe_crm_refund (
    id                  bigint        NOT NULL,
    refund_no           varchar(64)   NOT NULL,
    customer_id         bigint,
    customer_name       varchar(200),
    order_id            bigint,
    order_no            varchar(64),
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    refund_date         date          NOT NULL,
    reason              varchar(1000),
    status              varchar(32)   NOT NULL DEFAULT 'approving',
    approval_id         bigint,
    owner_id            bigint,
    owner_name          varchar(64),
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_refund PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_refund IS 'CRM 退款单';
COMMENT ON COLUMN fe_crm_refund.status IS 'approving 审批中 / approved 已通过 / rejected 被否决 / revoked 已撤销 / returned 被驳回';

CREATE INDEX IF NOT EXISTS idx_crm_refund_customer ON fe_crm_refund (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_refund_status   ON fe_crm_refund (status);

CREATE TABLE IF NOT EXISTS fe_crm_invoice (
    id                  bigint        NOT NULL,
    invoice_no          varchar(64)   NOT NULL,
    invoice_code        varchar(64),
    customer_id         bigint,
    customer_name       varchar(200),
    order_id            bigint,
    order_no            varchar(64),
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    tax_amount          numeric(18,2) NOT NULL DEFAULT 0,
    invoice_type        varchar(32)   NOT NULL DEFAULT 'special',
    invoice_date        date          NOT NULL,
    status              varchar(32)   NOT NULL DEFAULT 'issued',
    owner_id            bigint,
    owner_name          varchar(64),
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_invoice PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_invoice IS 'CRM 发票';
COMMENT ON COLUMN fe_crm_invoice.invoice_type IS 'special 专用发票 / normal 普通发票 / electronic 电子发票';
COMMENT ON COLUMN fe_crm_invoice.status IS 'issued 已开具 / voided 已作废';

CREATE INDEX IF NOT EXISTS idx_crm_invoice_customer ON fe_crm_invoice (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_invoice_date     ON fe_crm_invoice (invoice_date);

CREATE TABLE IF NOT EXISTS fe_crm_expense (
    id                  bigint        NOT NULL,
    expense_no          varchar(64)   NOT NULL,
    customer_id         bigint,
    customer_name       varchar(200),
    opportunity_id      bigint,
    opportunity_name    varchar(200),
    order_id            bigint,
    expense_type        varchar(32)   NOT NULL DEFAULT 'other',
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    expense_date        date          NOT NULL,
    status              varchar(32)   NOT NULL DEFAULT 'unreimbursed',
    reimbursement_id    bigint,
    owner_id            bigint,
    owner_name          varchar(64),
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_expense PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_expense IS 'CRM 费用';
COMMENT ON COLUMN fe_crm_expense.expense_type IS 'travel 差旅 / entertain 招待 / transport 交通 / gift 礼品 / other 其它';
COMMENT ON COLUMN fe_crm_expense.status IS 'unreimbursed 未报销 / reimbursed 已报销';

CREATE INDEX IF NOT EXISTS idx_crm_expense_customer ON fe_crm_expense (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_expense_status   ON fe_crm_expense (status);
CREATE INDEX IF NOT EXISTS idx_crm_expense_owner    ON fe_crm_expense (owner_id);

CREATE TABLE IF NOT EXISTS fe_crm_reimbursement (
    id                  bigint        NOT NULL,
    reimbursement_no    varchar(64)   NOT NULL,
    applicant_id        bigint        NOT NULL,
    applicant_name      varchar(64),
    dept_id             bigint,
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    status              varchar(32)   NOT NULL DEFAULT 'approving',
    apply_time          timestamp     NOT NULL,
    approve_time        timestamp,
    approval_id         bigint,
    expense_ids         jsonb         NOT NULL DEFAULT '[]'::jsonb,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_reimbursement PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_reimbursement IS 'CRM 报销单';
COMMENT ON COLUMN fe_crm_reimbursement.status IS 'approving 审批中 / approved 已通过 / rejected 被否决 / revoked 已撤销 / returned 被驳回';
COMMENT ON COLUMN fe_crm_reimbursement.expense_ids IS '关联费用 id 列表';

CREATE INDEX IF NOT EXISTS idx_crm_reimb_applicant ON fe_crm_reimbursement (applicant_id);
CREATE INDEX IF NOT EXISTS idx_crm_reimb_status    ON fe_crm_reimbursement (status);


-- ----------------------------------------------------------------------------
-- 四、工单与办公域
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_crm_work_order (
    id                  bigint        NOT NULL,
    order_no            varchar(64)   NOT NULL,
    title               varchar(200)  NOT NULL,
    order_type          varchar(32)   NOT NULL DEFAULT 'normal',
    customer_id         bigint,
    customer_name       varchar(200),
    contact_id          bigint,
    contact_name        varchar(64),
    status              varchar(32)   NOT NULL DEFAULT 'pending',
    priority            varchar(16)   NOT NULL DEFAULT 'normal',
    content             text,
    process_result      text,
    handler_id          bigint,
    handler_name        varchar(64),
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    finish_time         timestamp,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_work_order PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_work_order IS 'CRM 工单';
COMMENT ON COLUMN fe_crm_work_order.order_type IS 'normal 普通工单 / after_sale 售后工单 / repair 维修工单';
COMMENT ON COLUMN fe_crm_work_order.status IS 'pending 待处理 / returned 被退回 / finished 已完结';
COMMENT ON COLUMN fe_crm_work_order.priority IS 'low 低 / normal 普通 / high 高 / urgent 紧急';

CREATE INDEX IF NOT EXISTS idx_crm_wo_status   ON fe_crm_work_order (status);
CREATE INDEX IF NOT EXISTS idx_crm_wo_handler  ON fe_crm_work_order (handler_id);
CREATE INDEX IF NOT EXISTS idx_crm_wo_creator  ON fe_crm_work_order (creator_id);
CREATE INDEX IF NOT EXISTS idx_crm_wo_customer ON fe_crm_work_order (customer_id);

CREATE TABLE IF NOT EXISTS fe_crm_task (
    id                  bigint        NOT NULL,
    task_no             varchar(64)   NOT NULL,
    title               varchar(200)  NOT NULL,
    task_type           varchar(32)   NOT NULL DEFAULT 'normal',
    biz_type            varchar(32),
    biz_id              bigint,
    biz_name            varchar(200),
    status              varchar(32)   NOT NULL DEFAULT 'not_started',
    start_time          timestamp,
    deadline            timestamp,
    finish_time         timestamp,
    content             text,
    result              text,
    creator_id          bigint,
    creator_name        varchar(64),
    owner_id            bigint,
    owner_name          varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_task PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_task IS 'CRM 任务';
COMMENT ON COLUMN fe_crm_task.task_type IS 'normal 普通任务 / followup 跟进任务';
COMMENT ON COLUMN fe_crm_task.status IS 'not_started 未开始 / doing 进行中 / cancelled 已取消 / timeout 已超时 / finished 已完成 / unfinished 未完成';

CREATE INDEX IF NOT EXISTS idx_crm_task_owner   ON fe_crm_task (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_task_creator ON fe_crm_task (creator_id);
CREATE INDEX IF NOT EXISTS idx_crm_task_status  ON fe_crm_task (status);
CREATE INDEX IF NOT EXISTS idx_crm_task_deadline ON fe_crm_task (deadline);

CREATE TABLE IF NOT EXISTS fe_crm_schedule (
    id                  bigint        NOT NULL,
    title               varchar(200)  NOT NULL,
    schedule_type       varchar(32),
    start_time          timestamp     NOT NULL,
    end_time            timestamp,
    status              varchar(32)   NOT NULL DEFAULT 'not_started',
    location            varchar(255),
    content             text,
    remind_type         varchar(32),
    creator_id          bigint,
    creator_name        varchar(64),
    owner_id            bigint,
    owner_name          varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_schedule PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_schedule IS 'CRM 日程';
COMMENT ON COLUMN fe_crm_schedule.status IS 'not_started 未开始 / doing 执行中 / timeout 已超时 / finished 已结束 / cancelled 已取消';

CREATE INDEX IF NOT EXISTS idx_crm_schedule_owner ON fe_crm_schedule (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_schedule_start ON fe_crm_schedule (start_time);
CREATE INDEX IF NOT EXISTS idx_crm_schedule_status ON fe_crm_schedule (status);

CREATE TABLE IF NOT EXISTS fe_crm_work_report (
    id                  bigint        NOT NULL,
    report_no           varchar(64),
    report_type         varchar(32)   NOT NULL DEFAULT 'daily',
    title               varchar(200)  NOT NULL,
    content             text,
    work_summary        text,
    work_plan           text,
    submitter_id        bigint        NOT NULL,
    submitter_name      varchar(64),
    dept_id             bigint,
    submit_time         timestamp,
    period_start        date,
    period_end          date,
    status              varchar(32)   NOT NULL DEFAULT 'submitted',
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_work_report PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_work_report IS 'CRM 工作报告';
COMMENT ON COLUMN fe_crm_work_report.report_type IS 'daily 日报 / weekly 周报 / monthly 月报';

CREATE INDEX IF NOT EXISTS idx_crm_report_submitter ON fe_crm_work_report (submitter_id);
CREATE INDEX IF NOT EXISTS idx_crm_report_dept      ON fe_crm_work_report (dept_id);
CREATE INDEX IF NOT EXISTS idx_crm_report_time      ON fe_crm_work_report (submit_time);


-- ----------------------------------------------------------------------------
-- 五、营销域
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_crm_target (
    id                  bigint        NOT NULL,
    target_no           varchar(64),
    target_name         varchar(200)  NOT NULL,
    scope               varchar(32)   NOT NULL DEFAULT 'member',
    metric              varchar(32)   NOT NULL DEFAULT 'amount',
    target_amount       numeric(18,2) NOT NULL DEFAULT 0,
    target_count        integer       NOT NULL DEFAULT 0,
    achieved_amount     numeric(18,2) NOT NULL DEFAULT 0,
    achieved_count      integer       NOT NULL DEFAULT 0,
    period              varchar(32)   NOT NULL DEFAULT 'month',
    year                integer       NOT NULL DEFAULT 0,
    month               integer       NOT NULL DEFAULT 0,
    quarter             integer       NOT NULL DEFAULT 0,
    owner_id            bigint        NOT NULL,
    owner_name          varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_target PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_target IS 'CRM 业绩目标';
COMMENT ON COLUMN fe_crm_target.scope IS 'member 成员目标 / dept 部门目标 / company 公司目标';
COMMENT ON COLUMN fe_crm_target.metric IS 'amount 成交金额 / customer 新增客户 / opportunity 新增商机 / followup 跟进次数';
COMMENT ON COLUMN fe_crm_target.period IS 'month 月 / quarter 季 / year 年';

CREATE INDEX IF NOT EXISTS idx_crm_target_owner ON fe_crm_target (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_target_dept  ON fe_crm_target (dept_id);
CREATE INDEX IF NOT EXISTS idx_crm_target_scope ON fe_crm_target (scope);

CREATE TABLE IF NOT EXISTS fe_crm_campaign (
    id                  bigint        NOT NULL,
    campaign_no         varchar(64),
    campaign_name       varchar(200)  NOT NULL,
    campaign_type       varchar(32),
    start_time          timestamp,
    end_time            timestamp,
    status              varchar(32)   NOT NULL DEFAULT 'not_started',
    budget              numeric(18,2) NOT NULL DEFAULT 0,
    actual_cost         numeric(18,2) NOT NULL DEFAULT 0,
    target_count        integer       NOT NULL DEFAULT 0,
    actual_count        integer       NOT NULL DEFAULT 0,
    content             text,
    summary             text,
    owner_id            bigint        NOT NULL,
    owner_name          varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_campaign PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_campaign IS 'CRM 营销活动';
COMMENT ON COLUMN fe_crm_campaign.status IS 'not_started 未开始 / doing 进行中 / finished 已结束 / locked 已锁定 / void 已作废';

CREATE INDEX IF NOT EXISTS idx_crm_campaign_status ON fe_crm_campaign (status);
CREATE INDEX IF NOT EXISTS idx_crm_campaign_owner  ON fe_crm_campaign (owner_id);

CREATE TABLE IF NOT EXISTS fe_crm_competitor (
    id                  bigint        NOT NULL,
    competitor_no       varchar(64),
    competitor_name     varchar(200)  NOT NULL,
    website             varchar(255),
    industry            varchar(64),
    scale               varchar(32),
    province            varchar(64),
    city                varchar(64),
    company_intro       text,
    advantage           text,
    disadvantage        text,
    strategy            text,
    owner_id            bigint,
    owner_name          varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_competitor PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_competitor IS 'CRM 竞争对手';

CREATE INDEX IF NOT EXISTS idx_crm_competitor_name ON fe_crm_competitor (competitor_name);

CREATE TABLE IF NOT EXISTS fe_crm_customer_care (
    id                  bigint        NOT NULL,
    customer_id         bigint        NOT NULL,
    customer_name       varchar(200),
    contact_id          bigint,
    contact_name        varchar(64),
    birthday            date,
    care_type           varchar(32)   NOT NULL DEFAULT 'birthday',
    status              varchar(32)   NOT NULL DEFAULT 'unhandled',
    handle_time         timestamp,
    handle_user_id      bigint,
    handle_user_name    varchar(64),
    wish_content        varchar(1000),
    send_channel        varchar(32),
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_customer_care PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_customer_care IS 'CRM 客户关怀（生日/节日提醒）';
COMMENT ON COLUMN fe_crm_customer_care.care_type IS 'birthday 生日 / holiday 节假日';
COMMENT ON COLUMN fe_crm_customer_care.status IS 'unhandled 未处理 / handled 已处理 / ignored 已忽略 / expired 已过期';

CREATE INDEX IF NOT EXISTS idx_crm_care_customer ON fe_crm_customer_care (customer_id);
CREATE INDEX IF NOT EXISTS idx_crm_care_status   ON fe_crm_customer_care (status);
CREATE INDEX IF NOT EXISTS idx_crm_care_birthday ON fe_crm_customer_care (birthday);

CREATE TABLE IF NOT EXISTS fe_crm_sms_task (
    id                  bigint        NOT NULL,
    task_no             varchar(64),
    task_name           varchar(200)  NOT NULL,
    content             text          NOT NULL,
    target_type         varchar(32),
    target_ids          jsonb         NOT NULL DEFAULT '[]'::jsonb,
    target_count        integer       NOT NULL DEFAULT 0,
    status              varchar(32)   NOT NULL DEFAULT 'draft',
    audit_user_id       bigint,
    audit_user_name     varchar(64),
    audit_time          timestamp,
    audit_remark        varchar(500),
    send_time           timestamp,
    sent_count          integer       NOT NULL DEFAULT 0,
    arrive_count        integer       NOT NULL DEFAULT 0,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_sms_task PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_sms_task IS 'CRM 短信群发';
COMMENT ON COLUMN fe_crm_sms_task.status IS 'draft 未提交 / pending_audit 待审核 / audit_failed 未通过 / pending_send 待发送 / sent 已发送';

CREATE INDEX IF NOT EXISTS idx_crm_sms_task_status ON fe_crm_sms_task (status);
CREATE INDEX IF NOT EXISTS idx_crm_sms_task_creator ON fe_crm_sms_task (creator_id);

CREATE TABLE IF NOT EXISTS fe_crm_email_task (
    id                  bigint        NOT NULL,
    task_no             varchar(64),
    task_name           varchar(200)  NOT NULL,
    content             text          NOT NULL,
    target_type         varchar(32),
    target_ids          jsonb         NOT NULL DEFAULT '[]'::jsonb,
    target_count        integer       NOT NULL DEFAULT 0,
    status              varchar(32)   NOT NULL DEFAULT 'draft',
    audit_user_id       bigint,
    audit_user_name     varchar(64),
    audit_time          timestamp,
    audit_remark        varchar(500),
    send_time           timestamp,
    sent_count          integer       NOT NULL DEFAULT 0,
    arrive_count        integer       NOT NULL DEFAULT 0,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_email_task PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_email_task IS 'CRM 邮件群发';
COMMENT ON COLUMN fe_crm_email_task.status IS 'draft 未提交 / pending_audit 待审核 / audit_failed 未通过 / pending_send 待发送 / sent 已发送';

CREATE INDEX IF NOT EXISTS idx_crm_email_task_status ON fe_crm_email_task (status);
CREATE INDEX IF NOT EXISTS idx_crm_email_task_creator ON fe_crm_email_task (creator_id);


-- ----------------------------------------------------------------------------
-- 六、记录域
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_crm_call_record (
    id                  bigint        NOT NULL,
    call_no             varchar(64),
    biz_type            varchar(32),
    biz_id              bigint,
    biz_name            varchar(200),
    caller_id           bigint,
    caller_name         varchar(64),
    callee_phone        varchar(32),
    direction           varchar(16)   NOT NULL DEFAULT 'out',
    duration            integer       NOT NULL DEFAULT 0,
    status              varchar(16)   NOT NULL DEFAULT 'connected',
    record_url          varchar(255),
    call_time           timestamp     NOT NULL,
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_call_record PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_call_record IS 'CRM 通话记录';
COMMENT ON COLUMN fe_crm_call_record.direction IS 'in 呼入 / out 呼出';
COMMENT ON COLUMN fe_crm_call_record.status IS 'connected 已接通 / no_answer 未接通';

CREATE INDEX IF NOT EXISTS idx_crm_call_caller ON fe_crm_call_record (caller_id);
CREATE INDEX IF NOT EXISTS idx_crm_call_time   ON fe_crm_call_record (call_time);
CREATE INDEX IF NOT EXISTS idx_crm_call_biz    ON fe_crm_call_record (biz_type, biz_id);

CREATE TABLE IF NOT EXISTS fe_crm_sms_record (
    id                  bigint        NOT NULL,
    biz_type            varchar(32),
    biz_id              bigint,
    biz_name            varchar(200),
    receiver_phone      varchar(32),
    content             text,
    status              varchar(16)   NOT NULL DEFAULT 'sent',
    send_time           timestamp     NOT NULL,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    remark              varchar(1000),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_sms_record PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_sms_record IS 'CRM 短信记录';
COMMENT ON COLUMN fe_crm_sms_record.status IS 'sent 已发送 / failed 发送失败';

CREATE INDEX IF NOT EXISTS idx_crm_sms_rec_creator ON fe_crm_sms_record (creator_id);
CREATE INDEX IF NOT EXISTS idx_crm_sms_rec_time   ON fe_crm_sms_record (send_time);
CREATE INDEX IF NOT EXISTS idx_crm_sms_rec_biz    ON fe_crm_sms_record (biz_type, biz_id);

CREATE TABLE IF NOT EXISTS fe_crm_import_record (
    id                  bigint        NOT NULL,
    module              varchar(64)   NOT NULL,
    file_name           varchar(255),
    total_count         integer       NOT NULL DEFAULT 0,
    success_count       integer       NOT NULL DEFAULT 0,
    fail_count          integer       NOT NULL DEFAULT 0,
    status              varchar(32)   NOT NULL DEFAULT 'processing',
    error_msg           text,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    import_time         timestamp,
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_import_record PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_import_record IS 'CRM 导入记录';
COMMENT ON COLUMN fe_crm_import_record.status IS 'processing 处理中 / success 成功 / failed 失败';

CREATE INDEX IF NOT EXISTS idx_crm_import_creator ON fe_crm_import_record (creator_id);
CREATE INDEX IF NOT EXISTS idx_crm_import_module  ON fe_crm_import_record (module);

CREATE TABLE IF NOT EXISTS fe_crm_export_record (
    id                  bigint        NOT NULL,
    module              varchar(64)   NOT NULL,
    file_name           varchar(255),
    file_url            varchar(255),
    total_count         integer       NOT NULL DEFAULT 0,
    status              varchar(32)   NOT NULL DEFAULT 'processing',
    error_msg           text,
    creator_id          bigint,
    creator_name        varchar(64),
    dept_id             bigint,
    export_time         timestamp,
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_crm_export_record PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_crm_export_record IS 'CRM 导出记录';
COMMENT ON COLUMN fe_crm_export_record.status IS 'processing 处理中 / success 成功 / failed 失败';

CREATE INDEX IF NOT EXISTS idx_crm_export_creator ON fe_crm_export_record (creator_id);
CREATE INDEX IF NOT EXISTS idx_crm_export_module  ON fe_crm_export_record (module);
