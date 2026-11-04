-- ============================================================
-- 20261104-chenweihua 合同管理模块后端落地
-- 1. 新建付款计划表 sys_contract_plan：前端 PaymentPlanItem 与新建合同表单
--    的 paymentPlanList 需要随合同一起保存/回显，存量库无对应表，故新建；
--    列名与 PaymentPlanItem 字段一一对应，避免任何映射层转换。
-- 2. sys_contract_info 补齐「提醒设置」族列：新建合同页的提醒设置是一组扁平
--    字段（提前提醒/超期提醒/质保提醒/收付款提醒/验收提醒），若另立提醒表则
--    每次详情都要 join + 逐类型 upsert，平铺到主表可省掉一次查询与一段循环写库。
--    存量 sys_contract_reminder 表保持不动（无数据、无引用）。
-- 3. task_time / quality_start_date 用 date 而非 timestamp：前端两处日期控件
--    （NDatePicker formatted-value）均以 yyyy-MM-dd 纯日期往返，后端 Jackson 已
--    把 LocalDate 全局配成 yyyy-MM-dd，用 date + LocalDate 可零转换直连，
--    避免 LocalDateTime 的 yyyy-MM-dd HH:mm:ss 模式把时间部分泄漏到表单里。
-- ============================================================

-- 付款计划表
CREATE TABLE IF NOT EXISTS public.sys_contract_plan (
    id bigint NOT NULL,
    contract_id bigint,
    batch_no integer,
    sequence_no integer,
    ratio numeric(10,2),
    amount numeric(18,2),
    condition character varying(500),
    payment_method character varying(50),
    acceptance_standard character varying(500),
    settlement_method character varying(50),
    account_period character varying(50),
    task_time date,
    reminder character varying(10),
    remarks character varying(500),
    status character varying(10) DEFAULT '0'::character varying,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_plan PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_plan_contract ON public.sys_contract_plan USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_plan IS '合同付款（收款）计划表';
COMMENT ON COLUMN public.sys_contract_plan.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_plan.contract_id IS '所属合同ID（sys_contract_info.id）';
COMMENT ON COLUMN public.sys_contract_plan.batch_no IS '总批次';
COMMENT ON COLUMN public.sys_contract_plan.sequence_no IS '第几批次';
COMMENT ON COLUMN public.sys_contract_plan.ratio IS '付款比例（%）';
COMMENT ON COLUMN public.sys_contract_plan.amount IS '付款金额';
COMMENT ON COLUMN public.sys_contract_plan.condition IS '付款条件';
COMMENT ON COLUMN public.sys_contract_plan.payment_method IS '付款方式';
COMMENT ON COLUMN public.sys_contract_plan.acceptance_standard IS '验收标准';
COMMENT ON COLUMN public.sys_contract_plan.settlement_method IS '结算方式';
COMMENT ON COLUMN public.sys_contract_plan.account_period IS '账期';
COMMENT ON COLUMN public.sys_contract_plan.task_time IS '任务（计划）时间';
COMMENT ON COLUMN public.sys_contract_plan.reminder IS '付款提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN public.sys_contract_plan.remarks IS '计划备注';
COMMENT ON COLUMN public.sys_contract_plan.status IS '付款状态：0-未付款，1-部分付款，2-已付款';
COMMENT ON COLUMN public.sys_contract_plan.tenant_id IS '租户号';
COMMENT ON COLUMN public.sys_contract_plan.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';
COMMENT ON COLUMN public.sys_contract_plan.create_by IS '创建者';
COMMENT ON COLUMN public.sys_contract_plan.create_time IS '创建时间';
COMMENT ON COLUMN public.sys_contract_plan.update_by IS '更新者';
COMMENT ON COLUMN public.sys_contract_plan.update_time IS '更新时间';
COMMENT ON COLUMN public.sys_contract_plan.remark IS '备注';

-- 合同主表补齐提醒设置族列
ALTER TABLE public.sys_contract_info
    ADD COLUMN IF NOT EXISTS before_day integer,
    ADD COLUMN IF NOT EXISTS before_caution_member character varying(500),
    ADD COLUMN IF NOT EXISTS before_num character varying(50),
    ADD COLUMN IF NOT EXISTS out character varying(10),
    ADD COLUMN IF NOT EXISTS out_caution_member character varying(500),
    ADD COLUMN IF NOT EXISTS out_num character varying(50),
    ADD COLUMN IF NOT EXISTS quality character varying(10),
    ADD COLUMN IF NOT EXISTS quality_count integer,
    ADD COLUMN IF NOT EXISTS quality_unit character varying(20),
    ADD COLUMN IF NOT EXISTS quality_start_date date,
    ADD COLUMN IF NOT EXISTS quality_num integer,
    ADD COLUMN IF NOT EXISTS quality_member character varying(500),
    ADD COLUMN IF NOT EXISTS receipt character varying(10),
    ADD COLUMN IF NOT EXISTS verification character varying(10);

COMMENT ON COLUMN public.sys_contract_info.before_day IS '到期提前提醒天数';
COMMENT ON COLUMN public.sys_contract_info.before_caution_member IS '到期提醒人员（用户ID逗号分隔）';
COMMENT ON COLUMN public.sys_contract_info.before_num IS '到期提醒频次';
COMMENT ON COLUMN public.sys_contract_info.out IS '超期提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN public.sys_contract_info.out_caution_member IS '超期提醒人员（用户ID逗号分隔）';
COMMENT ON COLUMN public.sys_contract_info.out_num IS '超期提醒频次';
COMMENT ON COLUMN public.sys_contract_info.quality IS '质保提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN public.sys_contract_info.quality_count IS '质保期时长';
COMMENT ON COLUMN public.sys_contract_info.quality_unit IS '质保期单位：day-天，month-月，year-年';
COMMENT ON COLUMN public.sys_contract_info.quality_start_date IS '质保开始日期';
COMMENT ON COLUMN public.sys_contract_info.quality_num IS '质保提醒提前天数';
COMMENT ON COLUMN public.sys_contract_info.quality_member IS '质保提醒人员（用户ID逗号分隔）';
COMMENT ON COLUMN public.sys_contract_info.receipt IS '收付款提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN public.sys_contract_info.verification IS '验收提醒：0-不提醒，1-提醒';

-- 列表页高频过滤/排序字段：status 用于状态页签聚合，create_time 用于倒序分页
CREATE INDEX IF NOT EXISTS idx_sys_contract_info_status ON public.sys_contract_info USING btree (status, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_info_create_time ON public.sys_contract_info USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_sys_contract_member_contract ON public.sys_contract_member USING btree (contract_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_file_contract ON public.sys_contract_file USING btree (contract_id, del_flag);

-- 20261104-chenweihua related 放宽为 text：新建合同页把「关联数据」整段
-- JSON.stringify 后存进 related，多行关联（项目 + 子合同 + 附件引用）很容易超过
-- varchar(200)，插入会直接报 value too long。PostgreSQL 里 varchar→text 二进制兼容，
-- 不重写表、不取锁重扫，只改元数据。
ALTER TABLE public.sys_contract_info ALTER COLUMN related TYPE text;
