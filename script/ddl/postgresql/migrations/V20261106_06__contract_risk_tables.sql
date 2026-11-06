-- ============================================================
-- 20261106-chenweihua 合同风险预警域（WP02，Tab9）三张表
-- 1. sys_contract_risk：风险主表。level 不建列同义词——「风险值」由服务端
--    probability*impact 现算并按阈值 20/15/10 推导 level（阈值只存一处：
--    SysContractRiskAppService），库里只落 risk_value 派生列供列表排序/统计；
--    码值中文名不建列（见规范铁律 5），由 AppService 字典翻译。
-- 2. sys_contract_risk_rule：自动识别规则表。notify_users 存 JSON 串（用户ID数组），
--    前端负责序列化；enable 用 varchar(2)（0-停用 1-启用），与全库风格一致。
-- 3. sys_contract_risk_case：风险案例库（辅助识别参考），use_count 供案例热度排序。
-- 公共列（tenant_id/del_flag/create_by/create_time/update_by/update_time/remark）
-- 与 V20261104_07 范式一致，del_flag 为 varchar(2)。
-- 迁移号说明：V20261106_01–05 已被 okr/info/im/file_manager 占用并 applied，
-- 本批按方案 §3.1 号段整体 +5 顺延（risk=06、dispute=07、stamp=08…audit=22、seed=23）。
-- ============================================================

-- 风险主表
CREATE TABLE IF NOT EXISTS public.sys_contract_risk (
    id bigint NOT NULL,
    contract_id bigint,
    title character varying(200),
    category character varying(50),
    level character varying(20),
    probability integer,
    impact integer,
    risk_value numeric(10,2),
    description text,
    response text,
    status character varying(20),
    handler_id bigint,
    handler_name character varying(64),
    due_date date,
    resolve_date date,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_risk PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_risk_contract ON public.sys_contract_risk USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_risk IS '合同风险预警表';
COMMENT ON COLUMN public.sys_contract_risk.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_risk.contract_id IS '所属合同ID（sys_contract_info.id）';
COMMENT ON COLUMN public.sys_contract_risk.title IS '风险标题';
COMMENT ON COLUMN public.sys_contract_risk.category IS '风险类别：amount-金额风险，deadline-期限风险，compliance-合规风险，performance-履约风险，credit-信用风险';
COMMENT ON COLUMN public.sys_contract_risk.level IS '风险等级：low-低，medium-中，high-高，extreme-极高（服务端按risk_value阈值推导）';
COMMENT ON COLUMN public.sys_contract_risk.probability IS '可能性评分 1-5';
COMMENT ON COLUMN public.sys_contract_risk.impact IS '影响程度评分 1-5';
COMMENT ON COLUMN public.sys_contract_risk.risk_value IS '风险值=probability*impact（服务端计算落库）';
COMMENT ON COLUMN public.sys_contract_risk.description IS '风险描述';
COMMENT ON COLUMN public.sys_contract_risk.response IS '应对方案';
COMMENT ON COLUMN public.sys_contract_risk.status IS '处理状态：pending-待处理，handling-处理中，assessed-已评估，resolved-已解决，closed-已关闭';
COMMENT ON COLUMN public.sys_contract_risk.handler_id IS '责任人ID';
COMMENT ON COLUMN public.sys_contract_risk.handler_name IS '责任人名称';
COMMENT ON COLUMN public.sys_contract_risk.due_date IS '截止日期';
COMMENT ON COLUMN public.sys_contract_risk.resolve_date IS '解决日期';
COMMENT ON COLUMN public.sys_contract_risk.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- 自动识别规则表
CREATE TABLE IF NOT EXISTS public.sys_contract_risk_rule (
    id bigint NOT NULL,
    rule_name character varying(200),
    category character varying(50),
    condition_type character varying(20),
    threshold_days integer,
    threshold_amount numeric(18,2),
    level character varying(20),
    notify_users text,
    enable character varying(2),
    description text,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_risk_rule PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_risk_rule_enable ON public.sys_contract_risk_rule USING btree (enable, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_risk_rule_category ON public.sys_contract_risk_rule USING btree (category, del_flag);

COMMENT ON TABLE public.sys_contract_risk_rule IS '合同风险自动识别规则表';
COMMENT ON COLUMN public.sys_contract_risk_rule.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_risk_rule.rule_name IS '规则名称';
COMMENT ON COLUMN public.sys_contract_risk_rule.category IS '命中后生成的风险类别：amount|deadline|compliance|performance|credit';
COMMENT ON COLUMN public.sys_contract_risk_rule.condition_type IS '条件类型：expire_days-临期天数，overdue-逾期，amount_ratio-金额比例，manual-人工';
COMMENT ON COLUMN public.sys_contract_risk_rule.threshold_days IS '阈值天数（expire_days/overdue 用）';
COMMENT ON COLUMN public.sys_contract_risk_rule.threshold_amount IS '阈值金额（amount_ratio 用）';
COMMENT ON COLUMN public.sys_contract_risk_rule.level IS '命中后生成的风险等级：low|medium|high|extreme';
COMMENT ON COLUMN public.sys_contract_risk_rule.notify_users IS '通知人员（用户ID数组 JSON 串）';
COMMENT ON COLUMN public.sys_contract_risk_rule.enable IS '启用：0-停用，1-启用';
COMMENT ON COLUMN public.sys_contract_risk_rule.description IS '规则说明';
COMMENT ON COLUMN public.sys_contract_risk_rule.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- 风险案例库表
CREATE TABLE IF NOT EXISTS public.sys_contract_risk_case (
    id bigint NOT NULL,
    case_no character varying(64),
    title character varying(200),
    category character varying(50),
    level character varying(20),
    description text,
    handling text,
    lesson text,
    use_count integer DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_risk_case PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_risk_case_category ON public.sys_contract_risk_case USING btree (category, del_flag);

COMMENT ON TABLE public.sys_contract_risk_case IS '风控案例库表（辅助识别参考）';
COMMENT ON COLUMN public.sys_contract_risk_case.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_risk_case.case_no IS '案例编号';
COMMENT ON COLUMN public.sys_contract_risk_case.title IS '案例标题';
COMMENT ON COLUMN public.sys_contract_risk_case.category IS '风险类别：amount|deadline|compliance|performance|credit';
COMMENT ON COLUMN public.sys_contract_risk_case.level IS '风险等级：low|medium|high|extreme';
COMMENT ON COLUMN public.sys_contract_risk_case.description IS '案例描述';
COMMENT ON COLUMN public.sys_contract_risk_case.handling IS '处置过程';
COMMENT ON COLUMN public.sys_contract_risk_case.lesson IS '经验教训';
COMMENT ON COLUMN public.sys_contract_risk_case.use_count IS '被引用次数';
COMMENT ON COLUMN public.sys_contract_risk_case.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';