-- ============================================================================
-- V20261117_08 人事管理 · 薪酬福利域 schema（20261117-chenweihua）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b2-t1-brief.md
--   字段真源：D:\dev\oa-web\src\types\api\hr\payroll.ts（9 接口逐字段，契约冻结不得增删改名）
--   + 种子 D:\dev\oa-web\src\views\hr\demo\seed-payroll.ts（枚举/单位/边界口径）
--   + 需求规格 §4.3/§5（FR-PAY-01~09）。
-- 目标库  ：PostgreSQL @ localhost:5432 / db=postgres
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN。无外键（照 B0/partner 口径）。
--
-- 口径（照 V20261117_01 / V20261117_04）：
--   1. JSON 整块读写一律 text 列（item_ids/items/scope_dept_ids/tax_process/voucher），不是 jsonb；
--   2. create_by / update_by 是 varchar(64) 登录账号字符串；HrPayrollRun.createBy/createTime 落公共列；
--   3. boolean 字段（taxable/social_base/reviewed/receipt）用 PG boolean，MyBatis 直接映射 Boolean；
--   4. 唯一索引一律部分索引 WHERE del_flag='0'（逻辑删后可复用）；查询索引同样收敛 del_flag='0'；
--   5. 乐观锁列名 revision；公共列 id int8 雪花 / del_flag char(1) '0' / revision int4 0 /
--      tenant_id varchar(20) '000000' / create_by / create_time / update_by / update_time / remark。
--
-- 单位与类型（DTO/种子口径）：
--   薪资/社保/个税金额一律 numeric(12,2)（amount/base/base_min/base_max/monthly_amount/
--   gross/social_personal/housing_fund_personal/tax/other_deduction/net）；
--   社保公积金比率 0~1 小数（养老 0.16/0.08、公积金 0.12 等）→ numeric(8,4)；
--   月份 'yyyy-MM' → varchar(7)（month/start_month/end_month，month 非保留字照 B0 先例保留原名）；
--   日期 effectDate 'yyyy-MM-dd' → date；时刻 paidTime/receiptTime 'yyyy-MM-dd HH:mm:ss' → timestamp
--   （DTO 空串 '' 出参由应用层与 null 互映射，照 B1 可空时刻列口径）。
--
-- 契约映射与简报措辞差异（照 B1「不臆造字段」纪律，以冻结 DTO 为准）：
--   1. HrSocialScheme 嵌套比率对象 pension/medical/unemployment/injury/maternity/housingFund
--      {unit, personal} 拍平为 *_unit / *_personal 列（injury/maternity 仅 unit），COMMENT 注明；
--   2. 简报「detail 签收字段 sign_time/sign_status」在冻结 DTO 中实为 receipt:boolean +
--      receiptTime:string → 落 receipt + receipt_time，不建 DTO 不存在的 sign_* 列；
--   3. 简报「profile_version 链 parent_id 索引」：HrSalaryProfileVersion 无 parentId，
--      版本链以 (profile_id, effect_date) 复合索引承接（照 B1 group_id 先例不臆造列）；
--   4. voucher 为需求规格 FR-PAY-08「发放登记（发放日期/凭证附件）」后端字段（简报明列），
--      DTO 不含 → text JSON 附件列，出参契约不因此扩字段。
--
-- 本脚本 9 表：hr_salary_structure / hr_salary_item / hr_salary_profile /
--   hr_salary_profile_version / hr_social_scheme / hr_social_enrollment /
--   hr_tax_deduction / hr_payroll_run / hr_payroll_detail。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、薪资结构
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_salary_structure (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    scope               varchar(200)  NOT NULL DEFAULT '',
    item_ids            text          NOT NULL DEFAULT '[]',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_salary_structure PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_salary_structure IS '薪资结构（结构模板，适用人群按序列/部门）';
COMMENT ON COLUMN hr_salary_structure.id IS '雪花 ID（应用层生成，字符串出参）';
COMMENT ON COLUMN hr_salary_structure.name IS '结构名称（标准薪资结构/销售薪资结构等）';
COMMENT ON COLUMN hr_salary_structure.scope IS '适用范围描述（契约 scope，如：非销售序列 / 销售序列（D8/D9/D10））';
COMMENT ON COLUMN hr_salary_structure.item_ids IS '薪资项 hr_salary_item.id 数组 JSON 文本（契约 itemIds），整块读写；行项目真源为 hr_salary_item.structure_id，本列为其契约投影';
COMMENT ON COLUMN hr_salary_structure.revision IS '乐观锁版本号（@Version 拦截器自动 +1）';
COMMENT ON COLUMN hr_salary_structure.create_by IS '创建人登录账号（varchar，照 B0 口径）';
COMMENT ON COLUMN hr_salary_structure.update_by IS '更新人登录账号';


-- ----------------------------------------------------------------------------
-- 二、薪资项（结构行项目；amount 为默认值，实际金额以定薪版本 items 为准）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_salary_item (
    id                  bigint        NOT NULL,
    structure_id        bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    kind                varchar(16)   NOT NULL,
    taxable             boolean       NOT NULL DEFAULT true,
    social_base         boolean       NOT NULL DEFAULT false,
    formula             varchar(500)  NOT NULL DEFAULT '',
    amount              numeric(12,2) NOT NULL DEFAULT 0,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_salary_item PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_salary_item IS '薪资项（基本工资/岗位工资/绩效工资/加班费/津贴/提成/社保扣款/个税扣款）';
COMMENT ON COLUMN hr_salary_item.structure_id IS '所属薪资结构 hr_salary_structure.id（契约 structureId）';
COMMENT ON COLUMN hr_salary_item.name IS '薪资项名称';
COMMENT ON COLUMN hr_salary_item.kind IS '增减项：earning 增项 / deduction 扣项';
COMMENT ON COLUMN hr_salary_item.taxable IS '是否计税（社保扣款/个税扣款 false）';
COMMENT ON COLUMN hr_salary_item.social_base IS '是否计入参保基数（仅基本工资 true，参保基数按定薪基本工资钳位）';
COMMENT ON COLUMN hr_salary_item.formula IS '计算公式（引用考勤月报变量与固定系数，如 attendance.overtimeHours × 基本工资/21.75/8 × 加班倍率；空串=固定金额项）';
COMMENT ON COLUMN hr_salary_item.amount IS '结构行项目默认金额（元；核算流水线按公式计算项默认 0，实际金额以定薪版本 items 为准）';

CREATE INDEX IF NOT EXISTS idx_hr_salary_item_structure ON hr_salary_item (structure_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_salary_item_kind      ON hr_salary_item (kind) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 三、定薪档案（每人一条；字段级权限仅 hr:payroll:salary:view 可见）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_salary_profile (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    structure_id        bigint        NOT NULL,
    current_version_id  bigint,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_salary_profile PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_salary_profile IS '定薪档案（每人当前薪资结构+当前生效版本；FR-PAY-02 字段级权限仅 hr:payroll:salary:view 可见）';
COMMENT ON COLUMN hr_salary_profile.user_id IS '员工 sys_user.user_id（未删除内每人一条，部分唯一索引）';
COMMENT ON COLUMN hr_salary_profile.structure_id IS '当前薪资结构 hr_salary_structure.id';
COMMENT ON COLUMN hr_salary_profile.current_version_id IS '当前生效定薪版本 hr_salary_profile_version.id（契约 currentVersionId；按生效日推导，未来版本不生效）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_salary_profile_user ON hr_salary_profile (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_salary_profile_structure ON hr_salary_profile (structure_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 四、定薪版本链（DTO 无 parentId，链以 profile_id + effect_date 时序承接）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_salary_profile_version (
    id                  bigint        NOT NULL,
    profile_id          bigint        NOT NULL,
    effect_date         date          NOT NULL,
    items               text          NOT NULL DEFAULT '[]',
    source_doc          varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_salary_profile_version PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_salary_profile_version IS '定薪版本（历史版本链，调薪单据驱动 FR-CORE-15 联动；契约无 parentId，链按 profile_id+effect_date 时序）';
COMMENT ON COLUMN hr_salary_profile_version.profile_id IS '所属定薪档案 hr_salary_profile.id';
COMMENT ON COLUMN hr_salary_profile_version.effect_date IS '生效日期 yyyy-MM-dd（契约 effectDate；版本链时序索引承接简报 parent_id 链诉求）';
COMMENT ON COLUMN hr_salary_profile_version.items IS '各项金额快照 JSON 文本 [{itemId, amount}]（契约 items），整块读写；amount 单位元';
COMMENT ON COLUMN hr_salary_profile_version.source_doc IS '来源单据标识（契约 sourceDoc，如：入职定薪 / 年度调薪 / 调薪单据 id）';

CREATE INDEX IF NOT EXISTS idx_hr_salary_pv_profile_date ON hr_salary_profile_version (profile_id, effect_date) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 五、社保公积金方案（DTO 嵌套 {unit, personal} 拍平为 *_unit/*_personal 列）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_social_scheme (
    id                    bigint        NOT NULL,
    city                  varchar(64)   NOT NULL,
    year                  integer       NOT NULL,
    pension_unit          numeric(8,4)  NOT NULL DEFAULT 0,
    pension_personal      numeric(8,4)  NOT NULL DEFAULT 0,
    medical_unit          numeric(8,4)  NOT NULL DEFAULT 0,
    medical_personal      numeric(8,4)  NOT NULL DEFAULT 0,
    unemployment_unit     numeric(8,4)  NOT NULL DEFAULT 0,
    unemployment_personal numeric(8,4)  NOT NULL DEFAULT 0,
    injury_unit           numeric(8,4)  NOT NULL DEFAULT 0,
    maternity_unit        numeric(8,4)  NOT NULL DEFAULT 0,
    housing_fund_unit     numeric(8,4)  NOT NULL DEFAULT 0,
    housing_fund_personal numeric(8,4)  NOT NULL DEFAULT 0,
    base_min              numeric(12,2) NOT NULL DEFAULT 0,
    base_max              numeric(12,2) NOT NULL DEFAULT 0,
    remark                varchar(500),
    del_flag              char(1)       NOT NULL DEFAULT '0',
    tenant_id             varchar(20)   NOT NULL DEFAULT '000000',
    revision              integer       NOT NULL DEFAULT 0,
    create_by             varchar(64),
    create_time           timestamp,
    update_by             varchar(64),
    update_time           timestamp,
    CONSTRAINT pk_hr_social_scheme PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_social_scheme IS '社保公积金方案（参保城市×生效年度；比率 0~1 小数，DTO 嵌套对象拍平列存储）';
COMMENT ON COLUMN hr_social_scheme.city IS '参保城市（北京/上海等）';
COMMENT ON COLUMN hr_social_scheme.year IS '生效年度';
COMMENT ON COLUMN hr_social_scheme.pension_unit IS '养老保险单位比例（契约 pension.unit，0~1 小数如 0.16）';
COMMENT ON COLUMN hr_social_scheme.pension_personal IS '养老保险个人比例（契约 pension.personal，如 0.08）';
COMMENT ON COLUMN hr_social_scheme.medical_unit IS '医疗保险单位比例（契约 medical.unit；北京生育并入医疗故含生育口径）';
COMMENT ON COLUMN hr_social_scheme.medical_personal IS '医疗保险个人比例（契约 medical.personal）';
COMMENT ON COLUMN hr_social_scheme.unemployment_unit IS '失业保险单位比例（契约 unemployment.unit）';
COMMENT ON COLUMN hr_social_scheme.unemployment_personal IS '失业保险个人比例（契约 unemployment.personal）';
COMMENT ON COLUMN hr_social_scheme.injury_unit IS '工伤保险单位比例（契约 injury.unit，个人不缴无 personal）';
COMMENT ON COLUMN hr_social_scheme.maternity_unit IS '生育保险单位比例（契约 maternity.unit，个人不缴；北京并入医疗为 0）';
COMMENT ON COLUMN hr_social_scheme.housing_fund_unit IS '公积金单位比例（契约 housingFund.unit，北京 0.12 / 上海 0.07 演示值）';
COMMENT ON COLUMN hr_social_scheme.housing_fund_personal IS '公积金个人比例（契约 housingFund.personal）';
COMMENT ON COLUMN hr_social_scheme.base_min IS '参保基数下限（元；低于下限按下限钳位，TC-PAY-03 U8 边界）';
COMMENT ON COLUMN hr_social_scheme.base_max IS '参保基数上限（元；高于上限按上限钳位，TC-PAY-03 U9 边界）';

CREATE INDEX IF NOT EXISTS idx_hr_social_scheme_city_year ON hr_social_scheme (city, year) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 六、参保登记（基数=定薪基本工资按方案上下限钳位）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_social_enrollment (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    scheme_id           bigint        NOT NULL,
    base                numeric(12,2) NOT NULL DEFAULT 0,
    start_month         varchar(7)    NOT NULL,
    end_month           varchar(7)    NOT NULL DEFAULT '',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_social_enrollment PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_social_enrollment IS '员工参保登记（方案/基数/起缴月/停缴月；基数年度调整批量操作）';
COMMENT ON COLUMN hr_social_enrollment.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_social_enrollment.scheme_id IS '社保方案 hr_social_scheme.id';
COMMENT ON COLUMN hr_social_enrollment.base IS '参保基数（元；=当前定薪基本工资按方案 base_min/base_max 钳位）';
COMMENT ON COLUMN hr_social_enrollment.start_month IS '起缴月 yyyy-MM（契约 startMonth，入职月起缴）';
COMMENT ON COLUMN hr_social_enrollment.end_month IS '停缴月 yyyy-MM（契约 endMonth；空串=在缴，原样存取不转 null）';

CREATE INDEX IF NOT EXISTS idx_hr_social_enrollment_user   ON hr_social_enrollment (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_social_enrollment_scheme ON hr_social_enrollment (scheme_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 七、个税专项附加扣除（员工申报，HR 审核标记 reviewed）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_tax_deduction (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    kind                varchar(32)   NOT NULL,
    monthly_amount      numeric(12,2) NOT NULL DEFAULT 0,
    year                integer       NOT NULL,
    reviewed            boolean       NOT NULL DEFAULT false,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_tax_deduction PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_tax_deduction IS '个税专项附加扣除申报（仅 reviewed=true 且年度匹配的记录参与累计预扣）';
COMMENT ON COLUMN hr_tax_deduction.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_tax_deduction.kind IS '扣除类别（契约中文枚举逐字）：子女教育 / 继续教育 / 大病医疗 / 住房贷款利息 / 住房租金 / 赡养老人 / 3岁以下婴幼儿照护；大病医疗为年度汇算清缴项按月不预扣';
COMMENT ON COLUMN hr_tax_deduction.monthly_amount IS '月度扣除额（元，如子女教育 2000 / 赡养老人 3000）';
COMMENT ON COLUMN hr_tax_deduction.year IS '扣除年度（累计预扣按年度口径，跨年重置）';
COMMENT ON COLUMN hr_tax_deduction.reviewed IS 'HR 审核标记（false 不参与核算）';

CREATE INDEX IF NOT EXISTS idx_hr_tax_deduction_user_year ON hr_tax_deduction (user_id, year) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 八、薪酬核算单（状态机照前端；同期间同范围唯一有效由应用层校验——范围为 JSON 无法建唯一索引）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_payroll_run (
    id                  bigint        NOT NULL,
    month               varchar(7)    NOT NULL,
    scope_dept_ids      text          NOT NULL DEFAULT '[]',
    status              varchar(16)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    paid_time           timestamp,
    voucher             text          NOT NULL DEFAULT '[]',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_payroll_run PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_payroll_run IS '薪酬核算单（期间×部门范围；FR-PAY-06 同期间同范围唯一有效核算单由应用层幂等校验，scope 为 JSON 列不建唯一索引）';
COMMENT ON COLUMN hr_payroll_run.month IS '核算月份 yyyy-MM（契约 month，非保留字照 B0 先例保留原名）';
COMMENT ON COLUMN hr_payroll_run.scope_dept_ids IS '核算范围 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds），整块读写';
COMMENT ON COLUMN hr_payroll_run.status IS '状态机（契约 HrPayrollRunStatus 逐字）：draft 草稿 / calculated 已核算 / approved 已审批（预留）/ paid 已发放 / archived 已归档';
COMMENT ON COLUMN hr_payroll_run.process_instance_id IS '审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射）';
COMMENT ON COLUMN hr_payroll_run.paid_time IS '发放时刻 yyyy-MM-dd HH:mm:ss（契约 paidTime；未发放 DTO 为空串，落 null 应用层互映射）';
COMMENT ON COLUMN hr_payroll_run.voucher IS '发放凭证附件 JSON 文本 [{name, url}]（需求规格 FR-PAY-08 发放登记凭证附件，简报明列后端字段；冻结 DTO 不含，出参契约不扩字段）';
COMMENT ON COLUMN hr_payroll_run.create_by IS '创建人登录账号（契约 HrPayrollRun.createBy 落公共列）';
COMMENT ON COLUMN hr_payroll_run.create_time IS '创建时刻（契约 HrPayrollRun.createTime 落公共列）';

CREATE INDEX IF NOT EXISTS idx_hr_payroll_run_month  ON hr_payroll_run (month) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_payroll_run_status ON hr_payroll_run (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 九、核算明细（逐人；计税过程/薪资项快照 JSON 整块 text；签收字段照 DTO receipt/receiptTime）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_payroll_detail (
    id                    bigint        NOT NULL,
    run_id                bigint        NOT NULL,
    user_id               bigint        NOT NULL,
    gross                 numeric(12,2) NOT NULL DEFAULT 0,
    social_personal       numeric(12,2) NOT NULL DEFAULT 0,
    housing_fund_personal numeric(12,2) NOT NULL DEFAULT 0,
    tax                   numeric(12,2) NOT NULL DEFAULT 0,
    other_deduction       numeric(12,2) NOT NULL DEFAULT 0,
    net                   numeric(12,2) NOT NULL DEFAULT 0,
    tax_process           text          NOT NULL DEFAULT '{}',
    items                 text          NOT NULL DEFAULT '[]',
    receipt               boolean       NOT NULL DEFAULT false,
    receipt_time          timestamp,
    remark                varchar(500),
    del_flag              char(1)       NOT NULL DEFAULT '0',
    tenant_id             varchar(20)   NOT NULL DEFAULT '000000',
    revision              integer       NOT NULL DEFAULT 0,
    create_by             varchar(64),
    create_time           timestamp,
    update_by             varchar(64),
    update_time           timestamp,
    CONSTRAINT pk_hr_payroll_detail PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_payroll_detail IS '薪酬核算明细（核算单×员工逐人一条；工资条=本人明细+计税过程，hr:pay:payslip 本人强制）';
COMMENT ON COLUMN hr_payroll_detail.run_id IS '所属核算单 hr_payroll_run.id（未删除内 run_id+user_id 唯一，部分索引；run_id 查询由该唯一索引首列承接）';
COMMENT ON COLUMN hr_payroll_detail.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_payroll_detail.gross IS '应发合计（元；earning 项合计）';
COMMENT ON COLUMN hr_payroll_detail.social_personal IS '社保个人合计（元；养老+医疗+失业个人部分，不含公积金）';
COMMENT ON COLUMN hr_payroll_detail.housing_fund_personal IS '公积金个人（元）';
COMMENT ON COLUMN hr_payroll_detail.tax IS '本期个税预扣（元；累计预扣法 本期=累计税-已预缴 钳 0）';
COMMENT ON COLUMN hr_payroll_detail.other_deduction IS '其他扣款（元；奖惩等，演示种子为 0）';
COMMENT ON COLUMN hr_payroll_detail.net IS '实发（元；=gross-social_personal-housing_fund_personal-tax-other_deduction）';
COMMENT ON COLUMN hr_payroll_detail.tax_process IS '计税过程 JSON 整块文本（契约 taxProcess：cumulativeIncome/cumulativeDeduction/cumulativeTaxable/rate/quickDeduction/cumulativeTax/prepaid），逐人留痕可展开';
COMMENT ON COLUMN hr_payroll_detail.items IS '薪资项快照 JSON 整块文本（契约 items [{name, amount, source}]；扣款项以负数入 items，Σitems=应发-社保公积金-个税）';
COMMENT ON COLUMN hr_payroll_detail.receipt IS '工资条是否签收（契约 receipt:boolean；简报措辞 sign_status 以冻结 DTO 为准落本列）';
COMMENT ON COLUMN hr_payroll_detail.receipt_time IS '签收时刻 yyyy-MM-dd HH:mm:ss（契约 receiptTime；简报措辞 sign_time 以冻结 DTO 为准落本列；未签收 DTO 空串落 null 应用层互映射）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_payroll_detail ON hr_payroll_detail (run_id, user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_payroll_detail_user ON hr_payroll_detail (user_id) WHERE del_flag = '0';