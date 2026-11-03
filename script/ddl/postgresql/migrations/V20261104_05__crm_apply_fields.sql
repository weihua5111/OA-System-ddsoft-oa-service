-- =============================================================================
-- CMR 模块 · 迁移：办公申请单专有字段（BP-03）
-- 20261103-chenweihua（BP-03）
--
-- 背景（BP-03）：
--   办公申请单域（出差 / 请假 / 借款 / 请示 / 拜访）此前只有一个「合并版」页面
--   （/crms/request/list 用 query 切 5 个页签），原型要的 10 个独立页面
--   （5 种申请单 + 5 种审批）没有落地，且**后端对申请单表单是纯透传**：
--   ApprovalApplicationService.create 直接把前端传来的 formData 序列化成 jsonb 存进去，
--   一个字段都不校验。
--
-- 为什么把申请单字段提升成**真实列**，而不是继续放在 form_data jsonb 里：
--   ① **筛选**：原型的列头筛选位全是申请单专有字段
--      （请假类型 / 请假天数 / 请假原因 / 出差天数 / 出差原因 /
--        借款类型 / 紧急状态 / 拜访客户），
--      而 ApprovalQuery 原本只有 bizType / status / 申请人 / 审批人 / 日期这几个通用位
--      —— 这些筛选在服务端**一个都实现不了**，只能落到前端内存过滤。
--   ② **排序**：BP-02 的排序白名单走的是**列引用**（Map<String, SFunction<PO, ?>>），
--      jsonb 里的字段没法用列引用表达，要支持就得另开一套 jsonb 排序机制，
--      两套排序口径迟早打架。
--   ③ **零裸 SQL**：在 jsonb 上筛要写 form_data->>'leaveType' 这类 SQL 片段，
--      与 CRM 域「零裸 SQL、只用 LambdaQueryWrapper」的规范冲突。
--   ④ 这 5 种申请的字段是**固定 schema**（不是任意 JSON），没有"以后要加任意字段"的需求
--      —— 那就该是列。
--
-- 口径决定（写在这里，避免以后各说各话）：
--   · **form_data 仍然保留**：它是「提交那一刻的表单快照」，
--     审批人看到的是提交时的内容，而不是业务表当前值。列是为了能筛能排，
--     form_data 是为了留痕，两者不是一回事，不能只留一个。
--   · **只有 5 种办公申请单会写这些列**；订单 / 回款 / 退款 / 报销走各自的业务表，
--     它们的审批单不填这些列（填了也只是噪音）。
--   · **共用列**：请假与出差共用 start_time / end_time（都是一段起止时间），
--     借款与请示共用 urgency（紧急状态）—— 原型里就是同一套取值。
--   · **历史数据不回填**：老审批单的 form_data 多半是 {}，没有可靠来源可回填；
--     留 NULL 即可 —— 列表上显示「—」而不是拿默认值假装有值。
--   · **迁移不可改**：已应用的迁移只增不改，要调整走新版本号。
--
-- 幂等：ALTER TABLE ... ADD COLUMN IF NOT EXISTS；索引 CREATE INDEX IF NOT EXISTS。
-- =============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1) 共用列：起止时间（请假 / 出差）、紧急状态（借款 / 请示）
-- ----------------------------------------------------------------------------
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS start_time timestamp;
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS end_time timestamp;
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS urgency varchar(20);

COMMENT ON COLUMN fe_crm_approval.start_time IS '申请单起止时间（请假 / 出差）';
COMMENT ON COLUMN fe_crm_approval.end_time IS '申请单结束时间（请假 / 出差）';
COMMENT ON COLUMN fe_crm_approval.urgency IS '紧急状态（借款 / 请示）：一般 / 紧急 / 非常紧急';

-- ----------------------------------------------------------------------------
-- 2) 请假
-- ----------------------------------------------------------------------------
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS leave_type varchar(20);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS leave_days numeric(10, 2);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS leave_reason varchar(300);

