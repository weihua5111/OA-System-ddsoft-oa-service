-- =====================================================================
-- 伙伴关系管理系统 · 寻源域（sourcing）：询价单 / 供应商报价 / 授标份额
-- 契约：docs/partner-backend-contract/02-寻源履约与结算域.md §2.2/§2.3/§2.4
--       + appendix/A-资源字段字典.md A.19 / A.100.1
-- 真源：oa-web src/views/partner/demo/sourcing.ts（Rfq / RfqQuote / Award）
-- 依据：00-公共约定 §3（表前缀 fe_partner_）§5（JSON text、逻辑删显式 del_flag、
--       version 乐观锁、金额 numeric 万元、比率 0-1、日期/时间戳口径）
-- 数据库：PostgreSQL；幂等：CREATE TABLE / INDEX IF NOT EXISTS，无 BEGIN/COMMIT/DROP
-- 口径说明：
--   * 专项实体存「完整形状」（items/lines 等数组落 text JSON 列），通用桥接端点
--     /partner/rfq 返回简化投影，二者共用本表，避免专项页缺列。
--   * 状态/策略枚举以前端 demo 真源为准（02 卷分卷 §2.6 与 demo 不一致，按 README
--     「字段以附录 A 为准」裁决，附录由 demo 生成）：
--       rfq.status: draft/quoting/evaluating/awarded/cancelled/expired
--       rfq.strategy: single/dual/multi
--       quote.status: quoted/shortlisted/awarded/rejected/expired
--   * 单据为独立 owner 档（非伙伴子资源）：owner/dept 用于 mine/dept/all 范围收敛。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 询价单 fe_partner_rfq
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_rfq (
    id            int8         NOT NULL,
    rfq_no        varchar(40)  NOT NULL,
    title         varchar(200) NOT NULL,
    category      varchar(64)  NULL,
    items         text         NULL,
    status        varchar(20)  NOT NULL DEFAULT 'draft',
    strategy      varchar(20)  NOT NULL DEFAULT 'single',
    invited_count int4         NOT NULL DEFAULT 0,
    deadline      date         NULL,
    created_at    varchar(19)  NULL,
    buyer         varchar(64)  NULL,
    est_amount    numeric(18,2) NULL,
    owner_id      int8         NULL,
    owner_name    varchar(64)  NULL,
    dept_id       int8         NULL,
    dept_name     varchar(64)  NULL,
    del_flag      char(1)      NOT NULL DEFAULT '0',
    version       int4         NOT NULL DEFAULT 0,
    tenant_id     varchar(20)  NULL DEFAULT '000000',
    create_by     varchar(64)  NULL,
    create_time   timestamp    NULL,
    update_by     varchar(64)  NULL,
    update_time   timestamp    NULL,
    remark        varchar(500) NULL,
    CONSTRAINT pk_fe_partner_rfq PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_rfq IS '伙伴-询价单（寻源域）';
COMMENT ON COLUMN fe_partner_rfq.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_rfq.rfq_no IS '询价单号 RFQ-{yyyyMMdd}-{seq}，租户内唯一';
COMMENT ON COLUMN fe_partner_rfq.title IS '询价标题';
COMMENT ON COLUMN fe_partner_rfq.category IS '品类';
COMMENT ON COLUMN fe_partner_rfq.items IS '询价明细 JSON 数组 [{id,product,sku,qty,unit,targetPrice}]，targetPrice 元/件';
COMMENT ON COLUMN fe_partner_rfq.status IS '状态：draft/quoting/evaluating/awarded/cancelled/expired';
COMMENT ON COLUMN fe_partner_rfq.strategy IS '寻源策略：single/dual/multi';
COMMENT ON COLUMN fe_partner_rfq.invited_count IS '已邀请供应商数';
COMMENT ON COLUMN fe_partner_rfq.deadline IS '报价截止日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_rfq.created_at IS '创建时间 yyyy-MM-dd HH:mm:ss';
COMMENT ON COLUMN fe_partner_rfq.buyer IS '采购员姓名';
COMMENT ON COLUMN fe_partner_rfq.est_amount IS '预估金额（万元）= Σ(qty*targetPrice)/10000';
COMMENT ON COLUMN fe_partner_rfq.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_rfq.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_rfq.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_rfq.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_rfq.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_rfq.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_rfq.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_rfq.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_rfq.create_time IS '创建时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_rfq.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_rfq.update_time IS '更新时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_rfq.remark IS '备注（取消原因会追加于此）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_rfq_no
    ON fe_partner_rfq (rfq_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_owner
    ON fe_partner_rfq (owner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_dept
    ON fe_partner_rfq (dept_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_status
    ON fe_partner_rfq (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_deadline
    ON fe_partner_rfq (deadline) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 2. 供应商报价 fe_partner_rfq_quote
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_rfq_quote (
    id           int8         NOT NULL,
    rfq_id       int8         NOT NULL,
    partner_id   int8         NOT NULL,
    quoted_at    varchar(19)  NULL,
    lines        text         NULL,
    tax_rate     numeric(6,4) NULL,
    lead_days    int4         NULL,
    payment_term varchar(64)  NULL,
    valid_until  date         NULL,
    status       varchar(20)  NOT NULL DEFAULT 'quoted',
    score        numeric(6,2) NULL,
    note         varchar(500) NULL,
    owner_id     int8         NULL,
    owner_name   varchar(64)  NULL,
    dept_id      int8         NULL,
    dept_name    varchar(64)  NULL,
    del_flag     char(1)      NOT NULL DEFAULT '0',
    version      int4         NOT NULL DEFAULT 0,
    tenant_id    varchar(20)  NULL DEFAULT '000000',
    create_by    varchar(64)  NULL,
    create_time  timestamp    NULL,
    update_by    varchar(64)  NULL,
    update_time  timestamp    NULL,
    remark       varchar(500) NULL,
    CONSTRAINT pk_fe_partner_rfq_quote PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_rfq_quote IS '伙伴-询价报价（寻源域）';
COMMENT ON COLUMN fe_partner_rfq_quote.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_rfq_quote.rfq_id IS '所属询价单 fe_partner_rfq.id';
COMMENT ON COLUMN fe_partner_rfq_quote.partner_id IS '报价供应商 fe_partner.id';
COMMENT ON COLUMN fe_partner_rfq_quote.quoted_at IS '报价时间 yyyy-MM-dd HH:mm:ss';
COMMENT ON COLUMN fe_partner_rfq_quote.lines IS '报价行 JSON 数组 [{itemId,price}]，price 元/件';
COMMENT ON COLUMN fe_partner_rfq_quote.tax_rate IS '税率（0-1 小数）';
COMMENT ON COLUMN fe_partner_rfq_quote.lead_days IS '交期（天）';
COMMENT ON COLUMN fe_partner_rfq_quote.payment_term IS '付款条件（预付/月结30/月结60/货到付款…）';
COMMENT ON COLUMN fe_partner_rfq_quote.valid_until IS '报价有效期 yyyy-MM-dd（默认报价日 +30 天）';
COMMENT ON COLUMN fe_partner_rfq_quote.status IS '状态：quoted/shortlisted/awarded/rejected/expired';
COMMENT ON COLUMN fe_partner_rfq_quote.score IS '综合评分 0-100（价格0.6+交期0.25+账期0.15）';
COMMENT ON COLUMN fe_partner_rfq_quote.note IS '报价备注';
COMMENT ON COLUMN fe_partner_rfq_quote.owner_id IS '单据归属人 sys_user.user_id';
COMMENT ON COLUMN fe_partner_rfq_quote.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_rfq_quote.dept_id IS '归属部门 sys_dept.dept_id';
COMMENT ON COLUMN fe_partner_rfq_quote.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_rfq_quote.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_rfq_quote.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_rfq_quote.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_rfq_quote.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_rfq_quote.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_rfq_quote.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_rfq_quote.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_rfq_quote.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_quote_rfq
    ON fe_partner_rfq_quote (rfq_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_quote_partner
    ON fe_partner_rfq_quote (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rfq_quote_status
    ON fe_partner_rfq_quote (status) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 3. 授标份额 fe_partner_award
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_award (
    id          int8          NOT NULL,
    rfq_id      int8          NOT NULL,
    partner_id  int8          NOT NULL,
    share       numeric(6,4)  NOT NULL,
    amount      numeric(18,2) NULL,
    reason      varchar(500)  NULL,
    awarded_by  varchar(64)   NULL,
    awarded_at  varchar(19)   NULL,
    owner_id    int8          NULL,
    owner_name  varchar(64)   NULL,
    dept_id     int8          NULL,
    dept_name   varchar(64)   NULL,
    del_flag    char(1)       NOT NULL DEFAULT '0',
    version     int4          NOT NULL DEFAULT 0,
    tenant_id   varchar(20)   NULL DEFAULT '000000',
    create_by   varchar(64)   NULL,
    create_time timestamp     NULL,
    update_by   varchar(64)   NULL,
    update_time timestamp     NULL,
    remark      varchar(500)  NULL,
    CONSTRAINT pk_fe_partner_award PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_award IS '伙伴-授标份额（寻源域，份额合计=1）';
COMMENT ON COLUMN fe_partner_award.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_award.rfq_id IS '所属询价单 fe_partner_rfq.id';
COMMENT ON COLUMN fe_partner_award.partner_id IS '中标供应商 fe_partner.id';
COMMENT ON COLUMN fe_partner_award.share IS '授标份额（0-1 小数，同一询价单合计=1）';
COMMENT ON COLUMN fe_partner_award.amount IS '份额对应金额（万元）= 该供应商报价总额 × share';
COMMENT ON COLUMN fe_partner_award.reason IS '定标理由（每条必填）';
COMMENT ON COLUMN fe_partner_award.awarded_by IS '定标人姓名';
COMMENT ON COLUMN fe_partner_award.awarded_at IS '定标时间 yyyy-MM-dd HH:mm:ss';
COMMENT ON COLUMN fe_partner_award.owner_id IS '单据归属人 sys_user.user_id';
COMMENT ON COLUMN fe_partner_award.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_award.dept_id IS '归属部门 sys_dept.dept_id';
COMMENT ON COLUMN fe_partner_award.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_award.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_award.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_award.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_award.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_award.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_award.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_award.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_award.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_award_rfq
    ON fe_partner_award (rfq_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_award_partner
    ON fe_partner_award (partner_id) WHERE del_flag = '0';