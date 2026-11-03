-- =============================================================================
-- CMR 模块 · 迁移 13：财务域业务列与筛选入参补齐
-- 20261030-chenweihua
--
-- 背景（BP-11）：
--   财务六个列表页（回款 / 回款计划 / 退款 / 费用 / 发票 / 报销单）共有 17 个列
--   在页面上固定显示「—」，另有 6 个筛选位是灰的（控件在、后端没入参）。
--   根因是这些业务属性在库里根本没有对应列：
--     · 回款单：回款期次 / 回款类型 / 提交时间 / 审批时间 / 归属部门；
--     · 回款计划：期次 / 归属部门；
--     · 退款单：退款方式 / 联系人 / 描述 / 提交时间 / 归属部门；
--     · 费用单：费用名称 / 费用描述 / 归属部门；
--     · 发票：备注信息 / 订单归属人 / 归属部门；
--     · 报销单：归属部门（已有 dept_id，不用动）。
--
-- 另外「下属」页签此前与「我的」同口径 —— 财务六张表没有 dept_id 列，
-- 后端没有「按部门收敛」的入参，CrmDataScopeResolver 的 subordinate 档拿不到 dept_id。
-- 本迁移补齐 dept_id 后，财务域即可改走统一的 CrmDataScopeResolver，
-- 「下属」这一档才真正按部门收敛。
--
-- 只增不改 —— 全部是加列，不动任何已有行的原有字段值。
-- ⚠️ 不做统计回填：历史单据的期次 / 部门 / 审批时间本来就无从考证，
--    拿创建时间冒充「审批时间」是谎报业务事实；没有值就显示「—」。
--
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 回款单：期次 / 回款类型 / 提交时间 / 审批时间 / 归属部门
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_payment ADD COLUMN IF NOT EXISTS period int;

COMMENT ON COLUMN fe_crm_payment.period IS '回款期次（对应回款计划的第几期，1 起）';

ALTER TABLE fe_crm_payment ADD COLUMN IF NOT EXISTS payment_type varchar(32);

COMMENT ON COLUMN fe_crm_payment.payment_type IS '回款类型：full 全款 / partial 部分回款';

ALTER TABLE fe_crm_payment ADD COLUMN IF NOT EXISTS apply_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_payment.apply_time IS '提交时间（单据提交进入审批的时刻）';

ALTER TABLE fe_crm_payment ADD COLUMN IF NOT EXISTS approve_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_payment.approve_time IS '审批时间（审批通过或驳回的时刻）';

ALTER TABLE fe_crm_payment ADD COLUMN IF NOT EXISTS dept_id bigint;

COMMENT ON COLUMN fe_crm_payment.dept_id IS '归属部门（财务域「下属」页签按此列收敛）';

-- -----------------------------------------------------------------------------
-- 2) 回款计划：期次 / 归属部门
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_payment_plan ADD COLUMN IF NOT EXISTS period int;

COMMENT ON COLUMN fe_crm_payment_plan.period IS '回款期次（同订单内按计划回款日期先后排序，1 起）';

ALTER TABLE fe_crm_payment_plan ADD COLUMN IF NOT EXISTS dept_id bigint;

COMMENT ON COLUMN fe_crm_payment_plan.dept_id IS '归属部门（财务域「下属」页签按此列收敛）';

-- -----------------------------------------------------------------------------
-- 3) 退款单：退款方式 / 联系人 / 描述 / 提交时间 / 归属部门
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_refund ADD COLUMN IF NOT EXISTS method varchar(32);

COMMENT ON COLUMN fe_crm_refund.method IS '退款方式：transfer 转账 / cash 现金 / check 支票 / other 其它';

ALTER TABLE fe_crm_refund ADD COLUMN IF NOT EXISTS contact_name varchar(64);

COMMENT ON COLUMN fe_crm_refund.contact_name IS '联系人姓名';