COMMENT ON COLUMN fe_crm_approval.leave_type IS '请假类型：事假 / 病假 / 年假 / 调休 / 婚假';
COMMENT ON COLUMN fe_crm_approval.leave_days IS '请假天数';
COMMENT ON COLUMN fe_crm_approval.leave_reason IS '请假原因';

-- ----------------------------------------------------------------------------
-- 3) 出差
-- ----------------------------------------------------------------------------
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS travel_days numeric(10, 2);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS travel_reason varchar(300);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS travel_address varchar(200);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS travel_budget numeric(18, 2);

COMMENT ON COLUMN fe_crm_approval.travel_days IS '出差天数';
COMMENT ON COLUMN fe_crm_approval.travel_reason IS '出差原因';
COMMENT ON COLUMN fe_crm_approval.travel_address IS '出差地址';
COMMENT ON COLUMN fe_crm_approval.travel_budget IS '出差费用预算';

-- ----------------------------------------------------------------------------
-- 4) 借款
-- ----------------------------------------------------------------------------
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS loan_type varchar(20);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS loan_amount numeric(18, 2);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS loan_reason varchar(300);

COMMENT ON COLUMN fe_crm_approval.loan_type IS '借款类型：个人借款 / 差旅借款 / 采购借款 / 备用金';
COMMENT ON COLUMN fe_crm_approval.loan_amount IS '借款金额';
COMMENT ON COLUMN fe_crm_approval.loan_reason IS '借款原因';

-- ----------------------------------------------------------------------------
-- 5) 请示（biz_type = request）
-- ----------------------------------------------------------------------------
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS instruct_content varchar(300);

COMMENT ON COLUMN fe_crm_approval.instruct_content IS '请示内容';

-- ----------------------------------------------------------------------------
-- 6) 拜访
-- ----------------------------------------------------------------------------
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS visit_customer varchar(200);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS visit_reason varchar(300);
ALTER TABLE fe_crm_approval ADD COLUMN IF NOT EXISTS visit_time timestamp;

COMMENT ON COLUMN fe_crm_approval.visit_customer IS '拜访客户名称';
COMMENT ON COLUMN fe_crm_approval.visit_reason IS '拜访事由';
COMMENT ON COLUMN fe_crm_approval.visit_time IS '拜访时间';

-- ----------------------------------------------------------------------------
-- 7) 索引：列头筛选与排序要落在这些列上
--    筛选位（等值）：请假类型 / 紧急状态 / 借款类型 / 拜访客户
--    筛选位（区间 + 排序）：请假天数 / 出差天数 / 费用预算 / 借款金额
--    时间排序：起止时间 / 拜访时间
-- ----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_crm_approval_leave_type ON fe_crm_approval (leave_type);
CREATE INDEX IF NOT EXISTS idx_crm_approval_urgency ON fe_crm_approval (urgency);
CREATE INDEX IF NOT EXISTS idx_crm_approval_loan_type ON fe_crm_approval (loan_type);
CREATE INDEX IF NOT EXISTS idx_crm_approval_visit_customer ON fe_crm_approval (visit_customer);
CREATE INDEX IF NOT EXISTS idx_crm_approval_leave_days ON fe_crm_approval (leave_days);
CREATE INDEX IF NOT EXISTS idx_crm_approval_travel_days ON fe_crm_approval (travel_days);
CREATE INDEX IF NOT EXISTS idx_crm_approval_travel_budget ON fe_crm_approval (travel_budget);
CREATE INDEX IF NOT EXISTS idx_crm_approval_loan_amount ON fe_crm_approval (loan_amount);
CREATE INDEX IF NOT EXISTS idx_crm_approval_start_time ON fe_crm_approval (start_time);
CREATE INDEX IF NOT EXISTS idx_crm_approval_visit_time ON fe_crm_approval (visit_time);

-- ----------------------------------------------------------------------------
-- 8) 业务类型索引：申请单页与审批页都要按 biz_type 过滤
--    已有 idx_crm_approval_biz_type 就不重复建（这里用 IF NOT EXISTS 兜底）
-- ----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_crm_approval_biz_type ON fe_crm_approval (biz_type);

COMMIT;
