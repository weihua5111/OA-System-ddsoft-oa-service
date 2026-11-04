-- ============================================================
-- 20261104-chenweihua 合同六组子资源落库
--
-- 背景：前端 api.ts 早已声明 28 个子资源接口（发票/任务/工单/变更/结算/付款记录），
-- 但后端 0 个端点、数据库 0 张表，联调时这六块全部是「前端 mock 数据自娱自乐」。
-- 本脚本建 8 张表，把六组接口的数据真正接上。
--
-- 设计约定（与 V20261104_07 的 sys_contract_plan 完全一致）：
-- 1. 列名 = 前端 types.ts 里对应 interface 的 camelCase 字段的 snake_case，
--    一一对应到可以零映射：MyBatis-Plus 驼峰自动映射直接把实体当响应体返回，
--    不写 VO、不写 Convert，六组 28 个接口省掉两百多行同构翻译代码。
-- 2. typeName/statusName/priorityName 这类「码值对应的中文名」不建列。
--    中文名是码值的纯函数，入库就有两份真相（改了码值忘改名称，页面显示自相矛盾），
--    由后端按字典现算，前端 types.ts 里本来也有同一份 MAP。
-- 3. 日期列按前端控件的往返格式选型：
--    - 纯日期（invoiceDate/certifyDate/dueDate/settlementDate…）用 date + LocalDate，
--      全局 Jackson 已把 LocalDate 配成 yyyy-MM-dd，零转换直连；
--    - 带时刻（applyTime/expectTime/completeTime/paymentTime）用 timestamp + LocalDateTime。
-- 4. 每张表都带 contract_id 并建 (contract_id, del_flag) 复合索引：
--    六组的入口全部是「按合同ID取列表」，没有这个索引每次切 Tab 都是一次全表扫；
--    带上 del_flag 是因为 @TableLogic 会给每条查询自动追加 del_flag = '0'，
--    只建 contract_id 单列索引还得回表过滤。
-- 5. 删除一律走逻辑删（del_flag varchar '0'/'1'，与存量表同型，勿改成 int）。
-- 6. sys_contract_task_comment / sys_contract_change_diff 除父ID外也冗余 contract_id：
--    删合同时按 contract_id 一条 UPDATE 清干净，不必先查任务ID再 IN 删除，
--    省一次往返，也不会因为分页漏删留下孤儿行。
-- ============================================================

