-- ============================================================
-- 20261106-chenweihua 纠纷案件域（WP03，Tab23）三张表
-- 1. sys_contract_dispute：纠纷主表。involved_parties 存 JSON 串（当事人数组），
--    dispute_type/case_status/current_stage 码值中文名不建列（规范铁律 5），
--    由 AppService 字典翻译；dispute_no 与全库单号范式一致（LF+yyyyMMdd+3位）。
-- 2. sys_contract_evidence：证据表，按 dispute_id 归属；（contract_id 冗余一份
--    便于按合同维度审计与级联删除，与 progress 同思路）。
-- 3. sys_contract_case_progress：案件进度表，按 dispute_id 归属。
-- 公共列（tenant_id/del_flag/create_by/create_time/update_by/update_time/remark）
-- 与 V20261104_07 范式一致，del_flag 为 varchar(2)。
-- 迁移号说明：V20261106_01–05 已被 okr/info/im/file_manager 占用并 applied，
-- 本批按方案 §3.1 号段整体 +5 顺延（risk=06、dispute=07、stamp=08…audit=22、seed=23）。
-- ============================================================

-- 纠纷主表
CREATE TABLE IF NOT EXISTS public.sys_contract_dispute (
    id bigint NOT NULL,
    contract_id bigint,
    dispute_no character varying(40),
    dispute_type character varying(20),
    dispute_reason text,
    dispute_amount numeric(18,2),
    involved_parties text,
    case_status character varying(20),
    current_stage character varying(20),
    court_or_arbitration character varying(200),
    case_number character varying(80),
    filing_date date,
    hearing_date date,
    handler_id bigint,
    handler_name character varying(64),
    lawyer character varying(64),
    lawyer_fee numeric(18,2),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_dispute PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_dispute_contract ON public.sys_contract_dispute USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_dispute IS '合同纠纷案件表';
COMMENT ON COLUMN public.sys_contract_dispute.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_dispute.contract_id IS '所属合同ID（sys_contract_info.id）';
COMMENT ON COLUMN public.sys_contract_dispute.dispute_no IS '纠纷编号（LF+yyyyMMdd+3位）';
COMMENT ON COLUMN public.sys_contract_dispute.dispute_type IS '纠纷类型：negotiation-协商，litigation-诉讼，arbitration-仲裁，mediation-调解，other-其他';
COMMENT ON COLUMN public.sys_contract_dispute.dispute_reason IS '争议事由';
COMMENT ON COLUMN public.sys_contract_dispute.dispute_amount IS '争议金额';
COMMENT ON COLUMN public.sys_contract_dispute.involved_parties IS '涉及当事人（JSON串）';
COMMENT ON COLUMN public.sys_contract_dispute.case_status IS '案件状态：negotiating-协商中，litigating-诉讼中，arbitrating-仲裁中，closed-已结案，withdrawn-已撤案';
COMMENT ON COLUMN public.sys_contract_dispute.current_stage IS '当前阶段：filing-立案，hearing-开庭，judgment-判决，execution-执行，closed-结案';
COMMENT ON COLUMN public.sys_contract_dispute.court_or_arbitration IS '法院/仲裁机构';
COMMENT ON COLUMN public.sys_contract_dispute.case_number IS '案号';
COMMENT ON COLUMN public.sys_contract_dispute.filing_date IS '立案日期';
COMMENT ON COLUMN public.sys_contract_dispute.hearing_date IS '开庭日期';
COMMENT ON COLUMN public.sys_contract_dispute.handler_id IS '经办人ID';
COMMENT ON COLUMN public.sys_contract_dispute.handler_name IS '经办人名称';
COMMENT ON COLUMN public.sys_contract_dispute.lawyer IS '代理律师';
COMMENT ON COLUMN public.sys_contract_dispute.lawyer_fee IS '律师费';
COMMENT ON COLUMN public.sys_contract_dispute.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- 证据表
CREATE TABLE IF NOT EXISTS public.sys_contract_evidence (
    id bigint NOT NULL,
    dispute_id bigint,
    contract_id bigint,
    evidence_name character varying(200),
    evidence_type character varying(20),
    description text,
    file_path character varying(500),
    file_name character varying(200),
    file_size bigint,
    is_key_evidence boolean DEFAULT false,
    uploader_id bigint,
    uploader_name character varying(64),
    upload_date date,
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_evidence PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_evidence_dispute ON public.sys_contract_evidence USING btree (dispute_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_evidence_contract ON public.sys_contract_evidence USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_evidence IS '纠纷证据表';
COMMENT ON COLUMN public.sys_contract_evidence.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_evidence.dispute_id IS '所属纠纷ID（sys_contract_dispute.id）';
COMMENT ON COLUMN public.sys_contract_evidence.contract_id IS '所属合同ID（冗余，便于按合同维度审计与级联删除）';
COMMENT ON COLUMN public.sys_contract_evidence.evidence_name IS '证据名称';
COMMENT ON COLUMN public.sys_contract_evidence.evidence_type IS '证据类型：contract-合同，letter-函件，invoice-票据，photo-照片，record-记录，other-其他';
COMMENT ON COLUMN public.sys_contract_evidence.description IS '证据说明';
COMMENT ON COLUMN public.sys_contract_evidence.file_path IS '文件路径';
COMMENT ON COLUMN public.sys_contract_evidence.file_name IS '原始文件名';
COMMENT ON COLUMN public.sys_contract_evidence.file_size IS '文件大小（字节）';
COMMENT ON COLUMN public.sys_contract_evidence.is_key_evidence IS '是否关键证据';
COMMENT ON COLUMN public.sys_contract_evidence.uploader_id IS '上传人ID';
COMMENT ON COLUMN public.sys_contract_evidence.uploader_name IS '上传人名称';
COMMENT ON COLUMN public.sys_contract_evidence.upload_date IS '上传日期';
COMMENT ON COLUMN public.sys_contract_evidence.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';

-- 案件进度表
CREATE TABLE IF NOT EXISTS public.sys_contract_case_progress (
    id bigint NOT NULL,
    dispute_id bigint,
    contract_id bigint,
    stage character varying(50),
    progress_date date,
    progress_content text,
    progress_result text,
    next_step text,
    operator_id bigint,
    operator_name character varying(64),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    remark character varying(500),
    CONSTRAINT pk_sys_contract_case_progress PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_case_progress_dispute ON public.sys_contract_case_progress USING btree (dispute_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_case_progress_contract ON public.sys_contract_case_progress USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_case_progress IS '纠纷案件进度表';
COMMENT ON COLUMN public.sys_contract_case_progress.id IS '主键（雪花ID）';
COMMENT ON COLUMN public.sys_contract_case_progress.dispute_id IS '所属纠纷ID（sys_contract_dispute.id）';
COMMENT ON COLUMN public.sys_contract_case_progress.contract_id IS '所属合同ID（冗余，便于按合同维度审计与级联删除）';
COMMENT ON COLUMN public.sys_contract_case_progress.stage IS '所处阶段（与纠纷主表 current_stage 同码值）';
COMMENT ON COLUMN public.sys_contract_case_progress.progress_date IS '进度日期';
COMMENT ON COLUMN public.sys_contract_case_progress.progress_content IS '进度内容';
COMMENT ON COLUMN public.sys_contract_case_progress.progress_result IS '进展结果';
COMMENT ON COLUMN public.sys_contract_case_progress.next_step IS '下一步计划';
COMMENT ON COLUMN public.sys_contract_case_progress.operator_id IS '经办人ID';
COMMENT ON COLUMN public.sys_contract_case_progress.operator_name IS '经办人名称';
COMMENT ON COLUMN public.sys_contract_case_progress.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';