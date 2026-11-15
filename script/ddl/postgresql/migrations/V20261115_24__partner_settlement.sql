-- =====================================================================
-- 伙伴关系管理系统 · 结算域（settlement）：采购订单参考 / 收货单参考 / 发票 / 付款申请
-- 契约：docs/partner-backend-contract/02-寻源履约与结算域.md §2.4
--       + appendix/A-资源字段字典.md A.100.2（专项完整形）/ A.25-A.26（通用桥接简化形）
-- 真源：oa-web src/views/partner/demo/settlement.ts
--       （Po / Receipt / Invoice / PaymentRequest；Deduction / ApprovalStep 为内嵌数组）
-- 依据：00-公共约定 §3（表前缀 fe_partner_）§5（JSON text、逻辑删显式 del_flag、
--       version 乐观锁、金额 numeric 万元、日期 yyyy-MM-dd / 时间戳 yyyy-MM-dd HH:mm:ss）
-- 数据库：PostgreSQL；幂等：CREATE TABLE / INDEX IF NOT EXISTS，无 BEGIN/COMMIT/DROP
-- 口径说明：
--   * 专项实体存「完整形状」（deductions / trail 等数组落 text JSON 列）；通用桥接端点
--     /partner/invoice、/partner/payment 返回简化投影，分别共用 fe_partner_invoice /
--     fe_partner_payment_plan，避免专项页缺列（桥接形由专项表投影，无需独立表）。
--   * 结算域 Po / Receipt 是三单匹配的参考数据（独立 owner 档），与履约域
--     fe_partner_purchase_order / fe_partner_asn 形状不同（结算 Po 仅 qty/unitPrice/taxRate），
--     故独立建 fe_partner_settlement_po / fe_partner_settlement_receipt。
--   * 状态枚举以前端 demo 真源为准（附录由 demo 生成）：
--       invoice.status: pending/matched/diff/posted/returned/paid
--       payment.status: approving/approved/paid
--       payment.method: cash/note
--       deduction.type: rebate/warranty/tax
--       diff_action: supplement/return/post；handle_action: match/supplement/return/post
--   * 发票/付款为独立 owner 档：owner/dept 用于 mine/dept/all 范围收敛；
--     付款申请的 owner/dept 随所属发票继承，保证明细与发票同范围可见。
--   * 金额万元（demo round2 保留 2 位、比对差值 round4 保留 4 位）；数量 numeric(18,2)；
--     税率 0–1 numeric(6,4)；账期天数 int4；补票挂起 boolean。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 结算采购订单参考 fe_partner_settlement_po
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_settlement_po (
    id          int8          NOT NULL,
    po_no       varchar(40)   NOT NULL,
    partner_id  int8          NOT NULL,
    item_name   varchar(200)  NULL,
    qty         numeric(18,2) NOT NULL DEFAULT 0,
    unit_price  numeric(18,4) NOT NULL DEFAULT 0,
    tax_rate    numeric(6,4)  NOT NULL DEFAULT 0,
    po_date     date          NULL,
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
    CONSTRAINT pk_fe_partner_settlement_po PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_settlement_po IS '伙伴-结算采购订单参考（结算域三单匹配基准）';
COMMENT ON COLUMN fe_partner_settlement_po.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_settlement_po.po_no IS '采购订单号，租户内唯一';
COMMENT ON COLUMN fe_partner_settlement_po.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_settlement_po.item_name IS '物料名称';
COMMENT ON COLUMN fe_partner_settlement_po.qty IS '采购数量';
COMMENT ON COLUMN fe_partner_settlement_po.unit_price IS '采购单价（万元/件）';
COMMENT ON COLUMN fe_partner_settlement_po.tax_rate IS '税率（0-1）';
COMMENT ON COLUMN fe_partner_settlement_po.po_date IS '下单日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_settlement_po.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_settlement_po.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_settlement_po.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_settlement_po.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_settlement_po.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_settlement_po.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_settlement_po.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_settlement_po.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_settlement_po.create_time IS '创建时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_settlement_po.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_settlement_po.update_time IS '更新时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_settlement_po.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_settlement_po_no
    ON fe_partner_settlement_po (po_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_settlement_po_partner
    ON fe_partner_settlement_po (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_settlement_po_owner
    ON fe_partner_settlement_po (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 2. 结算收货单参考 fe_partner_settlement_receipt
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_settlement_receipt (
    id           int8          NOT NULL,
    receipt_no   varchar(40)   NOT NULL,
    po_no        varchar(40)   NOT NULL,
    partner_id   int8          NOT NULL,
    qty          numeric(18,2) NOT NULL DEFAULT 0,
    unit_price   numeric(18,4) NOT NULL DEFAULT 0,
    receipt_date date          NULL,
    warehouse    varchar(100)  NULL,
    owner_id     int8          NULL,
    owner_name   varchar(64)   NULL,
    dept_id      int8          NULL,
    dept_name    varchar(64)   NULL,
    del_flag     char(1)       NOT NULL DEFAULT '0',
    version      int4          NOT NULL DEFAULT 0,
    tenant_id    varchar(20)   NULL DEFAULT '000000',
    create_by    varchar(64)   NULL,
    create_time  timestamp     NULL,
    update_by    varchar(64)   NULL,
    update_time  timestamp     NULL,
    remark       varchar(500)  NULL,
    CONSTRAINT pk_fe_partner_settlement_receipt PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_settlement_receipt IS '伙伴-结算收货单参考（结算域三单匹配基准）';
COMMENT ON COLUMN fe_partner_settlement_receipt.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_settlement_receipt.receipt_no IS '收货单号，租户内唯一';
COMMENT ON COLUMN fe_partner_settlement_receipt.po_no IS '所属采购订单号 fe_partner_settlement_po.po_no';
COMMENT ON COLUMN fe_partner_settlement_receipt.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_settlement_receipt.qty IS '实收数量';
COMMENT ON COLUMN fe_partner_settlement_receipt.unit_price IS '验收单价（万元/件）';
COMMENT ON COLUMN fe_partner_settlement_receipt.receipt_date IS '收货日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_settlement_receipt.warehouse IS '收货仓库';
COMMENT ON COLUMN fe_partner_settlement_receipt.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_settlement_receipt.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_settlement_receipt.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_settlement_receipt.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_settlement_receipt.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_settlement_receipt.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_settlement_receipt.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_settlement_receipt.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_settlement_receipt.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_settlement_receipt.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_settlement_receipt.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_settlement_receipt.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_settlement_receipt_no
    ON fe_partner_settlement_receipt (receipt_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_settlement_receipt_po
    ON fe_partner_settlement_receipt (po_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_settlement_receipt_owner
    ON fe_partner_settlement_receipt (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 3. 发票 fe_partner_invoice
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_invoice (
    id                int8          NOT NULL,
    invoice_no        varchar(40)   NOT NULL,
    partner_id        int8          NOT NULL,
    po_no             varchar(40)   NOT NULL,
    receipt_no        varchar(40)   NOT NULL,
    qty               numeric(18,2) NOT NULL DEFAULT 0,
    unit_price        numeric(18,4) NOT NULL DEFAULT 0,
    tax_rate          numeric(6,4)  NOT NULL DEFAULT 0,
    invoice_date      date          NULL,
    term_days         int4          NOT NULL DEFAULT 0,
    status            varchar(20)   NOT NULL DEFAULT 'pending',
    deductions        text          NULL,
    payment_suspended boolean       NOT NULL DEFAULT false,
    handle_action     varchar(20)   NULL,
    handled_by        varchar(64)   NULL,
    handled_at        date          NULL,
    owner_id          int8          NULL,
    owner_name        varchar(64)   NULL,
    dept_id           int8          NULL,
    dept_name         varchar(64)   NULL,
    del_flag          char(1)       NOT NULL DEFAULT '0',
    version           int4          NOT NULL DEFAULT 0,
    tenant_id         varchar(20)   NULL DEFAULT '000000',
    create_by         varchar(64)   NULL,
    create_time       timestamp     NULL,
    update_by         varchar(64)   NULL,
    update_time       timestamp     NULL,
    remark            varchar(500)  NULL,
    CONSTRAINT pk_fe_partner_invoice PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_invoice IS '伙伴-发票（结算域，三单匹配/差异处理/抵扣）';
COMMENT ON COLUMN fe_partner_invoice.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_invoice.invoice_no IS '发票号';
COMMENT ON COLUMN fe_partner_invoice.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_invoice.po_no IS '关联采购订单号';
COMMENT ON COLUMN fe_partner_invoice.receipt_no IS '关联收货单号';
COMMENT ON COLUMN fe_partner_invoice.qty IS '开票数量';
COMMENT ON COLUMN fe_partner_invoice.unit_price IS '开票单价（万元/件）';
COMMENT ON COLUMN fe_partner_invoice.tax_rate IS '税率（0-1）';
COMMENT ON COLUMN fe_partner_invoice.invoice_date IS '开票日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_invoice.term_days IS '账期天数';
COMMENT ON COLUMN fe_partner_invoice.status IS '状态：pending/matched/diff/posted/returned/paid';
COMMENT ON COLUMN fe_partner_invoice.deductions IS '抵扣项 JSON 数组 [{type,amount,note}]，type=rebate/warranty/tax';
COMMENT ON COLUMN fe_partner_invoice.payment_suspended IS '补票场景：挂账但付款挂起';
COMMENT ON COLUMN fe_partner_invoice.handle_action IS '处理留痕动作：match/supplement/return/post';
COMMENT ON COLUMN fe_partner_invoice.handled_by IS '处理人姓名';
COMMENT ON COLUMN fe_partner_invoice.handled_at IS '处理日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_invoice.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_invoice.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_invoice.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_invoice.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_invoice.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_invoice.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_invoice.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_invoice.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_invoice.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_invoice.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_invoice.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_invoice.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_invoice_no
    ON fe_partner_invoice (invoice_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_invoice_partner
    ON fe_partner_invoice (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_invoice_po
    ON fe_partner_invoice (po_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_invoice_status
    ON fe_partner_invoice (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_invoice_owner
    ON fe_partner_invoice (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 4. 付款申请 fe_partner_payment_plan
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_payment_plan (
    id          int8          NOT NULL,
    invoice_id  int8          NOT NULL,
    partner_id  int8          NOT NULL,
    amount      numeric(18,4) NOT NULL DEFAULT 0,
    method      varchar(20)   NOT NULL DEFAULT 'cash',
    status      varchar(20)   NOT NULL DEFAULT 'approving',
    applied_by  varchar(64)   NULL,
    applied_at  date          NULL,
    trail       text          NULL,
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
    CONSTRAINT pk_fe_partner_payment_plan PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_payment_plan IS '伙伴-付款申请（结算域，申请→财务复核→付款确认）';
COMMENT ON COLUMN fe_partner_payment_plan.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_payment_plan.invoice_id IS '所属发票 fe_partner_invoice.id';
COMMENT ON COLUMN fe_partner_payment_plan.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_payment_plan.amount IS '付款金额（万元，已扣抵扣项的净额）';
COMMENT ON COLUMN fe_partner_payment_plan.method IS '付款方式：cash/note';
COMMENT ON COLUMN fe_partner_payment_plan.status IS '状态：approving/approved/paid';
COMMENT ON COLUMN fe_partner_payment_plan.applied_by IS '申请人姓名';
COMMENT ON COLUMN fe_partner_payment_plan.applied_at IS '申请日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_payment_plan.trail IS '审批轨迹 JSON 数组 [{stage,operator,at,opinion}]，stage=申请/财务复核/付款确认';
COMMENT ON COLUMN fe_partner_payment_plan.owner_id IS '单据归属人 sys_user.user_id（随发票继承）';
COMMENT ON COLUMN fe_partner_payment_plan.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_payment_plan.dept_id IS '归属部门 sys_dept.dept_id（随发票继承）';
COMMENT ON COLUMN fe_partner_payment_plan.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_payment_plan.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_payment_plan.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_payment_plan.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_payment_plan.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_payment_plan.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_payment_plan.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_payment_plan.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_payment_plan.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_payment_plan_invoice
    ON fe_partner_payment_plan (invoice_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_payment_plan_partner
    ON fe_partner_payment_plan (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_payment_plan_status
    ON fe_partner_payment_plan (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_payment_plan_owner
    ON fe_partner_payment_plan (owner_id) WHERE del_flag = '0';