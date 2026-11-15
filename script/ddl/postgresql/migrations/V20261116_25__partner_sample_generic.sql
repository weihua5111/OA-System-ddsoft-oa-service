-- =====================================================================
-- 伙伴关系管理系统 · 样品验证（sample，X1）+ 通用独立资源
--   （priceAgreement / reconciliation / requisition / returnOrder）
-- 契约：docs/partner-backend-contract/02-寻源履约与结算域.md §2.5 / §2.1
--       + appendix/A-资源字段字典.md A.57/A.100.13（SampleCheck）/ A.20 / A.24 / A.27 / A.28
-- 真源：oa-web src/views/partner/demo/sample.ts（样品）
--       src/views/partner/demo/business.ts + srm-schema.ts（通用资源字段/状态/工作流）
-- 依据：00-公共约定 §3（表前缀 fe_partner_）§5（JSON text、逻辑删显式 del_flag、
--       version 乐观锁、金额 numeric 万元、比率 0-1、日期 yyyy-MM-dd）
-- 数据库：PostgreSQL；幂等：CREATE TABLE / INDEX IF NOT EXISTS，无 BEGIN/COMMIT/DROP
-- 口径说明：
--   * 样品验证是独立 owner 档：送检→启动验收→出结论（合格/不合格）→可取消；
--     不合格可重新送检（round+1，prev_id 留痕）。验收人≠送检人（不相容职务分离）、
--     结论必须附报告、不合格必须写原因，口径全在应用服务（复刻 demo/sample.ts）。
--   * 四个通用资源是 srm.vue 通用实体工作区（PvEntity）消费的独立 owner 档，
--     接口形状统一 GET list / POST / PUT / DELETE（契约 §2.1）。
--     supplier 存供应商名称字符串（demo business.ts 真源即名称，非伙伴 id）。
--   * 金额单位万元、税率 0-1（00 卷铁律；demo 种子以元/百分比展示，由前端适配层换算）：
--       price_agreement.price 含税单价（万元/件）、tax_rate 0-1
--       reconciliation.amount 对账金额（万元）
--       requisition.budget 预算（万元）
--       return_order.amount 退货金额（万元）
--   * 状态枚举以前端 demo 真源为准（附录由 demo 生成）：
--       sample.status: submitted/testing/passed/failed/cancelled
--       sample.category: material/component/finished/package
--       reconciliation.status: draft/sent/confirmed/disputed
--       requisition.status: draft/approved/sourced
--       return_order.status: apply/approved/refunded
--   * 工作流流转（reqWf/recWf/retWf）由前端按钮发起 PUT 改 status，
--     后端只做枚举合法性校验，不做状态机守卫（demo 无守卫，忠实复刻）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 样品验证 fe_partner_sample_check
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_sample_check (
    id              int8           NOT NULL,
    sample_no       varchar(40)    NOT NULL,
    partner_id      int8           NOT NULL,
    name            varchar(200)   NOT NULL,
    category        varchar(20)    NOT NULL DEFAULT 'material',
    spec            varchar(200)   NULL,
    quantity        numeric(18,2)  NOT NULL DEFAULT 0,
    process_note    varchar(1000)  NULL,
    submitted_by    varchar(64)    NULL,
    submitted_at    date           NULL,
    round           int4           NOT NULL DEFAULT 1,
    prev_id         int8           NULL,
    status          varchar(20)    NOT NULL DEFAULT 'submitted',
    inspector       varchar(64)    NULL,
    started_at      date           NULL,
    concluded_at    date           NULL,
    report_url      varchar(500)   NULL,
    fail_reason     varchar(1000)  NULL,
    score           numeric(5,2)   NULL,
    note            varchar(1000)  NULL,
    cancel_operator varchar(64)    NULL,
    cancelled_at    date           NULL,
    cancel_reason   varchar(1000)  NULL,
    owner_id        int8           NULL,
    owner_name      varchar(64)    NULL,
    dept_id         int8           NULL,
    dept_name       varchar(64)    NULL,
    del_flag        char(1)        NOT NULL DEFAULT '0',
    version         int4           NOT NULL DEFAULT 0,
    tenant_id       varchar(20)    NULL DEFAULT '000000',
    create_by       varchar(64)    NULL,
    create_time     timestamp      NULL,
    update_by       varchar(64)    NULL,
    update_time     timestamp      NULL,
    remark          varchar(500)   NULL,
    CONSTRAINT pk_fe_partner_sample_check PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_sample_check IS '伙伴-样品验证（X1：送检→验收→结论，不合格可重新送检）';
COMMENT ON COLUMN fe_partner_sample_check.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_sample_check.sample_no IS '送检单号 SP-2026-序号，未删除内唯一';
COMMENT ON COLUMN fe_partner_sample_check.partner_id IS '送检伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_sample_check.name IS '样品名称';
COMMENT ON COLUMN fe_partner_sample_check.category IS '类别：material/component/finished/package';
COMMENT ON COLUMN fe_partner_sample_check.spec IS '规格型号';
COMMENT ON COLUMN fe_partner_sample_check.quantity IS '送检数量（须≥1）';
COMMENT ON COLUMN fe_partner_sample_check.process_note IS '工艺说明（材质/工艺路线/关键参数）';
COMMENT ON COLUMN fe_partner_sample_check.submitted_by IS '送检人姓名';
COMMENT ON COLUMN fe_partner_sample_check.submitted_at IS '送检日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_sample_check.round IS '送检轮次：首次 1，不合格重新送检 +1';
COMMENT ON COLUMN fe_partner_sample_check.prev_id IS '上一轮记录 id（重新送检留痕）';
COMMENT ON COLUMN fe_partner_sample_check.status IS '状态：submitted/testing/passed/failed/cancelled';
COMMENT ON COLUMN fe_partner_sample_check.inspector IS '验收人姓名（不得与送检人相同）';
COMMENT ON COLUMN fe_partner_sample_check.started_at IS '启动验收日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_sample_check.concluded_at IS '出结论日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_sample_check.report_url IS '验收报告附件（演示层文件名占位，后端接 OSS）';
COMMENT ON COLUMN fe_partner_sample_check.fail_reason IS '不合格原因（不合格必填）';
COMMENT ON COLUMN fe_partner_sample_check.score IS '验证评分 0-100（选填，供绩效取数）';
COMMENT ON COLUMN fe_partner_sample_check.note IS '验收备注';
COMMENT ON COLUMN fe_partner_sample_check.cancel_operator IS '取消操作人姓名';
COMMENT ON COLUMN fe_partner_sample_check.cancelled_at IS '取消日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_sample_check.cancel_reason IS '取消原因';
COMMENT ON COLUMN fe_partner_sample_check.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_sample_check.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_sample_check.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_sample_check.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_sample_check.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_sample_check.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_sample_check.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_sample_check.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_sample_check.create_time IS '创建时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_sample_check.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_sample_check.update_time IS '更新时间（审计列，不进对外 DTO）';
COMMENT ON COLUMN fe_partner_sample_check.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_sample_check_no
    ON fe_partner_sample_check (sample_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_sample_check_partner
    ON fe_partner_sample_check (partner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_sample_check_status
    ON fe_partner_sample_check (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_sample_check_owner
    ON fe_partner_sample_check (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 2. 价格协议 fe_partner_price_agreement
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_price_agreement (
    id          int8          NOT NULL,
    material    varchar(200)  NOT NULL,
    supplier    varchar(100)  NOT NULL,
    price       numeric(18,4) NOT NULL DEFAULT 0,
    tax_rate    numeric(6,4)  NOT NULL DEFAULT 0,
    currency    varchar(10)   NOT NULL DEFAULT 'CNY',
    tier        varchar(200)  NULL,
    valid_from  date          NULL,
    valid_to    date          NULL,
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
    CONSTRAINT pk_fe_partner_price_agreement PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_price_agreement IS '伙伴-价格协议（通用资源 priceAgreement，srm.vue）';
COMMENT ON COLUMN fe_partner_price_agreement.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_price_agreement.material IS '物料名称';
COMMENT ON COLUMN fe_partner_price_agreement.supplier IS '供应商名称（demo 真源为名称字符串）';
COMMENT ON COLUMN fe_partner_price_agreement.price IS '含税单价（万元/件）';
COMMENT ON COLUMN fe_partner_price_agreement.tax_rate IS '税率（0-1）';
COMMENT ON COLUMN fe_partner_price_agreement.currency IS '币种（默认 CNY）';
COMMENT ON COLUMN fe_partner_price_agreement.tier IS '阶梯价说明（如 1000+ 阶梯）';
COMMENT ON COLUMN fe_partner_price_agreement.valid_from IS '生效日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_price_agreement.valid_to IS '有效期至 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_price_agreement.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_price_agreement.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_price_agreement.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_price_agreement.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_price_agreement.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_price_agreement.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_price_agreement.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_price_agreement.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_price_agreement.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_price_agreement.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_price_agreement.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_price_agreement.remark IS '备注';

CREATE INDEX IF NOT EXISTS idx_fe_partner_price_agreement_supplier
    ON fe_partner_price_agreement (supplier) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_price_agreement_owner
    ON fe_partner_price_agreement (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 3. 对账单 fe_partner_reconciliation
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_reconciliation (
    id          int8          NOT NULL,
    rec_no      varchar(40)   NOT NULL,
    supplier    varchar(100)  NULL,
    period      varchar(20)   NULL,
    amount      numeric(18,4) NOT NULL DEFAULT 0,
    status      varchar(20)   NOT NULL DEFAULT 'draft',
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
    CONSTRAINT pk_fe_partner_reconciliation PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_reconciliation IS '伙伴-对账单（通用资源 reconciliation，srm/portal.vue）';
COMMENT ON COLUMN fe_partner_reconciliation.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_reconciliation.rec_no IS '对账单号 REC2026+序号，未删除内唯一';
COMMENT ON COLUMN fe_partner_reconciliation.supplier IS '供应商名称';
COMMENT ON COLUMN fe_partner_reconciliation.period IS '对账期间 yyyy-MM';
COMMENT ON COLUMN fe_partner_reconciliation.amount IS '对账金额（万元）';
COMMENT ON COLUMN fe_partner_reconciliation.status IS '状态：draft/sent/confirmed/disputed';
COMMENT ON COLUMN fe_partner_reconciliation.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_reconciliation.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_reconciliation.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_reconciliation.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_reconciliation.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_reconciliation.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_reconciliation.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_reconciliation.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_reconciliation.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_reconciliation.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_reconciliation.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_reconciliation.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_reconciliation_no
    ON fe_partner_reconciliation (rec_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_reconciliation_status
    ON fe_partner_reconciliation (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_reconciliation_owner
    ON fe_partner_reconciliation (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 4. 请购单 fe_partner_requisition
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_requisition (
    id          int8          NOT NULL,
    req_no      varchar(40)   NOT NULL,
    dept        varchar(100)  NULL,
    material    varchar(200)  NULL,
    qty         numeric(18,2) NOT NULL DEFAULT 0,
    budget      numeric(18,4) NOT NULL DEFAULT 0,
    need_date   date          NULL,
    status      varchar(20)   NOT NULL DEFAULT 'draft',
    requester   varchar(64)   NULL,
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
    CONSTRAINT pk_fe_partner_requisition PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_requisition IS '伙伴-请购单（通用资源 requisition，srm.vue）';
COMMENT ON COLUMN fe_partner_requisition.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_requisition.req_no IS '需求单号 REQ2026+序号，未删除内唯一';
COMMENT ON COLUMN fe_partner_requisition.dept IS '需求部门';
COMMENT ON COLUMN fe_partner_requisition.material IS '物料/服务名称';
COMMENT ON COLUMN fe_partner_requisition.qty IS '数量';
COMMENT ON COLUMN fe_partner_requisition.budget IS '预算（万元，超预算需升级审批）';
COMMENT ON COLUMN fe_partner_requisition.need_date IS '需求日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_requisition.status IS '状态：draft/approved/sourced';
COMMENT ON COLUMN fe_partner_requisition.requester IS '申请人姓名';
COMMENT ON COLUMN fe_partner_requisition.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_requisition.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_requisition.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_requisition.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_requisition.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_requisition.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_requisition.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_requisition.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_requisition.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_requisition.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_requisition.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_requisition.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_requisition_no
    ON fe_partner_requisition (req_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_requisition_status
    ON fe_partner_requisition (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_requisition_owner
    ON fe_partner_requisition (owner_id) WHERE del_flag = '0';

-- ---------------------------------------------------------------------
-- 5. 采购退货单 fe_partner_return_order
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_partner_return_order (
    id          int8          NOT NULL,
    ret_no      varchar(40)   NOT NULL,
    po_no       varchar(40)   NULL,
    supplier    varchar(100)  NULL,
    reason      varchar(500)  NULL,
    amount      numeric(18,4) NOT NULL DEFAULT 0,
    type        varchar(100)  NULL,
    status      varchar(20)   NOT NULL DEFAULT 'apply',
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
    CONSTRAINT pk_fe_partner_return_order PRIMARY KEY (id)
);

COMMENT ON TABLE  fe_partner_return_order IS '伙伴-采购退货单（通用资源 returnOrder，srm.vue）';
COMMENT ON COLUMN fe_partner_return_order.id IS '主键（雪花）';
COMMENT ON COLUMN fe_partner_return_order.ret_no IS '退货单号 RET2026+序号，未删除内唯一';
COMMENT ON COLUMN fe_partner_return_order.po_no IS '关联采购订单号';
COMMENT ON COLUMN fe_partner_return_order.supplier IS '供应商名称';
COMMENT ON COLUMN fe_partner_return_order.reason IS '退货事由';
COMMENT ON COLUMN fe_partner_return_order.amount IS '退货金额（万元）';
COMMENT ON COLUMN fe_partner_return_order.type IS '退货类型（如 退货+红字发票）';
COMMENT ON COLUMN fe_partner_return_order.status IS '状态：apply/approved/refunded';
COMMENT ON COLUMN fe_partner_return_order.owner_id IS '单据归属人 sys_user.user_id（范围收敛 mine）';
COMMENT ON COLUMN fe_partner_return_order.owner_name IS '归属人姓名快照';
COMMENT ON COLUMN fe_partner_return_order.dept_id IS '归属部门 sys_dept.dept_id（范围收敛 dept）';
COMMENT ON COLUMN fe_partner_return_order.dept_name IS '归属部门名称快照';
COMMENT ON COLUMN fe_partner_return_order.del_flag IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN fe_partner_return_order.version IS '乐观锁版本号';
COMMENT ON COLUMN fe_partner_return_order.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_partner_return_order.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_return_order.create_time IS '创建时间（审计列）';
COMMENT ON COLUMN fe_partner_return_order.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_return_order.update_time IS '更新时间（审计列）';
COMMENT ON COLUMN fe_partner_return_order.remark IS '备注';

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_return_order_no
    ON fe_partner_return_order (ret_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_return_order_status
    ON fe_partner_return_order (status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_return_order_owner
    ON fe_partner_return_order (owner_id) WHERE del_flag = '0';