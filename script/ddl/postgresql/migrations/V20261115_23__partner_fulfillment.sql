-- =====================================================================
-- 伙伴关系管理系统 · 履约域（fulfillment）：采购订单 / 交付里程碑 / ASN 到货 / 质检 / 订单变更
-- 契约：docs/partner-backend-contract/02-寻源履约与结算域.md §2.3
--       + appendix/A-资源字段字典.md A.100.3（专项完整形）/ A.21-A.23（通用桥接简化形）
-- 真源：oa-web src/views/partner/demo/fulfillment.ts
--       （PurchaseOrder / DeliveryMilestone / Asn / QualityCheck / OrderChange）
-- 依据：00-公共约定 §3（表前缀 fe_partner_）§5（JSON text、逻辑删显式 del_flag、
--       version 乐观锁、金额 numeric 万元、日期 yyyy-MM-dd / 时间戳 yyyy-MM-dd HH:mm:ss）
-- 数据库：PostgreSQL；幂等：CREATE TABLE / INDEX IF NOT EXISTS，无 BEGIN/COMMIT/DROP
-- 口径说明：
--   * 专项实体存「完整形状」（items 等数组落 text JSON 列）；通用桥接端点
--     /partner/purchaseOrder、/partner/delivery、/partner/qualityCheck 返回简化投影，
--     分别共用 fe_partner_purchase_order / fe_partner_asn / fe_partner_quality_check，
--     避免专项页缺列（delivery 桥接形由 ASN 投影，无需独立表）。
--   * 状态枚举以前端 demo 真源为准（附录由 demo 生成）：
--       order.status: draft/confirmed/producing/shipped/partial_received/received/closed/cancelled
--       milestone.status: pending/doing/done/delayed
--       asn.status: in_transit/arrived/received/rejected
--       qc.result: pass/conditional/fail
--       change.type: qty/price/delivery；change.status: pending/approved/rejected
--   * 订单为独立 owner 档（非伙伴子资源）：owner/dept 用于 mine/dept/all 范围收敛；
--     里程碑/ASN/质检/变更的 owner/dept 随所属订单继承，保证明细与订单同范围可见。
--   * 金额万元（demo toAmount 保留 4 位小数）；数量 numeric(18,2)；让步接收 boolean。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 采购订单 fe_partner_purchase_order
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_purchase_order (
    id               int8          NOT NULL,
    po_no            varchar(40)   NOT NULL,
    partner_id       int8          NOT NULL,
    rfq_id           int8          NULL,
    items            text          NULL,
    status           varchar(20)   NOT NULL DEFAULT 'draft',
    order_date       date          NULL,
    promised_date    date          NULL,
    received_date    date          NULL,
    buyer            varchar(64)   NULL,
    total_amount     numeric(18,4) NULL,
    delivery_address varchar(200)  NULL,
    change_count     int4          NOT NULL DEFAULT 0,
    owner_id         int8          NULL,
    owner_name       varchar(64)   NULL,
    dept_id          int8          NULL,
    dept_name        varchar(64)   NULL,
    del_flag         char(1)       NOT NULL DEFAULT '0',
    version          int4          NOT NULL DEFAULT 0,
    tenant_id        varchar(20)   NULL DEFAULT '000000',
    create_by        varchar(64)   NULL,
    create_time      timestamp     NULL,
    update_by        varchar(64)   NULL,
    update_time      timestamp     NULL,
    remark           varchar(500)  NULL,
    CONSTRAINT pk_fe_partner_purchase_order PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_purchase_order IS '伙伴-采购订单（履约域）';
COMMENT ON COLUMN fe_partner_purchase_order.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_purchase_order.po_no IS '订单号 PO2026{seq}，租户内唯一';
COMMENT ON COLUMN fe_partner_purchase_order.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_purchase_order.rfq_id IS '关联寻源单 fe_partner_rfq.id；直接下单留空';
COMMENT ON COLUMN fe_partner_purchase_order.items IS '订单行 JSON 数组 [{product,sku,qty,unitPrice,amount}]，unitPrice 元/件、amount 万元';
COMMENT ON COLUMN fe_partner_purchase_order.status IS '状态：draft/confirmed/producing/shipped/partial_received/received/closed/cancelled';
COMMENT ON COLUMN fe_partner_purchase_order.order_date IS '下单日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_purchase_order.promised_date IS '承诺交期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_purchase_order.received_date IS '实际收货日期 yyyy-MM-dd（全量收齐时落）';
COMMENT ON COLUMN fe_partner_purchase_order.buyer IS '采购员姓名';
COMMENT ON COLUMN fe_partner_purchase_order.total_amount IS '订单总额（万元）= Σ(qty*unitPrice)/10000';
COMMENT ON COLUMN fe_partner_purchase_order.delivery_address IS '收货地址（按伙伴主档兜底）';
COMMENT ON COLUMN fe_partner_purchase_order.change_count IS '变更申请次数';
COMMENT ON COLUMN fe_partner_purchase_order.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_purchase_order.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_purchase_order.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_purchase_order.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_purchase_order.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_purchase_order.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_purchase_order.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_purchase_order.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_purchase_order.create_time IS '创建时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_purchase_order.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_purchase_order.update_time IS '更新时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_purchase_order.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_purchase_order_no
    ON fe_partner_purchase_order (po_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_purchase_order_partner
    ON fe_partner_purchase_order (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_purchase_order_owner
    ON fe_partner_purchase_order (owner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_purchase_order_dept
    ON fe_partner_purchase_order (dept_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_purchase_order_status
    ON fe_partner_purchase_order (status) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 2. 交付里程碑 fe_partner_delivery_milestone
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_delivery_milestone (
    id          int8         NOT NULL,
    po_id       int8         NOT NULL,
    name        varchar(100) NOT NULL,
    plan_date   date         NULL,
    actual_date date         NULL,
    status      varchar(20)  NOT NULL DEFAULT 'pending',
    owner       varchar(64)  NULL,
    owner_id    int8         NULL,
    owner_name  varchar(64)  NULL,
    dept_id     int8         NULL,
    dept_name   varchar(64)  NULL,
    del_flag    char(1)      NOT NULL DEFAULT '0',
    version     int4         NOT NULL DEFAULT 0,
    tenant_id   varchar(20)  NULL DEFAULT '000000',
    create_by   varchar(64)  NULL,
    create_time timestamp    NULL,
    update_by   varchar(64)  NULL,
    update_time timestamp    NULL,
    remark      varchar(500) NULL,
    CONSTRAINT pk_fe_partner_delivery_milestone PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_delivery_milestone IS '伙伴-交付里程碑（履约域）';
COMMENT ON COLUMN fe_partner_delivery_milestone.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_delivery_milestone.po_id IS '所属订单 fe_partner_purchase_order.id';
COMMENT ON COLUMN fe_partner_delivery_milestone.name IS '里程碑名称';
COMMENT ON COLUMN fe_partner_delivery_milestone.plan_date IS '计划完成日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_delivery_milestone.actual_date IS '实际完成日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_delivery_milestone.status IS '状态：pending/doing/done/delayed';
COMMENT ON COLUMN fe_partner_delivery_milestone.owner IS '里程碑负责人姓名（业务字段，区别于范围 owner_id）';
COMMENT ON COLUMN fe_partner_delivery_milestone.owner_id IS '单据归属人 sys_user.user_id（随订单继承）';
COMMENT ON COLUMN fe_partner_delivery_milestone.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_delivery_milestone.dept_id IS '归属部门 sys_dept.dept_id（随订单继承）';
COMMENT ON COLUMN fe_partner_delivery_milestone.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_delivery_milestone.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_delivery_milestone.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_delivery_milestone.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_delivery_milestone.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_delivery_milestone.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_delivery_milestone.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_delivery_milestone.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_delivery_milestone.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_delivery_milestone_po
    ON fe_partner_delivery_milestone (po_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 3. 到货通知单 fe_partner_asn
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_asn (
    id           int8          NOT NULL,
    asn_no       varchar(40)   NOT NULL,
    po_id        int8          NOT NULL,
    partner_id   int8          NOT NULL,
    ship_date    date          NULL,
    eta          date          NULL,
    items        text          NULL,
    status       varchar(20)   NOT NULL DEFAULT 'in_transit',
    received_qty numeric(18,2) NOT NULL DEFAULT 0,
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
    CONSTRAINT pk_fe_partner_asn PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_asn IS '伙伴-到货通知单 ASN（履约域）';
COMMENT ON COLUMN fe_partner_asn.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_asn.asn_no IS 'ASN 单号 ASN2026{seq}，租户内唯一';
COMMENT ON COLUMN fe_partner_asn.po_id IS '所属订单 fe_partner_purchase_order.id';
COMMENT ON COLUMN fe_partner_asn.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_asn.ship_date IS '发运日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_asn.eta IS '预计到货日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_asn.items IS '发运明细 JSON 数组 [{sku,qty,batch}]';
COMMENT ON COLUMN fe_partner_asn.status IS '状态：in_transit/arrived/received/rejected';
COMMENT ON COLUMN fe_partner_asn.received_qty IS '实际收货数量（收货确认时回写）';
COMMENT ON COLUMN fe_partner_asn.owner_id IS '单据归属人 sys_user.user_id（随订单继承）';
COMMENT ON COLUMN fe_partner_asn.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_asn.dept_id IS '归属部门 sys_dept.dept_id（随订单继承）';
COMMENT ON COLUMN fe_partner_asn.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_asn.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_asn.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_asn.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_asn.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_asn.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_asn.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_asn.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_asn.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_asn_no
    ON fe_partner_asn (asn_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_asn_po
    ON fe_partner_asn (po_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_asn_partner
    ON fe_partner_asn (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_asn_status
    ON fe_partner_asn (status) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 4. 质检 fe_partner_quality_check
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_quality_check (
    id                int8          NOT NULL,
    asn_id            int8          NOT NULL,
    po_id             int8          NOT NULL,
    partner_id        int8          NOT NULL,
    check_type        varchar(64)   NULL,
    result            varchar(20)   NOT NULL DEFAULT 'pass',
    inspected_qty     numeric(18,2) NULL,
    defect_qty        numeric(18,2) NULL,
    conclusion        varchar(500)  NULL,
    inspector         varchar(64)   NULL,
    checked_at        date          NULL,
    concession        boolean       NOT NULL DEFAULT false,
    concession_reason varchar(500)  NULL,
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
    CONSTRAINT pk_fe_partner_quality_check PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_quality_check IS '伙伴-质检记录（履约域）';
COMMENT ON COLUMN fe_partner_quality_check.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_quality_check.asn_id IS '所属 ASN fe_partner_asn.id';
COMMENT ON COLUMN fe_partner_quality_check.po_id IS '所属订单 fe_partner_purchase_order.id';
COMMENT ON COLUMN fe_partner_quality_check.partner_id IS '供应商伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_quality_check.check_type IS '检验类型（外观/尺寸/性能…）';
COMMENT ON COLUMN fe_partner_quality_check.result IS '结论：pass/conditional/fail';
COMMENT ON COLUMN fe_partner_quality_check.inspected_qty IS '检验数量';
COMMENT ON COLUMN fe_partner_quality_check.defect_qty IS '不合格数量（0 ≤ defect ≤ inspected）';
COMMENT ON COLUMN fe_partner_quality_check.conclusion IS '检验结论';
COMMENT ON COLUMN fe_partner_quality_check.inspector IS '检验员姓名';
COMMENT ON COLUMN fe_partner_quality_check.checked_at IS '检验日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_quality_check.concession IS '让步接收（不合格但仍收货，必须留理由）';
COMMENT ON COLUMN fe_partner_quality_check.concession_reason IS '让步接收理由（concession=true 必填）';
COMMENT ON COLUMN fe_partner_quality_check.owner_id IS '单据归属人 sys_user.user_id（随订单继承）';
COMMENT ON COLUMN fe_partner_quality_check.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_quality_check.dept_id IS '归属部门 sys_dept.dept_id（随订单继承）';
COMMENT ON COLUMN fe_partner_quality_check.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_quality_check.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_quality_check.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_quality_check.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_quality_check.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_quality_check.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_quality_check.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_quality_check.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_quality_check.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_quality_check_asn
    ON fe_partner_quality_check (asn_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_quality_check_po
    ON fe_partner_quality_check (po_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_quality_check_partner
    ON fe_partner_quality_check (partner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 5. 订单变更 fe_partner_order_change
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_order_change (
    id          int8         NOT NULL,
    po_id       int8         NOT NULL,
    type        varchar(20)  NOT NULL,
    before_val  varchar(200) NULL,
    after_val   varchar(200) NULL,
    reason      varchar(500) NULL,
    status      varchar(20)  NOT NULL DEFAULT 'pending',
    applicant   varchar(64)  NULL,
    applied_at  date         NULL,
    approver    varchar(64)  NULL,
    owner_id    int8         NULL,
    owner_name  varchar(64)  NULL,
    dept_id     int8         NULL,
    dept_name   varchar(64)  NULL,
    del_flag    char(1)      NOT NULL DEFAULT '0',
    version     int4         NOT NULL DEFAULT 0,
    tenant_id   varchar(20)  NULL DEFAULT '000000',
    create_by   varchar(64)  NULL,
    create_time timestamp    NULL,
    update_by   varchar(64)  NULL,
    update_time timestamp    NULL,
    remark      varchar(500) NULL,
    CONSTRAINT pk_fe_partner_order_change PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_order_change IS '伙伴-订单变更申请（履约域，审批通过后回写订单）';
COMMENT ON COLUMN fe_partner_order_change.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_order_change.po_id IS '所属订单 fe_partner_purchase_order.id';
COMMENT ON COLUMN fe_partner_order_change.type IS '变更类型：qty/price/delivery';
COMMENT ON COLUMN fe_partner_order_change.before_val IS '变更前的值（文本快照；before 为 SQL 关键字故列名 before_val）';
COMMENT ON COLUMN fe_partner_order_change.after_val IS '变更后的值（数量/单价填数字，交期填 yyyy-MM-dd）';
COMMENT ON COLUMN fe_partner_order_change.reason IS '变更原因（必填）';
COMMENT ON COLUMN fe_partner_order_change.status IS '状态：pending/approved/rejected';
COMMENT ON COLUMN fe_partner_order_change.applicant IS '申请人姓名';
COMMENT ON COLUMN fe_partner_order_change.applied_at IS '申请日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_order_change.approver IS '审批人姓名';
COMMENT ON COLUMN fe_partner_order_change.owner_id IS '单据归属人 sys_user.user_id（随订单继承）';
COMMENT ON COLUMN fe_partner_order_change.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_order_change.dept_id IS '归属部门 sys_dept.dept_id（随订单继承）';
COMMENT ON COLUMN fe_partner_order_change.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_order_change.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_order_change.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_order_change.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_order_change.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_order_change.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_order_change.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_order_change.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_order_change.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_order_change_po
    ON fe_partner_order_change (po_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_order_change_status
    ON fe_partner_order_change (status) WHERE del_flag = '0';