ALTER TABLE fe_crm_refund ADD COLUMN IF NOT EXISTS description varchar(500);

COMMENT ON COLUMN fe_crm_refund.description IS '退款描述（与 reason 原因并列：reason 是退款原因，description 是单据描述）';

ALTER TABLE fe_crm_refund ADD COLUMN IF NOT EXISTS apply_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_refund.apply_time IS '提交时间';

ALTER TABLE fe_crm_refund ADD COLUMN IF NOT EXISTS dept_id bigint;

COMMENT ON COLUMN fe_crm_refund.dept_id IS '归属部门（财务域「下属」页签按此列收敛）';

-- -----------------------------------------------------------------------------
-- 4) 费用单：费用名称 / 费用描述 / 归属部门
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_expense ADD COLUMN IF NOT EXISTS expense_name varchar(128);

COMMENT ON COLUMN fe_crm_expense.expense_name IS '费用名称（原型列表默认列）';

ALTER TABLE fe_crm_expense ADD COLUMN IF NOT EXISTS description varchar(500);

COMMENT ON COLUMN fe_crm_expense.description IS '费用描述（与 remark 备注并列）';

ALTER TABLE fe_crm_expense ADD COLUMN IF NOT EXISTS dept_id bigint;

COMMENT ON COLUMN fe_crm_expense.dept_id IS '归属部门（财务域「下属」页签按此列收敛）';

-- -----------------------------------------------------------------------------
-- 5) 发票：备注信息 / 订单归属人 / 归属部门
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_invoice ADD COLUMN IF NOT EXISTS remark_info varchar(500);

COMMENT ON COLUMN fe_crm_invoice.remark_info IS '备注信息（与 remark 票据内容并列：remark 是票据内容，本列是单据备注）';

ALTER TABLE fe_crm_invoice ADD COLUMN IF NOT EXISTS order_owner_id bigint;

COMMENT ON COLUMN fe_crm_invoice.order_owner_id IS '订单归属人 id（原型「订单所属人员」列取的是订单的归属人，不是发票自己的）';

ALTER TABLE fe_crm_invoice ADD COLUMN IF NOT EXISTS dept_id bigint;

COMMENT ON COLUMN fe_crm_invoice.dept_id IS '归属部门（财务域「下属」页签按此列收敛）';

-- -----------------------------------------------------------------------------
-- 6) 索引
-- -----------------------------------------------------------------------------
-- 20261030-chenweihua：新增查询条件必有索引。
--   · dept_id：财务域「下属」页签的唯一过滤列，六张表全要用；
--   · period：回款单与回款计划都按期次筛；
--   · payment_type：回款单高级搜索面板的「回款类型」筛选位；
--   · apply_time：回款单 / 退款单的「提交时间」区间筛。
CREATE INDEX IF NOT EXISTS idx_crm_payment_dept_id ON fe_crm_payment (dept_id);

CREATE INDEX IF NOT EXISTS idx_crm_payment_period ON fe_crm_payment (period);

CREATE INDEX IF NOT EXISTS idx_crm_payment_payment_type ON fe_crm_payment (payment_type);

CREATE INDEX IF NOT EXISTS idx_crm_payment_apply_time ON fe_crm_payment (apply_time);

CREATE INDEX IF NOT EXISTS idx_crm_payment_plan_dept_id ON fe_crm_payment_plan (dept_id);

CREATE INDEX IF NOT EXISTS idx_crm_payment_plan_period ON fe_crm_payment_plan (period);

CREATE INDEX IF NOT EXISTS idx_crm_refund_dept_id ON fe_crm_refund (dept_id);

CREATE INDEX IF NOT EXISTS idx_crm_refund_apply_time ON fe_crm_refund (apply_time);

CREATE INDEX IF NOT EXISTS idx_crm_expense_dept_id ON fe_crm_expense (dept_id);

CREATE INDEX IF NOT EXISTS idx_crm_invoice_dept_id ON fe_crm_invoice (dept_id);
