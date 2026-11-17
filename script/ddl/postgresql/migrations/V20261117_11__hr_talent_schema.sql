-- ============================================================================
-- V20261117_11 人事管理 · 招聘绩效培训域 schema（20261117-chenweihua）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b3-t1-brief.md
--   字段真源：D:\dev\oa-web\src\types\api\hr\talent.ts（11 接口逐字段，契约冻结不得增删改名）
--   + 种子 D:\dev\oa-web\src\views\hr\demo\seed-talent.ts（枚举/单位/边界口径）
--   + 需求规格 §5（FR-REC/FR-PERF/FR-TRN）。
-- 目标库  ：PostgreSQL @ 127.0.0.1:5432 / db=postgres（Docker 转发实例，照 b2-t6 口径勿连 localhost 旧实例）
-- 版本号  ：开工 psql 实测 flyway_schema_history 最新 20261117.09（installed_rank 270）；
--   V20261117_10 文件在库且 uk_hr_social_scheme_city_year 已实存，但 history 无 .10 登记
--   （B2-T6 psql 手工应用未走 Flyway，见 b3-t1-report.md 疑虑）；目录占用至 _10，
--   11/12 空闲，严格递增取 _11/_12。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN。无外键（照 B0/partner 口径）。
--
-- 口径（照 V20261117_01 / V20261117_04 / V20261117_08）：
--   1. JSON 整块读写一律 text 列（tags/scores/items/scope_dept_ids/grade_ratios/
--      course_ids/attachments/certificate），不是 jsonb；
--   2. create_by / update_by 是 varchar(64) 登录账号字符串；HrRecruitDemand.createBy/createTime
--      与 HrCandidate.createTime 落公共列；
--   3. boolean 字段（blacklist_hit）用 PG boolean，MyBatis 直接映射 Boolean；
--   4. 唯一索引一律部分索引 WHERE del_flag='0'（逻辑删后可复用）；查询索引同样收敛 del_flag='0'；
--   5. 乐观锁列名 revision；公共列 id int8 雪花 / del_flag char(1) '0' / revision int4 0 /
--      tenant_id varchar(20) '000000' / create_by / create_time / update_by / update_time / remark。
--
-- 单位与类型（DTO/种子口径）：
--   薪资/预算金额一律 numeric(12,2)（salary_min/salary_max/salary/budget，照 B2 简报明列）；
--   绩效权重/等级比例/得分为百分数 0~100（权重合计 100、比例合计 100、得分 round1 一位小数）
--   → numeric(5,2)（weight_min/weight_max/self_score/manager_score/score）；
--   课时/学分（hours/credits，种子整数但 DTO number 允许小数）→ numeric(5,2)；
--   日期 deadline/entryDate/expireDate 'yyyy-MM-dd' → date；
--   时刻 HrInterview.time 'yyyy-MM-dd HH:mm:ss' → timestamp（DTO 空串 '' 出参由应用层与 null
--   互映射，照 B1/B2 可空时刻列口径）；
--   考核期间 period 'yyyy-Qn'（季度）/'yyyy-MM'（月度）→ varchar(16)。
--
-- 保留字/类型名规避（照 B0/B1 COMMENT 注明契约映射）：
--   HrInterview.time → interview_time（time 为 SQL 类型名，照 B1 punch_time/follow_time 先例）；
--   round/comment/cycle/period/sequence/year/grade 均为 PG 非保留字，照 B0 year/count/sequence
--   先例保留原名。
--
-- 契约映射与简报措辞差异（照 B1/B2「不臆造字段」纪律，以冻结 DTO+种子为准）：
--   1. 简报「hr_training_enrollment 唯一 (plan_id,user_id)」与冻结种子冲突：seed-talent.ts
--      同人同计划报 3 门课（20 人 × 3 门 = 60 条，planId 恒 TP1、userId 重复 3 次、courseId 不同），
--      (plan_id,user_id) 唯一会使种子第 2 条即违约。名额防重语义实为「同人同计划同课程不重复报名」
--      → 部分唯一索引 (plan_id, course_id, user_id)，COMMENT 注明；
--   2. talentId/levelId DTO 空串 ''（未沉淀/未定级）→ 可空 bigint，'' 与 null 应用层互映射；
--   3. processInstanceId 审批预留恒空（对接 Flowable 前），varchar(64) 可空，'' 与 null 互映射；
--   4. grade 未评态 DTO 空串 → varchar(8) DEFAULT ''（原样存取不转 null，照 B2 end_month 口径）；
--      okr_ref/resume_url 同口径空串原样存取。
--
-- 本脚本 11 表：hr_recruit_demand / hr_job_posting / hr_candidate / hr_interview / hr_offer /
--   hr_perf_indicator / hr_perf_plan / hr_perf_task / hr_course / hr_training_plan /
--   hr_training_enrollment。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、招聘需求（超编需 overReason 特批说明；审批预留）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_recruit_demand (
    id                  bigint        NOT NULL,
    dept_id             bigint        NOT NULL,
    post_id             bigint        NOT NULL,
    headcount           integer       NOT NULL DEFAULT 1,
    deadline            date          NOT NULL,
    reason              varchar(500)  NOT NULL DEFAULT '',
    over_reason         varchar(500)  NOT NULL DEFAULT '',
    status              varchar(16)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_recruit_demand PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_recruit_demand IS '招聘需求（部门×岗位×人数；超编需超编特批说明，RD5 边界靶；审批预留对接 Flowable）';
COMMENT ON COLUMN hr_recruit_demand.id IS '雪花 ID（应用层生成，字符串出参）';
COMMENT ON COLUMN hr_recruit_demand.dept_id IS '用人部门 sys_dept.dept_id（契约 deptId）';
COMMENT ON COLUMN hr_recruit_demand.post_id IS '招聘岗位 sys_post.post_id（契约 postId）';
COMMENT ON COLUMN hr_recruit_demand.headcount IS '需求人数（契约 headcount；与 hr_headcount 编制比对判超编）';
COMMENT ON COLUMN hr_recruit_demand.deadline IS '期望到岗截止日 yyyy-MM-dd（契约 deadline）';
COMMENT ON COLUMN hr_recruit_demand.reason IS '招聘原因（契约 reason，如：业务扩张补充人手/离职补员）';
COMMENT ON COLUMN hr_recruit_demand.over_reason IS '超编特批说明（契约 overReason；超编时必填，未超编空串原样存取）';
COMMENT ON COLUMN hr_recruit_demand.status IS '状态机（契约逐字）：draft 草稿 / pending 待审批 / recruiting 招聘中 / closed 已关闭';
COMMENT ON COLUMN hr_recruit_demand.process_instance_id IS '审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射）';
COMMENT ON COLUMN hr_recruit_demand.revision IS '乐观锁版本号（@Version 拦截器自动 +1）';
COMMENT ON COLUMN hr_recruit_demand.create_by IS '创建人登录账号（契约 HrRecruitDemand.createBy 落公共列，varchar 照 B0 口径）';
COMMENT ON COLUMN hr_recruit_demand.create_time IS '创建时刻（契约 HrRecruitDemand.createTime 落公共列）';
COMMENT ON COLUMN hr_recruit_demand.update_by IS '更新人登录账号';

CREATE INDEX IF NOT EXISTS idx_hr_recruit_demand_dept   ON hr_recruit_demand (dept_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_recruit_demand_status ON hr_recruit_demand (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 二、职位发布（需求驱动；薪资区间 numeric(12,2)，展示侧薪资掩码由权限码控制）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_job_posting (
    id                  bigint        NOT NULL,
    demand_id           bigint        NOT NULL,
    title               varchar(128)  NOT NULL,
    jd                  text          NOT NULL DEFAULT '',
    requirements        text          NOT NULL DEFAULT '',
    salary_min          numeric(12,2) NOT NULL DEFAULT 0,
    salary_max          numeric(12,2) NOT NULL DEFAULT 0,
    location            varchar(64)   NOT NULL DEFAULT '',
    channel             varchar(32)   NOT NULL DEFAULT '',
    status              varchar(16)   NOT NULL DEFAULT 'open',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_job_posting PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_job_posting IS '职位发布（招聘需求对外发布；薪资区间展示侧按 hr:payroll:salary:view 掩码口径由应用层控制）';
COMMENT ON COLUMN hr_job_posting.demand_id IS '来源招聘需求 hr_recruit_demand.id（契约 demandId）';
COMMENT ON COLUMN hr_job_posting.title IS '职位名称（契约 title，种子取岗位名投影）';
COMMENT ON COLUMN hr_job_posting.jd IS '岗位职责 JD（契约 jd，长文本）';
COMMENT ON COLUMN hr_job_posting.requirements IS '任职要求（契约 requirements，长文本）';
COMMENT ON COLUMN hr_job_posting.salary_min IS '薪资区间下限（元/月，契约 salaryMin）';
COMMENT ON COLUMN hr_job_posting.salary_max IS '薪资区间上限（元/月，契约 salaryMax；Offer 薪资落区间内由应用层校验）';
COMMENT ON COLUMN hr_job_posting.location IS '工作地（契约 location，如：北京）';
COMMENT ON COLUMN hr_job_posting.channel IS '招聘渠道（契约 channel，种子中文枚举逐字）：内推 / 猎头 / 招聘网站 / 校园招聘';
COMMENT ON COLUMN hr_job_posting.status IS '状态机（契约逐字）：open 招聘中 / paused 已暂停 / closed 已关闭';

CREATE INDEX IF NOT EXISTS idx_hr_job_posting_demand ON hr_job_posting (demand_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_job_posting_status ON hr_job_posting (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 三、候选人（黑名单命中按手机比对 P0 黑名单；可沉淀人才库 talent_id）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_candidate (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    phone               varchar(20)   NOT NULL DEFAULT '',
    email               varchar(128)  NOT NULL DEFAULT '',
    channel             varchar(32)   NOT NULL DEFAULT '',
    tags                text          NOT NULL DEFAULT '[]',
    resume_url          varchar(500)  NOT NULL DEFAULT '',
    blacklist_hit       boolean       NOT NULL DEFAULT false,
    talent_id           bigint,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_candidate PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_candidate IS '候选人（涉隐私仅 REC 码可见；blacklist_hit 按手机命中 P0 黑名单，CA1 边界靶；可沉淀 hr_talent）';
COMMENT ON COLUMN hr_candidate.name IS '候选人姓名（契约 name）';
COMMENT ON COLUMN hr_candidate.phone IS '手机号（契约 phone；黑名单命中比对键）';
COMMENT ON COLUMN hr_candidate.email IS '邮箱（契约 email）';
COMMENT ON COLUMN hr_candidate.channel IS '来源渠道（契约 channel，种子中文枚举逐字）：内推 / 猎头 / 招聘网站 / 校园招聘';
COMMENT ON COLUMN hr_candidate.tags IS '标签数组 JSON 文本（契约 tags string[]，如 ["高潜","经验丰富"]），整块读写';
COMMENT ON COLUMN hr_candidate.resume_url IS '简历附件地址（契约 resumeUrl；空串=未上传，原样存取不转 null）';
COMMENT ON COLUMN hr_candidate.blacklist_hit IS '黑名单命中标记（契约 blacklistHit:boolean；手机命中 P0 hr_blacklist 即 true）';
COMMENT ON COLUMN hr_candidate.talent_id IS '沉淀人才库 hr_talent.id（契约 talentId；未沉淀 DTO 空串，落 null 应用层互映射）';
COMMENT ON COLUMN hr_candidate.create_time IS '创建时刻（契约 HrCandidate.createTime 落公共列）';

CREATE INDEX IF NOT EXISTS idx_hr_candidate_phone  ON hr_candidate (phone) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_candidate_talent ON hr_candidate (talent_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 四、面试（time 为类型名，落 interview_time；评分维度 JSON 整块 text）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_interview (
    id                  bigint        NOT NULL,
    candidate_id        bigint        NOT NULL,
    posting_id          bigint        NOT NULL,
    round               integer       NOT NULL DEFAULT 1,
    interviewer_id      bigint        NOT NULL,
    interview_time      timestamp,
    location            varchar(64)   NOT NULL DEFAULT '',
    status              varchar(16)   NOT NULL DEFAULT 'scheduled',
    scores              text          NOT NULL DEFAULT '[]',
    comment             varchar(1000) NOT NULL DEFAULT '',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_interview PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_interview IS '面试记录（候选人×职位×轮次；终面状态与 Offer 状态自洽由应用层保证）';
COMMENT ON COLUMN hr_interview.candidate_id IS '候选人 hr_candidate.id（契约 candidateId）';
COMMENT ON COLUMN hr_interview.posting_id IS '应聘职位 hr_job_posting.id（契约 postingId）';
COMMENT ON COLUMN hr_interview.round IS '面试轮次（契约 round，1~3；round 为 PG 非保留字照 B0 先例保留原名）';
COMMENT ON COLUMN hr_interview.interviewer_id IS '面试官 sys_user.user_id（契约 interviewerId）';
COMMENT ON COLUMN hr_interview.interview_time IS '面试时刻 yyyy-MM-dd HH:mm:ss（契约 time 字段映射此列，time 为 SQL 类型名，照 B1 punch_time 先例；DTO 空串与 null 应用层互映射）';
COMMENT ON COLUMN hr_interview.location IS '面试地点（契约 location，如：线上面试/总部会议室）';
COMMENT ON COLUMN hr_interview.status IS '状态机（契约逐字）：scheduled 已排期 / done 已完成 / passed 已通过 / failed 未通过';
COMMENT ON COLUMN hr_interview.scores IS '评分数组 JSON 文本 [{dimension, score}]（契约 scores），整块读写；未面评空数组 []';
COMMENT ON COLUMN hr_interview.comment IS '面试评价（契约 comment；comment 为 PG 非保留字保留原名；空串原样存取）';

CREATE INDEX IF NOT EXISTS idx_hr_interview_candidate ON hr_interview (candidate_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_interview_posting   ON hr_interview (posting_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 五、Offer（薪资落职位区间内；接受→入职联动由应用层；过期门按 expire_date）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_offer (
    id                  bigint        NOT NULL,
    candidate_id        bigint        NOT NULL,
    posting_id          bigint        NOT NULL,
    post_id             bigint        NOT NULL,
    level_id            bigint,
    salary              numeric(12,2) NOT NULL DEFAULT 0,
    entry_date          date,
    expire_date         date,
    status              varchar(16)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_offer PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_offer IS '录用 Offer（薪资涉密仅 REC 码+定薪可见口径由应用层控制；accepted 触发入职投影，OFR4 双投影靶）';
COMMENT ON COLUMN hr_offer.candidate_id IS '候选人 hr_candidate.id（契约 candidateId）';
COMMENT ON COLUMN hr_offer.posting_id IS '应聘职位 hr_job_posting.id（契约 postingId）';
COMMENT ON COLUMN hr_offer.post_id IS '拟录岗位 sys_post.post_id（契约 postId）';
COMMENT ON COLUMN hr_offer.level_id IS '拟定职级 hr_job_level.id（契约 levelId；未定级 DTO 空串，落 null 应用层互映射）';
COMMENT ON COLUMN hr_offer.salary IS '拟定月薪（元/月，契约 salary；落职位 salary_min/salary_max 区间内由应用层校验）';
COMMENT ON COLUMN hr_offer.entry_date IS '拟入职日期 yyyy-MM-dd（契约 entryDate；DTO 空串与 null 应用层互映射，照 B1 可空日期口径）';
COMMENT ON COLUMN hr_offer.expire_date IS 'Offer 有效期截止日 yyyy-MM-dd（契约 expireDate；已过期禁接受，OFR6 过期门靶；DTO 空串与 null 应用层互映射）';
COMMENT ON COLUMN hr_offer.status IS '状态机（契约逐字）：draft 草稿 / pending 待审批 / sent 已发出 / accepted 已接受 / rejected 已拒绝 / expired 已过期';
COMMENT ON COLUMN hr_offer.process_instance_id IS '审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射）';

CREATE INDEX IF NOT EXISTS idx_hr_offer_candidate ON hr_offer (candidate_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_offer_posting   ON hr_offer (posting_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_offer_status    ON hr_offer (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 六、绩效指标（权重上下限为百分数；序列中文枚举照 B0 hr_job_level.sequence）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_perf_indicator (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    definition          varchar(1000) NOT NULL DEFAULT '',
    data_source         varchar(16)   NOT NULL DEFAULT 'manual',
    weight_min          numeric(5,2)  NOT NULL DEFAULT 0,
    weight_max          numeric(5,2)  NOT NULL DEFAULT 0,
    sequence            varchar(32)   NOT NULL DEFAULT '',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_perf_indicator PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_perf_indicator IS '绩效指标（取数口径+权重上下限；方案引用时权重须落区间且合计 100，PP2 权重 90 校验靶）';
COMMENT ON COLUMN hr_perf_indicator.name IS '指标名称（契约 name，如：业绩目标/OKR 关键结果）';
COMMENT ON COLUMN hr_perf_indicator.definition IS '取数与评分口径说明（契约 definition）';
COMMENT ON COLUMN hr_perf_indicator.data_source IS '取数方式（契约 dataSource 逐字）：manual 手工录入 / system 系统取数 / okr OKR 引用';
COMMENT ON COLUMN hr_perf_indicator.weight_min IS '权重下限（百分数 0~100，契约 weightMin，如 5/10）';
COMMENT ON COLUMN hr_perf_indicator.weight_max IS '权重上限（百分数 0~100，契约 weightMax，如 60）';
COMMENT ON COLUMN hr_perf_indicator.sequence IS '适用序列（契约 sequence，中文枚举照 B0 hr_job_level 逐字）：管理 / 专业 / 技术 / 操作';

CREATE INDEX IF NOT EXISTS idx_hr_perf_indicator_source ON hr_perf_indicator (data_source) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 七、绩效方案（等级比例/强制分布 JSON 整块 text；权重合计 100 由应用层校验）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_perf_plan (
    id                  bigint        NOT NULL,
    name                varchar(128)  NOT NULL,
    cycle               varchar(16)   NOT NULL DEFAULT 'month',
    scope_dept_ids      text          NOT NULL DEFAULT '[]',
    items               text          NOT NULL DEFAULT '[]',
    grade_ratios        text          NOT NULL DEFAULT '[]',
    status              varchar(16)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_perf_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_perf_plan IS '绩效方案（周期×部门范围×指标权重×等级强制分布；激活前权重合计须 100，PP2 草稿 90 校验靶；审批预留）';
COMMENT ON COLUMN hr_perf_plan.name IS '方案名称（契约 name）';
COMMENT ON COLUMN hr_perf_plan.cycle IS '考核周期（契约 cycle 逐字）：month 月度 / quarter 季度 / halfYear 半年 / year 年度';
COMMENT ON COLUMN hr_perf_plan.scope_dept_ids IS '适用部门 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds），整块读写';
COMMENT ON COLUMN hr_perf_plan.items IS '指标权重 JSON 文本 [{indicatorId, weight}]（契约 items），整块读写；weight 百分数，合计 100 由应用层 validateWeights 校验';
COMMENT ON COLUMN hr_perf_plan.grade_ratios IS '等级强制分布比例 JSON 文本 [{grade, ratio}]（契约 gradeRatios），整块读写；需求定值 S10/A20/B40/C20/D10 合计 100，校准超限提示靶';
COMMENT ON COLUMN hr_perf_plan.status IS '状态机（契约逐字）：draft 草稿 / active 进行中 / closed 已关闭';
COMMENT ON COLUMN hr_perf_plan.process_instance_id IS '审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射）';

CREATE INDEX IF NOT EXISTS idx_hr_perf_plan_status ON hr_perf_plan (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 八、绩效任务（逐人逐期间；items 含目标/实际/得分/权重快照 JSON 整块）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_perf_task (
    id                  bigint        NOT NULL,
    plan_id             bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    period              varchar(16)   NOT NULL,
    items               text          NOT NULL DEFAULT '[]',
    self_score          numeric(5,2)  NOT NULL DEFAULT 0,
    manager_score       numeric(5,2)  NOT NULL DEFAULT 0,
    grade               varchar(8)    NOT NULL DEFAULT '',
    status              varchar(16)   NOT NULL DEFAULT 'pending',
    okr_ref             varchar(64)   NOT NULL DEFAULT '',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_perf_task PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_perf_task IS '绩效任务（方案×员工×期间；自评→上级评→校准→确认状态机；同期间同人生成去重由应用层保证）';
COMMENT ON COLUMN hr_perf_task.plan_id IS '所属绩效方案 hr_perf_plan.id（契约 planId）';
COMMENT ON COLUMN hr_perf_task.user_id IS '被考核员工 sys_user.user_id（契约 userId；本人自助查看页面/接口侧强制本人）';
COMMENT ON COLUMN hr_perf_task.period IS '考核期间（契约 period：季度 yyyy-Qn 如 2026-Q4 / 月度 yyyy-MM；period 为 PG 非保留字保留原名）';
COMMENT ON COLUMN hr_perf_task.items IS '指标明细快照 JSON 文本 [{indicatorId, target, actual, score, weight}]（契约 items），整块读写；score/weight 百分数口径';
COMMENT ON COLUMN hr_perf_task.self_score IS '自评总分（百分数 0~100 一位小数，契约 selfScore；未自评 0）';
COMMENT ON COLUMN hr_perf_task.manager_score IS '上级评总分（百分数 0~100 一位小数，契约 managerScore；=Σscore×weight/100，未评 0）';
COMMENT ON COLUMN hr_perf_task.grade IS '绩效等级（契约 grade：S≥90/A≥80/B≥70/C≥60/D<60，gradeOf 阈值冻结；未评 DTO 空串原样存取不转 null）';
COMMENT ON COLUMN hr_perf_task.status IS '状态机（契约逐字）：pending 待自评 / selfDone 已自评 / managerDone 已上级评 / calibrated 已校准 / confirmed 已确认';
COMMENT ON COLUMN hr_perf_task.okr_ref IS 'OKR 引用标识（契约 okrRef，如 OKR-U1-2026-Q4；无引用空串原样存取）';

CREATE INDEX IF NOT EXISTS idx_hr_perf_task_plan   ON hr_perf_task (plan_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_perf_task_user   ON hr_perf_task (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_perf_task_status ON hr_perf_task (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 九、课程（课件附件 JSON 整块 text；学分完成态沉淀培训档案）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_course (
    id                  bigint        NOT NULL,
    name                varchar(128)  NOT NULL,
    category            varchar(32)   NOT NULL DEFAULT '',
    lecturer            varchar(64)   NOT NULL DEFAULT '',
    hours               numeric(5,2)  NOT NULL DEFAULT 0,
    credits             numeric(5,2)  NOT NULL DEFAULT 0,
    description         text          NOT NULL DEFAULT '',
    attachments         text          NOT NULL DEFAULT '[]',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_course PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_course IS '培训课程（类别/讲师/课时/学分；completed 报名沉淀学分与证书，creditsSum 统计消费）';
COMMENT ON COLUMN hr_course.name IS '课程名称（契约 name）';
COMMENT ON COLUMN hr_course.category IS '课程类别（契约 category，种子中文枚举逐字）：通用 / 专业 / 管理';
COMMENT ON COLUMN hr_course.lecturer IS '讲师（契约 lecturer）';
COMMENT ON COLUMN hr_course.hours IS '课时（小时，契约 hours；种子整数 2~8，DTO number 允许小数）';
COMMENT ON COLUMN hr_course.credits IS '学分（契约 credits；完成态报名按课程学分沉淀）';
COMMENT ON COLUMN hr_course.description IS '课程大纲与目标说明（契约 description，长文本）';
COMMENT ON COLUMN hr_course.attachments IS '课件附件 JSON 文本 [{name, url}]（契约 attachments HrAttachment[]），整块读写';

CREATE INDEX IF NOT EXISTS idx_hr_course_category ON hr_course (category) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十、培训计划（年度×课程清单×预算；审批预留）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_training_plan (
    id                  bigint        NOT NULL,
    name                varchar(128)  NOT NULL,
    year                integer       NOT NULL,
    course_ids          text          NOT NULL DEFAULT '[]',
    budget              numeric(12,2) NOT NULL DEFAULT 0,
    scope_dept_ids      text          NOT NULL DEFAULT '[]',
    status              varchar(16)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_training_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_training_plan IS '培训计划（年度×课程清单×预算×部门范围；active 才可报名由应用层保证；审批预留）';
COMMENT ON COLUMN hr_training_plan.name IS '计划名称（契约 name）';
COMMENT ON COLUMN hr_training_plan.year IS '计划年度（契约 year；year 非保留字照 B0 先例保留原名）';
COMMENT ON COLUMN hr_training_plan.course_ids IS '课程 hr_course.id 数组 JSON 文本（契约 courseIds），整块读写；报名课程须在清单内由应用层校验';
COMMENT ON COLUMN hr_training_plan.budget IS '培训预算（元，契约 budget）';
COMMENT ON COLUMN hr_training_plan.scope_dept_ids IS '适用部门 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds），整块读写';
COMMENT ON COLUMN hr_training_plan.status IS '状态机（契约逐字）：draft 草稿 / active 进行中 / closed 已关闭';
COMMENT ON COLUMN hr_training_plan.process_instance_id IS '审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射）';

CREATE INDEX IF NOT EXISTS idx_hr_training_plan_year   ON hr_training_plan (year) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_training_plan_status ON hr_training_plan (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十一、培训报名（名额防重：同人同计划同课程唯一——简报 (plan_id,user_id) 措辞与
--       冻结种子「同人同计划 3 门课」冲突，以种子为准落三键唯一，见头注释差异 1）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_training_enrollment (
    id                  bigint        NOT NULL,
    plan_id             bigint        NOT NULL,
    course_id           bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    status              varchar(16)   NOT NULL DEFAULT 'enrolled',
    score               numeric(5,2)  NOT NULL DEFAULT 0,
    credits             numeric(5,2)  NOT NULL DEFAULT 0,
    certificate         text          NOT NULL DEFAULT '[]',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_training_enrollment PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_training_enrollment IS '培训报名（计划×课程×员工；同人同计划同课程未删除内唯一防重复报名，部分唯一索引库级兜底；completed 沉淀学分证书）';
COMMENT ON COLUMN hr_training_enrollment.plan_id IS '所属培训计划 hr_training_plan.id（契约 planId；防重唯一索引首列承接 plan_id 查询）';
COMMENT ON COLUMN hr_training_enrollment.course_id IS '报名课程 hr_course.id（契约 courseId；须在计划 course_ids 清单内由应用层校验）';
COMMENT ON COLUMN hr_training_enrollment.user_id IS '报名员工 sys_user.user_id（契约 userId；本人自助报名/查看页面/接口侧强制本人）';
COMMENT ON COLUMN hr_training_enrollment.status IS '状态机（契约逐字）：enrolled 已报名 / attended 已参训 / completed 已完成 / cancelled 已取消';
COMMENT ON COLUMN hr_training_enrollment.score IS '考核成绩（百分数 0~100，契约 score；非完成态 0）';
COMMENT ON COLUMN hr_training_enrollment.credits IS '获得学分（契约 credits；completed=课程学分，非完成态 0，培训档案 creditsSum 消费）';
COMMENT ON COLUMN hr_training_enrollment.certificate IS '结业证书附件 JSON 文本 [{name, url}]（契约 certificate HrAttachment[]），整块读写；非完成态空数组 []';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_training_enrollment ON hr_training_enrollment (plan_id, course_id, user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_training_enrollment_user   ON hr_training_enrollment (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_training_enrollment_course ON hr_training_enrollment (course_id) WHERE del_flag = '0';