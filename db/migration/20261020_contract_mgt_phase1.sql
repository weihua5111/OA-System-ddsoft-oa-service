-- ============================================================
-- 合同管理一期：台账扩展字段 + 用印登记表（纯新增，不改动既有业务）
-- 范围：合同台账 CRUD / 签署终止 / 用印登记 / 收付计划(复用 fe_oa_contract_plan) / 到期逾期
-- 说明：
--   1. 主表 fe_oa_contract 仅 ALTER 追加一期字段，不重排、不删除任何既有列。
--   2. 仅新建一张用印表 fe_oa_contract_seal；收付计划复用 fe_oa_contract_plan，操作日志复用 fe_oa_contract_log。
--   3. tenant_id 由全局租户插件填充，实现无需声明；del_flag='0' 为未删除。
--   4. 幂等：可重复执行。
-- 对应后端：flowengine-community 的 ContractMgt* 系列（独立前缀 /fe/oa-c/mgt-contract）。
-- ============================================================

-- ---------- 1. 主表 fe_oa_contract 追加一期字段 ----------
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS our_party              varchar(200);
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS counterparty_contact    varchar(100);
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS counterparty_phone       varchar(30);
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS currency                varchar(10)  DEFAULT 'CNY';
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS payment_terms          varchar(200);
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS deposit_amount          numeric(15,2) DEFAULT 0;
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS warranty_months        integer DEFAULT 0;
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS seal_status           varchar(20) DEFAULT 'none';
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS risk_level            varchar(10) DEFAULT 'low';
ALTER TABLE public.fe_oa_contract ADD COLUMN IF NOT EXISTS archive_status        varchar(20) DEFAULT 'unfiled';

-- ---------- 2. 用印登记表 ----------
CREATE SEQUENCE IF NOT EXISTS public.seq_fe_oa_contract_seal
    START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;

CREATE TABLE IF NOT EXISTS public.fe_oa_contract_seal (
    id              bigint DEFAULT nextval('public.seq_fe_oa_contract_seal'::regclass) NOT NULL,
    contract_id     bigint NOT NULL,
    seal_type       varchar(20)  NOT NULL,   -- official公章/contract合同章/legal法人章/finance财务章/electronic电子章
    seal_name       varchar(100),
    copies          integer DEFAULT 1,
    purpose         varchar(300),
    applicant       varchar(64),
    applicant_name  varchar(100),
    custodian       varchar(64),
    custodian_name  varchar(100),
    apply_time      timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
    seal_time       timestamp(3) without time zone,
    scene_photo_url varchar(500),
    status          varchar(20) DEFAULT 'pending',  -- pending待用印/sealed已用印
    remark          text,
    create_by       varchar(64) DEFAULT ''::character varying,
    create_time      timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by       varchar(64) DEFAULT ''::character varying,
    update_time      timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag        char(1) DEFAULT '0'::bpchar,
    tenant_id       varchar(20) DEFAULT '000000'::character varying NOT NULL
);

ALTER SEQUENCE public.seq_fe_oa_contract_seal OWNED BY public.fe_oa_contract_seal.id;

-- ---------- 3. 索引（新增查询条件必须带索引） ----------
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_status_end   ON public.fe_oa_contract (status, end_date);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_no            ON public.fe_oa_contract (contract_no);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_party_b       ON public.fe_oa_contract (party_b);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_seal_contract  ON public.fe_oa_contract_seal (contract_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_plan_cid_status ON public.fe_oa_contract_plan (contract_id, status, plan_date);
