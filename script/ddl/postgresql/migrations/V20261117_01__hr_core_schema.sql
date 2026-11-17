-- ============================================================================
-- V20261117_01 人事管理 · 核心域 schema（20261117-chenweihua）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b0-t2-brief.md
--   字段口径：D:\dev\oa-web\src\types\api\hr\core.ts（HrEmployee 是 sys_user 投影，不建表；
--   HrDept/HrPost 是 sys_dept/sys_post 投影，不建表）。
-- 目标库  ：PostgreSQL @ localhost:5432 / db=postgres
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN。无外键（照 partner 口径）。
--
-- 口径（照 V20261115_09__partner_core.sql，差异处刻意注明）：
--   1. JSON 整块读写一律 text 列（checklist/attachments/types/before_data/after_data/
--      handover/tags），不是 jsonb；
--   2. create_by / update_by 是 varchar(64) 登录账号字符串；
--   3. boolean 字段（done/handled/enabled）用 PG boolean，MyBatis 直接映射 Boolean；
--   4. 唯一索引一律部分索引 WHERE del_flag='0'（逻辑删后可复用）；查询索引同样收敛 del_flag='0'。
--   5. 乐观锁列名 revision（b0-t2 简报明确命名；partner 域为 version，此处从简报）。
--
-- 公共列：id int8 雪花（应用生成）/ del_flag char(1) '0' / revision int4 0 /
--   tenant_id varchar(20) '000000' / create_by varchar(64) / create_time /
--   update_by varchar(64) / update_time / remark varchar(500)。
-- 单据审批字段统一（6 张单据表）：approval_status varchar(20) 'draft' /
--   process_instance_id varchar(64) / approved_by varchar(64) / approved_time /
--   approval_comment varchar(500)。契约 HrDocBase.status 映射 approval_status 列。
-- 金额 numeric(18,2) 单位元（前端 seed 口径 4000~）；日期 date；时间戳 timestamp。
-- 保留字规避：before/after → before_value/after_value、before_data/after_data；
--   by → follow_by；time/text → follow_time/content（COMMENT 注明契约映射）。
-- 本脚本 21 表：hr_job_level / hr_headcount / hr_headcount_log / hr_onboarding /
--   hr_regularization / hr_transfer / hr_offboarding / hr_handover_item / hr_contract /
--   hr_reward_punishment / hr_certificate / hr_talent / hr_talent_follow / hr_blacklist /
--   hr_change_log / hr_reminder / hr_reminder_rule / hr_education / hr_work_exp /
--   hr_family / hr_salary_history。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、职级
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_job_level (
    id                  bigint        NOT NULL,
    code                varchar(64)   NOT NULL,
    name                varchar(64)   NOT NULL,
    sequence            varchar(32),
    salary_min          numeric(18,2),
    salary_max          numeric(18,2),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_job_level PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_job_level IS '人事职级';
COMMENT ON COLUMN hr_job_level.id IS '雪花 ID（应用层生成，字符串出参）';
COMMENT ON COLUMN hr_job_level.code IS '职级编码（未删除内唯一，部分索引）';
COMMENT ON COLUMN hr_job_level.name IS '职级名称';
COMMENT ON COLUMN hr_job_level.sequence IS '序列（中文枚举，前端逐字）：管理 / 专业 / 技术 / 操作';
COMMENT ON COLUMN hr_job_level.salary_min IS '薪资带宽下限（元/月）';
COMMENT ON COLUMN hr_job_level.salary_max IS '薪资带宽上限（元/月）';
COMMENT ON COLUMN hr_job_level.revision IS '乐观锁版本号（b0-t2 简报命名 revision；@Version 拦截器自动 +1）';
COMMENT ON COLUMN hr_job_level.create_by IS '创建人登录账号（varchar，照 partner 口径）';
COMMENT ON COLUMN hr_job_level.update_by IS '更新人登录账号';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_job_level_code ON hr_job_level (code) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 二、编制
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_headcount (
    id                  bigint        NOT NULL,
    dept_id             bigint        NOT NULL,
    post_id             bigint        NOT NULL,
    year                integer       NOT NULL,
    count               integer       NOT NULL DEFAULT 0,
    reason              varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_headcount PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_headcount IS '人事编制（部门×岗位×年度）';
COMMENT ON COLUMN hr_headcount.dept_id IS '部门 sys_dept.dept_id';
COMMENT ON COLUMN hr_headcount.post_id IS '岗位 sys_post.post_id';
COMMENT ON COLUMN hr_headcount.year IS '编制年度';
COMMENT ON COLUMN hr_headcount.count IS '编制人数';
COMMENT ON COLUMN hr_headcount.reason IS '编制说明/调整原因';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_headcount ON hr_headcount (dept_id, post_id, year) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_headcount_year ON hr_headcount (year) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 三、编制调整留痕（只写不改）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_headcount_log (
    id                  bigint        NOT NULL,
    headcount_id        bigint        NOT NULL,
    dept_id             bigint,
    post_id             bigint,
    year                integer,
    before_count        integer,
    after_count         integer,
    reason              varchar(500),
    operator            varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_headcount_log PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_headcount_log IS '编制调整留痕（只写不改）';
COMMENT ON COLUMN hr_headcount_log.headcount_id IS '所属编制 hr_headcount.id';
COMMENT ON COLUMN hr_headcount_log.dept_id IS '部门（冗余，编制删除后仍可追溯）';
COMMENT ON COLUMN hr_headcount_log.post_id IS '岗位（冗余）';
COMMENT ON COLUMN hr_headcount_log.year IS '编制年度（冗余）';
COMMENT ON COLUMN hr_headcount_log.before_count IS '调整前人数';
COMMENT ON COLUMN hr_headcount_log.after_count IS '调整后人数';
COMMENT ON COLUMN hr_headcount_log.reason IS '调整原因';
COMMENT ON COLUMN hr_headcount_log.operator IS '操作人姓名（展示用；登录账号在 create_by）';
COMMENT ON COLUMN hr_headcount_log.create_time IS '调整时间';

CREATE INDEX IF NOT EXISTS idx_hr_headcount_log_hc ON hr_headcount_log (headcount_id);
CREATE INDEX IF NOT EXISTS idx_hr_headcount_log_dim ON hr_headcount_log (dept_id, post_id, year);


-- ----------------------------------------------------------------------------
-- 四、入职单（单据审批字段统一）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_onboarding (
    id                  bigint        NOT NULL,
    candidate_id        bigint,
    name                varchar(64)   NOT NULL,
    phone               varchar(32),
    dept_id             bigint,
    post_id             bigint,
    level_id            bigint,
    planned_entry_date  date,
    employee_no         varchar(64),
    probation_months    integer,
    salary              numeric(18,2),
    checklist           text          NOT NULL DEFAULT '[]',
    attachments         text          NOT NULL DEFAULT '[]',
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_onboarding PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_onboarding IS '入职单';
COMMENT ON COLUMN hr_onboarding.candidate_id IS '候选人 id（招聘域，可空：直接录入）';
COMMENT ON COLUMN hr_onboarding.name IS '候选人姓名';
COMMENT ON COLUMN hr_onboarding.phone IS '联系电话';
COMMENT ON COLUMN hr_onboarding.dept_id IS '拟入职部门 sys_dept.dept_id';
COMMENT ON COLUMN hr_onboarding.post_id IS '拟入职岗位 sys_post.post_id';
COMMENT ON COLUMN hr_onboarding.level_id IS '拟定职级 hr_job_level.id';
COMMENT ON COLUMN hr_onboarding.planned_entry_date IS '拟入职日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_onboarding.employee_no IS '工号（生效时回填，唯一性由服务端收敛）';
COMMENT ON COLUMN hr_onboarding.probation_months IS '试用期月数';
COMMENT ON COLUMN hr_onboarding.salary IS '定薪（元/月）';
COMMENT ON COLUMN hr_onboarding.checklist IS '入职清单 JSON 文本 [{item, done, owner}]，整块读写';
COMMENT ON COLUMN hr_onboarding.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';
COMMENT ON COLUMN hr_onboarding.approval_status IS '单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';
COMMENT ON COLUMN hr_onboarding.process_instance_id IS '审批流程实例 id（审批预留，对接 Flowable 前恒空）';
COMMENT ON COLUMN hr_onboarding.approved_by IS '审批人';
COMMENT ON COLUMN hr_onboarding.approved_time IS '审批时间';
COMMENT ON COLUMN hr_onboarding.approval_comment IS '审批意见';

CREATE INDEX IF NOT EXISTS idx_hr_onboarding_candidate ON hr_onboarding (candidate_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_onboarding_dept      ON hr_onboarding (dept_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_onboarding_status    ON hr_onboarding (approval_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_onboarding_entry     ON hr_onboarding (planned_entry_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 五、转正单
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_regularization (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    regular_date        date,
    new_level_id        bigint,
    new_salary          numeric(18,2),
    summary             text,
    evaluation          text,
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_regularization PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_regularization IS '转正单';
COMMENT ON COLUMN hr_regularization.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_regularization.regular_date IS '转正日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_regularization.new_level_id IS '转正后职级 hr_job_level.id';
COMMENT ON COLUMN hr_regularization.new_salary IS '转正后薪资（元/月）';
COMMENT ON COLUMN hr_regularization.summary IS '试用期个人总结';
COMMENT ON COLUMN hr_regularization.evaluation IS '上级评价';
COMMENT ON COLUMN hr_regularization.approval_status IS '单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';

CREATE INDEX IF NOT EXISTS idx_hr_regularization_user   ON hr_regularization (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_regularization_status ON hr_regularization (approval_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_regularization_date   ON hr_regularization (regular_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 六、异动单
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_transfer (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    types               text          NOT NULL DEFAULT '[]',
    before_data         text,
    after_data          text,
    effect_date         date,
    reason              varchar(500),
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_transfer PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_transfer IS '异动单（调部门/调岗/调级/调薪/兼岗）';
COMMENT ON COLUMN hr_transfer.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_transfer.types IS '异动类型数组 JSON 文本：dept / post / level / salary / otherPost';
COMMENT ON COLUMN hr_transfer.before_data IS '异动前快照 JSON 文本 {deptId, postId, levelId, salary}（契约 before 字段，避开保留字）';
COMMENT ON COLUMN hr_transfer.after_data IS '异动后快照 JSON 文本 {deptId, postId, levelId, salary}（契约 after 字段）';
COMMENT ON COLUMN hr_transfer.effect_date IS '生效日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_transfer.reason IS '异动原因';
COMMENT ON COLUMN hr_transfer.approval_status IS '单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';

CREATE INDEX IF NOT EXISTS idx_hr_transfer_user   ON hr_transfer (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_transfer_status ON hr_transfer (approval_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_transfer_effect ON hr_transfer (effect_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 七、离职单
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_offboarding (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    type                varchar(32),
    last_work_date      date,
    reason              varchar(500),
    handover            text          NOT NULL DEFAULT '[]',
    settlement_days     integer,
    attachments         text          NOT NULL DEFAULT '[]',
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_offboarding PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_offboarding IS '离职单';
COMMENT ON COLUMN hr_offboarding.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_offboarding.type IS '离职类型（中文枚举，前端逐字）：主动辞职 / 协商解除 / 辞退 / 退休 / 合同到期不续';
COMMENT ON COLUMN hr_offboarding.last_work_date IS '最后工作日 yyyy-MM-dd';
COMMENT ON COLUMN hr_offboarding.reason IS '离职原因';
COMMENT ON COLUMN hr_offboarding.handover IS '交接清单 JSON 文本 [{item, owner, done}]，整块读写';
COMMENT ON COLUMN hr_offboarding.settlement_days IS '结算天数';
COMMENT ON COLUMN hr_offboarding.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';
COMMENT ON COLUMN hr_offboarding.approval_status IS '单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';

CREATE INDEX IF NOT EXISTS idx_hr_offboarding_user   ON hr_offboarding (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_offboarding_status ON hr_offboarding (approval_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_offboarding_last   ON hr_offboarding (last_work_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 八、交接项（离职单子表）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_handover_item (
    id                  bigint        NOT NULL,
    offboarding_id      bigint        NOT NULL,
    item                varchar(255),
    owner               varchar(64),
    done                boolean       NOT NULL DEFAULT false,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_handover_item PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_handover_item IS '离职交接项（离职单子表；整块快照另存 hr_offboarding.handover）';
COMMENT ON COLUMN hr_handover_item.offboarding_id IS '所属离职单 hr_offboarding.id';
COMMENT ON COLUMN hr_handover_item.item IS '交接事项';
COMMENT ON COLUMN hr_handover_item.owner IS '交接责任人姓名';
COMMENT ON COLUMN hr_handover_item.done IS '是否完成';

CREATE INDEX IF NOT EXISTS idx_hr_handover_item_offb ON hr_handover_item (offboarding_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 九、合同
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_contract (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    type                varchar(32),
    sign_date           date,
    start_date          date,
    end_date            date,
    sign_times          integer       NOT NULL DEFAULT 1,
    parent_id           bigint,
    contract_status     varchar(20)   NOT NULL DEFAULT 'active',
    attachments         text          NOT NULL DEFAULT '[]',
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_contract PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_contract IS '员工合同';
COMMENT ON COLUMN hr_contract.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_contract.type IS '合同类型（中文枚举，前端逐字）：劳动合同 / 劳务合同 / 实习协议 / 保密协议 / 竞业限制 / 培训服务期';
COMMENT ON COLUMN hr_contract.sign_date IS '签署日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_contract.start_date IS '合同起始日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_contract.end_date IS '合同到期日期 yyyy-MM-dd（到期提醒依据）';
COMMENT ON COLUMN hr_contract.sign_times IS '签订次数（第 N 次签订）';
COMMENT ON COLUMN hr_contract.parent_id IS '续签来源合同 hr_contract.id（首签为空）';
COMMENT ON COLUMN hr_contract.contract_status IS '合同状态：active 履行中 / expiring 临期 / expired 已到期 / terminated 已终止 / renewed 已续签';
COMMENT ON COLUMN hr_contract.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';
COMMENT ON COLUMN hr_contract.approval_status IS '单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';

CREATE INDEX IF NOT EXISTS idx_hr_contract_user   ON hr_contract (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_contract_end    ON hr_contract (end_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_contract_status ON hr_contract (contract_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_contract_parent ON hr_contract (parent_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_contract_appr   ON hr_contract (approval_status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十、奖惩
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_reward_punishment (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    kind                varchar(16),
    category            varchar(64),
    amount              numeric(18,2),
    level               varchar(32),
    reason              varchar(500),
    effect_date         date,
    attachments         text          NOT NULL DEFAULT '[]',
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_reward_punishment PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_reward_punishment IS '员工奖惩';
COMMENT ON COLUMN hr_reward_punishment.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_reward_punishment.kind IS '奖惩类别：reward 奖励 / punishment 惩处';
COMMENT ON COLUMN hr_reward_punishment.category IS '奖惩细类（嘉奖/记功/警告/记过等）';
COMMENT ON COLUMN hr_reward_punishment.amount IS '奖惩金额（元，惩处可为 0）';
COMMENT ON COLUMN hr_reward_punishment.level IS '奖惩等级';
COMMENT ON COLUMN hr_reward_punishment.reason IS '奖惩事由';
COMMENT ON COLUMN hr_reward_punishment.effect_date IS '生效日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_reward_punishment.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';
COMMENT ON COLUMN hr_reward_punishment.approval_status IS '单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';

CREATE INDEX IF NOT EXISTS idx_hr_rp_user   ON hr_reward_punishment (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_rp_kind   ON hr_reward_punishment (kind) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_rp_status ON hr_reward_punishment (approval_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_rp_effect ON hr_reward_punishment (effect_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十一、证照（非单据，无审批字段）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_certificate (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    type                varchar(64),
    cert_no             varchar(128),
    issuer              varchar(200),
    issue_date          date,
    expire_date         date,
    attachments         text          NOT NULL DEFAULT '[]',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_certificate PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_certificate IS '员工证照';
COMMENT ON COLUMN hr_certificate.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_certificate.type IS '证照类型（学历/学位/职业资格等）';
COMMENT ON COLUMN hr_certificate.cert_no IS '证书编号';
COMMENT ON COLUMN hr_certificate.issuer IS '发证机构';
COMMENT ON COLUMN hr_certificate.issue_date IS '发证日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_certificate.expire_date IS '到期日期 yyyy-MM-dd（到期提醒依据，长期有效为空）';
COMMENT ON COLUMN hr_certificate.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';

CREATE INDEX IF NOT EXISTS idx_hr_certificate_user   ON hr_certificate (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_certificate_expire ON hr_certificate (expire_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十二、人才库
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_talent (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    source              varchar(16)   NOT NULL DEFAULT 'candidate',
    user_id             bigint,
    tags                text          NOT NULL DEFAULT '[]',
    performance         varchar(32),
    potential           varchar(32),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_talent PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_talent IS '人才库';
COMMENT ON COLUMN hr_talent.name IS '人才姓名';
COMMENT ON COLUMN hr_talent.source IS '来源：internal 内部员工 / candidate 外部候选人';
COMMENT ON COLUMN hr_talent.user_id IS '内部员工 sys_user.user_id（外部候选人为空）';
COMMENT ON COLUMN hr_talent.tags IS '标签数组 JSON 文本，整块读写';
COMMENT ON COLUMN hr_talent.performance IS '绩效评级（如 A/B/C，可空）';
COMMENT ON COLUMN hr_talent.potential IS '潜力评级（如 高/中/低，可空）';

CREATE INDEX IF NOT EXISTS idx_hr_talent_user   ON hr_talent (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_talent_source ON hr_talent (source) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十三、人才跟进（time/text/by 为保留字或类型名，落 follow_time/content/follow_by）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_talent_follow (
    id                  bigint        NOT NULL,
    talent_id           bigint        NOT NULL,
    follow_time         timestamp,
    content             text,
    follow_by           varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_talent_follow PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_talent_follow IS '人才库跟进记录';
COMMENT ON COLUMN hr_talent_follow.talent_id IS '所属人才 hr_talent.id';
COMMENT ON COLUMN hr_talent_follow.follow_time IS '跟进时间（契约 time 字段映射此列）';
COMMENT ON COLUMN hr_talent_follow.content IS '跟进内容（契约 text 字段映射此列）';
COMMENT ON COLUMN hr_talent_follow.follow_by IS '跟进人姓名（契约 by 字段映射此列，by 为 SQL 保留字）';

CREATE INDEX IF NOT EXISTS idx_hr_talent_follow_talent ON hr_talent_follow (talent_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_talent_follow_time   ON hr_talent_follow (follow_time);


-- ----------------------------------------------------------------------------
-- 十四、黑名单
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_blacklist (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    phone               varchar(32),
    reason              varchar(500),
    attachments         text          NOT NULL DEFAULT '[]',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_blacklist PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_blacklist IS '人事黑名单（入职查重依据）';
COMMENT ON COLUMN hr_blacklist.name IS '姓名';
COMMENT ON COLUMN hr_blacklist.phone IS '联系电话（查重依据）';
COMMENT ON COLUMN hr_blacklist.reason IS '列入原因';
COMMENT ON COLUMN hr_blacklist.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';

CREATE INDEX IF NOT EXISTS idx_hr_blacklist_phone ON hr_blacklist (phone) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_blacklist_name  ON hr_blacklist (name) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十五、变更留痕（只写不改；契约 time 映射 create_time，照 partner follow 口径）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_change_log (
    id                  bigint        NOT NULL,
    entity              varchar(64),
    entity_id           bigint,
    entity_name         varchar(200),
    field               varchar(128),
    before_value        text,
    after_value         text,
    source_doc          varchar(64),
    operator            varchar(64),
    ip                  varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_change_log PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_change_log IS '人事变更留痕（只写不改，禁止 UPDATE/DELETE）';
COMMENT ON COLUMN hr_change_log.entity IS '实体类型（employee / onboarding / contract 等）';
COMMENT ON COLUMN hr_change_log.entity_id IS '实体 id';
COMMENT ON COLUMN hr_change_log.entity_name IS '实体名称（冗余展示）';
COMMENT ON COLUMN hr_change_log.field IS '变更字段名';
COMMENT ON COLUMN hr_change_log.before_value IS '变更前值（契约 before 字段，避开保留字；敏感字段写入侧掩码）';
COMMENT ON COLUMN hr_change_log.after_value IS '变更后值（契约 after 字段）';
COMMENT ON COLUMN hr_change_log.source_doc IS '来源单据标识（单号/id）';
COMMENT ON COLUMN hr_change_log.operator IS '操作人姓名（展示用；登录账号在 create_by）';
COMMENT ON COLUMN hr_change_log.ip IS '操作来源 IP';
COMMENT ON COLUMN hr_change_log.create_time IS '变更时间（契约 time 字段映射此列，照 partner follow 口径）';

CREATE INDEX IF NOT EXISTS idx_hr_changelog_entity ON hr_change_log (entity_id, create_time);
CREATE INDEX IF NOT EXISTS idx_hr_changelog_time   ON hr_change_log (create_time);


-- ----------------------------------------------------------------------------
-- 十六、提醒
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_reminder (
    id                  bigint        NOT NULL,
    kind                varchar(32),
    user_id             bigint,
    user_name           varchar(64),
    due_date            date,
    content             text,
    handled             boolean       NOT NULL DEFAULT false,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_reminder PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_reminder IS '人事提醒（生日/周年/转正/合同/证照/退休）';
COMMENT ON COLUMN hr_reminder.kind IS '提醒类型：birthday / anniversary / regular / contract / certificate / retire';
COMMENT ON COLUMN hr_reminder.user_id IS '关联员工 sys_user.user_id';
COMMENT ON COLUMN hr_reminder.user_name IS '员工姓名（冗余展示）';
COMMENT ON COLUMN hr_reminder.due_date IS '到期/触发日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_reminder.content IS '提醒内容（契约 text 字段映射此列）';
COMMENT ON COLUMN hr_reminder.handled IS '是否已处理';

CREATE INDEX IF NOT EXISTS idx_hr_reminder_user ON hr_reminder (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_reminder_due  ON hr_reminder (due_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_reminder_kind ON hr_reminder (kind) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十七、提醒规则
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_reminder_rule (
    id                  bigint        NOT NULL,
    kind                varchar(32)   NOT NULL,
    ahead_days          integer       NOT NULL DEFAULT 30,
    enabled             boolean       NOT NULL DEFAULT true,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_reminder_rule PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_reminder_rule IS '人事提醒规则（每类型一条）';
COMMENT ON COLUMN hr_reminder_rule.kind IS '提醒类型（同 hr_reminder.kind，未删除内唯一）';
COMMENT ON COLUMN hr_reminder_rule.ahead_days IS '提前天数';
COMMENT ON COLUMN hr_reminder_rule.enabled IS '是否启用';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_reminder_rule_kind ON hr_reminder_rule (kind) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十八、教育经历
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_education (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    school              varchar(200),
    major               varchar(128),
    degree              varchar(64),
    start_date          date,
    end_date            date,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_education PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_education IS '员工教育经历';
COMMENT ON COLUMN hr_education.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_education.school IS '学校';
COMMENT ON COLUMN hr_education.major IS '专业';
COMMENT ON COLUMN hr_education.degree IS '学历/学位';
COMMENT ON COLUMN hr_education.start_date IS '入学日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_education.end_date IS '毕业日期 yyyy-MM-dd';

CREATE INDEX IF NOT EXISTS idx_hr_education_user ON hr_education (user_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十九、工作履历
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_work_exp (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    company             varchar(200),
    position            varchar(128),
    start_date          date,
    end_date            date,
    description         text,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_work_exp PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_work_exp IS '员工工作履历';
COMMENT ON COLUMN hr_work_exp.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_work_exp.company IS '公司名称';
COMMENT ON COLUMN hr_work_exp.position IS '职位';
COMMENT ON COLUMN hr_work_exp.start_date IS '起始日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_work_exp.end_date IS '结束日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_work_exp.description IS '工作描述';

CREATE INDEX IF NOT EXISTS idx_hr_work_exp_user ON hr_work_exp (user_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 二十、家庭成员
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_family (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    name                varchar(64),
    relation            varchar(32),
    phone               varchar(32),
    work_unit           varchar(200),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_family PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_family IS '员工家庭成员';
COMMENT ON COLUMN hr_family.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_family.name IS '成员姓名';
COMMENT ON COLUMN hr_family.relation IS '与本人关系';
COMMENT ON COLUMN hr_family.phone IS '联系电话';
COMMENT ON COLUMN hr_family.work_unit IS '工作单位';

CREATE INDEX IF NOT EXISTS idx_hr_family_user ON hr_family (user_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 二十一、薪资沿革（只写不改；档案页签投影）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_salary_history (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    effect_date         date,
    salary              numeric(18,2),
    source_doc          varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_salary_history PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_salary_history IS '薪资沿革（入职定薪/转正调薪/异动调薪生效时写入，只写不改）';
COMMENT ON COLUMN hr_salary_history.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_salary_history.effect_date IS '生效日期 yyyy-MM-dd';
COMMENT ON COLUMN hr_salary_history.salary IS '薪资（元/月；展示侧按 hr:payroll:salary:view 掩码）';
COMMENT ON COLUMN hr_salary_history.source_doc IS '来源单据标识（入职单/转正单/异动单 id）';

CREATE INDEX IF NOT EXISTS idx_hr_salary_history_user ON hr_salary_history (user_id, effect_date) WHERE del_flag = '0';