-- ------------------------------------------------------------
-- 1. 合同发票
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_invoice (
    id bigint NOT NULL,
    contract_id bigint,
    type character varying(10) NOT NULL DEFAULT 'issue'::character varying,
    invoice_type character varying(20) NOT NULL DEFAULT 'special'::character varying,
    title character varying(300),
    tax_rate numeric(6, 2),
    amount numeric(18, 2),
    tax_amount numeric(18, 2),
    invoice_no character varying(64),
    invoice_date date,
    certify_status character varying(20) NOT NULL DEFAULT 'pending'::character varying,
    certify_date date,
    red_flushed boolean NOT NULL DEFAULT false,
    red_flush_date date,
    status character varying(20) NOT NULL DEFAULT 'pending'::character varying,
    remark character varying(500),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_invoice PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_invoice_contract ON public.sys_contract_invoice USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_invoice IS '合同发票表（前端 InvoiceItem）';
COMMENT ON COLUMN public.sys_contract_invoice.contract_id IS '所属合同ID（sys_contract_info.id）';
COMMENT ON COLUMN public.sys_contract_invoice.type IS '发票方向：issue-开票，receive-收票';
COMMENT ON COLUMN public.sys_contract_invoice.invoice_type IS '发票种类：special-专票，normal-普票';
COMMENT ON COLUMN public.sys_contract_invoice.title IS '发票抬头';
COMMENT ON COLUMN public.sys_contract_invoice.tax_rate IS '税率（%），numeric 存两位小数够用';
COMMENT ON COLUMN public.sys_contract_invoice.amount IS '不含税金额';
COMMENT ON COLUMN public.sys_contract_invoice.tax_amount IS '税额';
COMMENT ON COLUMN public.sys_contract_invoice.invoice_no IS '发票号码';
COMMENT ON COLUMN public.sys_contract_invoice.invoice_date IS '开票日期';
COMMENT ON COLUMN public.sys_contract_invoice.certify_status IS '认证状态：pending-待认证，certified-已认证，rejected-认证失败';
COMMENT ON COLUMN public.sys_contract_invoice.certify_date IS '认证日期';
COMMENT ON COLUMN public.sys_contract_invoice.red_flushed IS '是否红冲：前端传 boolean，这里用 boolean 列，不做 0/1 转换';
COMMENT ON COLUMN public.sys_contract_invoice.red_flush_date IS '红冲日期';
COMMENT ON COLUMN public.sys_contract_invoice.status IS '发票状态：pending-待处理，completed-已完成';
COMMENT ON COLUMN public.sys_contract_invoice.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- ------------------------------------------------------------
-- 2. 合同任务
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_task (
    id bigint NOT NULL,
    contract_id bigint,
    title character varying(300) NOT NULL,
    description character varying(2000),
    status character varying(20) NOT NULL DEFAULT 'pending'::character varying,
    priority character varying(10) NOT NULL DEFAULT 'medium'::character varying,
    assignee_id bigint,
    assignee_name character varying(64),
    assignee_avatar character varying(500),
    due_date date,
    start_date date,
    completed_date date,
    progress integer NOT NULL DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_task PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_task_contract ON public.sys_contract_task USING btree (contract_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_task_assignee ON public.sys_contract_task USING btree (assignee_id, status);

COMMENT ON TABLE public.sys_contract_task IS '合同任务表（前端 TaskItem）';
COMMENT ON COLUMN public.sys_contract_task.status IS '任务状态：pending/processing/completed/cancelled';
COMMENT ON COLUMN public.sys_contract_task.priority IS '优先级：low/medium/high/urgent';
COMMENT ON COLUMN public.sys_contract_task.assignee_name IS '负责人姓名快照：选人时一并存，列表不必再 join 用户表（六组列表都是按合同取全量，join 一次就多一次往返）';
COMMENT ON COLUMN public.sys_contract_task.due_date IS '截止日期';
COMMENT ON COLUMN public.sys_contract_task.completed_date IS '实际完成日期：status 置 completed 时由后端写，前端不用传';
COMMENT ON COLUMN public.sys_contract_task.progress IS '进度百分比 0-100';
COMMENT ON COLUMN public.sys_contract_task.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- ------------------------------------------------------------
-- 3. 合同任务评论
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_task_comment (
    id bigint NOT NULL,
    task_id bigint NOT NULL,
    contract_id bigint,
    content character varying(2000) NOT NULL,
    user_id bigint,
    user_name character varying(64),
    user_avatar character varying(500),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_task_comment PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_task_comment_task ON public.sys_contract_task_comment USING btree (task_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_task_comment_contract ON public.sys_contract_task_comment USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_task_comment IS '合同任务评论表（前端 TaskComment）';
COMMENT ON COLUMN public.sys_contract_task_comment.task_id IS '所属任务ID（sys_contract_task.id）';
COMMENT ON COLUMN public.sys_contract_task_comment.contract_id IS '冗余合同ID：删合同一条 UPDATE 清干净，不必先查任务ID再 IN';
COMMENT ON COLUMN public.sys_contract_task_comment.user_name IS '评论人姓名快照';

-- ------------------------------------------------------------
-- 4. 合同工单
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_work_order (
    id bigint NOT NULL,
    contract_id bigint,
    title character varying(300) NOT NULL,
    type character varying(30) NOT NULL DEFAULT 'consult'::character varying,
    description character varying(2000),
    status character varying(20) NOT NULL DEFAULT 'created'::character varying,
    priority character varying(10) NOT NULL DEFAULT 'medium'::character varying,
    requester_id bigint,
    requester_name character varying(64),
    handler_id bigint,
    handler_name character varying(64),
    handler_avatar character varying(500),
    expect_time timestamp without time zone,
    complete_time timestamp without time zone,
    satisfaction_score integer,
    satisfaction_comment character varying(500),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_work_order PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_work_order_contract ON public.sys_contract_work_order USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_work_order IS '合同工单表（前端 WorkOrderItem）';
COMMENT ON COLUMN public.sys_contract_work_order.type IS '工单类型：consult/issue/change/complaint/other';
COMMENT ON COLUMN public.sys_contract_work_order.status IS '工单状态：created/assigned/processing/completed/closed/cancelled';
COMMENT ON COLUMN public.sys_contract_work_order.priority IS '优先级：low/medium/high/urgent';
COMMENT ON COLUMN public.sys_contract_work_order.satisfaction_score IS '满意度评分 1-5，由 POST /workOrder/{id}/evaluate 写入';
COMMENT ON COLUMN public.sys_contract_work_order.satisfaction_comment IS '满意度评价内容';
COMMENT ON COLUMN public.sys_contract_work_order.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- 注：前端 WorkOrderItem.slaOverdue 不建列。它是 expect_time + status 的纯函数
-- （过了期望时间且未完成/未关闭即超时），入库就有第二个真相，且要么写时算、
-- 要么靠定时任务刷，两种都比读时算多一套会失同步的状态。由后端取列表后用一行代码算出。

-- ------------------------------------------------------------
-- 5. 合同变更单
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_change (
    id bigint NOT NULL,
    contract_id bigint,
    change_no character varying(64),
    change_type character varying(20) NOT NULL DEFAULT 'amount'::character varying,
    title character varying(300) NOT NULL,
    content character varying(2000),
    reason character varying(1000),
    original_value character varying(1000),
    new_value character varying(1000),
    amount_change numeric(18, 2),
    status character varying(20) NOT NULL DEFAULT 'draft'::character varying,
    applicant_id bigint,
    applicant_name character varying(64),
    apply_time timestamp without time zone,
    approver_id bigint,
    approver_name character varying(64),
    approve_time timestamp without time zone,
    approve_comment character varying(500),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_change PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_change_contract ON public.sys_contract_change USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_change IS '合同变更申请表（前端 ChangeItem）';
COMMENT ON COLUMN public.sys_contract_change.change_no IS '变更单号：BG+yyyyMMdd+3位流水，同合同编号一样在生成时跳过已占用号';
COMMENT ON COLUMN public.sys_contract_change.change_type IS '变更类型：amount/period/term/party/other';
COMMENT ON COLUMN public.sys_contract_change.status IS '变更状态：draft-草稿，pending-待审，approved-通过，rejected-驳回';
COMMENT ON COLUMN public.sys_contract_change.applicant_id IS '申请人ID：提交变更时取登录态，不采信前端传值，否则可以冒充他人申请';
COMMENT ON COLUMN public.sys_contract_change.amount_change IS '金额变更额：可为负（减额）';
COMMENT ON COLUMN public.sys_contract_change.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- ------------------------------------------------------------
-- 6. 合同变更字段差异
--    前端 GET /change/detail/{id} 要返回 diffList，用于「原值 → 新值」并排展示
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_change_diff (
    id bigint NOT NULL,
    change_id bigint NOT NULL,
    contract_id bigint,
    field character varying(64) NOT NULL,
    field_name character varying(64),
    old_value character varying(1000),
    new_value character varying(1000),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_change_diff PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_change_diff_change ON public.sys_contract_change_diff USING btree (change_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_change_diff_contract ON public.sys_contract_change_diff USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_change_diff IS '合同变更差异表（前端 ChangeDiff）';
COMMENT ON COLUMN public.sys_contract_change_diff.field IS '字段英文名（field 在 PostgreSQL 是非保留字，可作裸列名，MyBatis-Plus 不加引号也能跑）';
COMMENT ON COLUMN public.sys_contract_change_diff.field_name IS '字段中文名，展示用';
COMMENT ON COLUMN public.sys_contract_change_diff.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- ------------------------------------------------------------
-- 7. 合同结算单
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_settlement (
    id bigint NOT NULL,
    contract_id bigint,
    settlement_no character varying(64),
    settlement_type character varying(20) NOT NULL DEFAULT 'final'::character varying,
    amount numeric(18, 2),
    tax_amount numeric(18, 2),
    tax_rate numeric(6, 2),
    settlement_date date,
    settlement_method character varying(50),
    basis character varying(1000),
    status character varying(20) NOT NULL DEFAULT 'draft'::character varying,
    applicant_id bigint,
    applicant_name character varying(64),
    apply_time timestamp without time zone,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_settlement PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_settlement_contract ON public.sys_contract_settlement USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_settlement IS '合同结算表（前端 ContractSettlementItem）';
COMMENT ON COLUMN public.sys_contract_settlement.settlement_no IS '结算单号：JS+yyyyMMdd+3位流水';
COMMENT ON COLUMN public.sys_contract_settlement.settlement_type IS '结算类型：final-最终结算，partial-部分结算';
COMMENT ON COLUMN public.sys_contract_settlement.status IS '结算状态：draft/pending/approved/rejected/completed/cancelled';
COMMENT ON COLUMN public.sys_contract_settlement.basis IS '结算依据（验收单号、计量说明等）';
COMMENT ON COLUMN public.sys_contract_settlement.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- ------------------------------------------------------------
-- 8. 合同收付款记录
--    与 sys_contract_plan 的区别：plan 是「应收/应付哪几期」，record 是「实际到账/付出的流水」，
--    二者维度不同不能合表；前端 PaymentTab 也是两个 Tab 分开维护。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.sys_contract_payment_record (
    id bigint NOT NULL,
    contract_id bigint,
    plan_id bigint,
    amount numeric(18, 2),
    payment_time timestamp without time zone,
    payment_method character varying(50),
    payer character varying(200),
    payee character varying(200),
    remarks character varying(500),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_payment_record PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_pay_record_contract ON public.sys_contract_payment_record USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_payment_record IS '合同收付款记录表（前端 PaymentRecord）';
COMMENT ON COLUMN public.sys_contract_payment_record.plan_id IS '关联的付款计划批次（sys_contract_plan.id），可为空：手工补录的流水不一定对应某一期计划';
COMMENT ON COLUMN public.sys_contract_payment_record.payment_time IS '实际收付时间：前端传 yyyy-MM-dd HH:mm:ss，全局 Jackson 按该格式反序列化';
COMMENT ON COLUMN public.sys_contract_payment_record.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';
