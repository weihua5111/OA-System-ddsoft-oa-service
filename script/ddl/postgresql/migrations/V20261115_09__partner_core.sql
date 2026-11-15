-- ============================================================================
-- V20261115_09 伙伴关系管理 · 核心域 schema（20261115-chenweihua）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   字段以附录 A 为准；公共列与分层纪律以 00 卷为准；语义以 01 卷为准。
-- 目标库  ：PostgreSQL @ localhost:5432 / db=postgres（oa-postgres 容器）
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN。
--
-- 🔴 与 crm 域（V20261026_01）的口径差异（00 卷明确规定，刻意为之）：
--   1. JSON 一律 text 列（roles / tag_ids / category_ids），不是 jsonb；
--   2. create_by / update_by 是 varchar(64) 登录账号字符串，不是 bigint；
--   3. 契约 boolean 字段（is_primary 等）用 PG boolean，MyBatis 直接映射 Boolean；
--   4. 唯一索引一律部分索引 WHERE del_flag='0'（逻辑删后编号可复用）。
--
-- 公共列（00 卷）：id int8 雪花 / del_flag char(1) '0' / version int4 0 /
--   tenant_id varchar(20) '000000' / create_by varchar(64) / create_time /
--   update_by varchar(64) / update_time / remark varchar(500)。
-- 金额一律 numeric(18,2)，单位万元；日期 date；时间戳 timestamp。
-- 本脚本 10 表：fe_partner / contact / qualification / follow / change_log /
--   grade_log / contract_rel / relation / category / tag。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、伙伴主档
-- ----------------------------------------------------------------------------

-- 伙伴主档：伙伴关系管理的核心主体。roles 按角色独立评级（同一伙伴供应商维度
-- 与经销商维度等级可不同），角色/标签/分类随主记录整体读写，落 text JSON 不另建关联表。
CREATE TABLE IF NOT EXISTS fe_partner (
    id                  bigint        NOT NULL,
    partner_no          varchar(64)   NOT NULL,
    name                varchar(200)  NOT NULL,
    short_name          varchar(100),
    credit_code         varchar(64),
    legal_person        varchar(64),
    register_capital    numeric(18,2),
    establish_date      date,
    industry            varchar(64),
    scale               varchar(32),
    province            varchar(64),
    city                varchar(64),
    address             varchar(255),
    website             varchar(255),
    status              varchar(32)   NOT NULL DEFAULT 'potential',
    source              varchar(32)   NOT NULL DEFAULT 'manual',
    owner_id            bigint,
    owner_name          varchar(64),
    dept_id             bigint,
    dept_name           varchar(64),
    roles               text          NOT NULL DEFAULT '[]',
    tag_ids             text          NOT NULL DEFAULT '[]',
    category_ids        text          NOT NULL DEFAULT '[]',
    last_follow_time    timestamp,
    annual_amount       numeric(18,2) NOT NULL DEFAULT 0,
    risk_score          integer       NOT NULL DEFAULT 0,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_fe_partner PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner IS '伙伴主档';
COMMENT ON COLUMN fe_partner.id IS '雪花 ID（应用层生成，字符串出参）';
COMMENT ON COLUMN fe_partner.partner_no IS '伙伴编号 HB+雪花，唯一（部分索引）';
COMMENT ON COLUMN fe_partner.name IS '伙伴全称';
COMMENT ON COLUMN fe_partner.short_name IS '简称';
COMMENT ON COLUMN fe_partner.credit_code IS '统一社会信用代码，查重依据（部分唯一索引）';
COMMENT ON COLUMN fe_partner.legal_person IS '法定代表人';
COMMENT ON COLUMN fe_partner.register_capital IS '注册资本（万元）';
COMMENT ON COLUMN fe_partner.establish_date IS '成立日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner.industry IS '所属行业';
COMMENT ON COLUMN fe_partner.scale IS '企业规模';
COMMENT ON COLUMN fe_partner.province IS '省';
COMMENT ON COLUMN fe_partner.city IS '市';
COMMENT ON COLUMN fe_partner.address IS '详细地址';
COMMENT ON COLUMN fe_partner.website IS '官网';
COMMENT ON COLUMN fe_partner.status IS '生命周期：potential 潜在 / registered 已注册 / auditing 审核中 / qualified 合格 / frozen 冻结 / blacklisted 已拉黑 / exited 已退出';
COMMENT ON COLUMN fe_partner.source IS '来源：manual 手动 / import 导入 / invite 邀请 / portal 门户自助';
COMMENT ON COLUMN fe_partner.owner_id IS '归属人 userId（数据权限收敛依据）';
COMMENT ON COLUMN fe_partner.owner_name IS '归属人姓名（冗余展示）';
COMMENT ON COLUMN fe_partner.dept_id IS '归属部门 deptId（dept 档收敛依据）';
COMMENT ON COLUMN fe_partner.dept_name IS '归属部门名称（冗余展示）';
COMMENT ON COLUMN fe_partner.roles IS '角色列表 JSON 文本 [{type, grade, status, qualifiedDate, isTemporary?, expireDate?}]，按角色独立评级';
COMMENT ON COLUMN fe_partner.tag_ids IS '标签 id 数组 JSON 文本';
COMMENT ON COLUMN fe_partner.category_ids IS '分类 id 数组 JSON 文本';
COMMENT ON COLUMN fe_partner.last_follow_time IS '最后跟进时间（新增跟进时系统维护）';
COMMENT ON COLUMN fe_partner.annual_amount IS '年度合作金额（万元）';
COMMENT ON COLUMN fe_partner.risk_score IS '风险评分 0~100，越高越危险';
COMMENT ON COLUMN fe_partner.version IS '乐观锁版本号：新建置 1，updateById 自动 +1（@Version 拦截器）';
COMMENT ON COLUMN fe_partner.create_by IS '创建人登录账号（varchar，区别于 crm 的 bigint）';
COMMENT ON COLUMN fe_partner.update_by IS '更新人登录账号';

CREATE INDEX IF NOT EXISTS idx_partner_owner   ON fe_partner (owner_id);
CREATE INDEX IF NOT EXISTS idx_partner_dept    ON fe_partner (dept_id);
CREATE INDEX IF NOT EXISTS idx_partner_status  ON fe_partner (status);
CREATE INDEX IF NOT EXISTS idx_partner_name    ON fe_partner (name);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_no ON fe_partner (partner_no) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_credit_code ON fe_partner (credit_code)
    WHERE del_flag = '0' AND credit_code IS NOT NULL AND credit_code <> '';


-- ----------------------------------------------------------------------------
-- 二、联系人
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_contact (
    id              bigint       NOT NULL,
    partner_id      bigint       NOT NULL,
    name            varchar(64)  NOT NULL,
    title           varchar(64),
    decision_role   varchar(32),
    phone           varchar(32),
    email           varchar(128),
    is_primary      boolean      NOT NULL DEFAULT false,
    remark          varchar(500),
    del_flag        char(1)      NOT NULL DEFAULT '0',
    tenant_id       varchar(20)  NOT NULL DEFAULT '000000',
    version         integer      NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_contact PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_contact IS '伙伴联系人';
COMMENT ON COLUMN fe_partner_contact.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_contact.name IS '联系人姓名';
COMMENT ON COLUMN fe_partner_contact.title IS '职务';
COMMENT ON COLUMN fe_partner_contact.decision_role IS '决策链角色：decision 决策人 / user 使用人 / finance 财务';
COMMENT ON COLUMN fe_partner_contact.phone IS '电话';
COMMENT ON COLUMN fe_partner_contact.email IS '邮箱';
COMMENT ON COLUMN fe_partner_contact.is_primary IS '是否主联系人（每伙伴至多一个，部分唯一索引兜底，服务端收敛）';

CREATE INDEX IF NOT EXISTS idx_partner_contact_partner ON fe_partner_contact (partner_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_contact_primary ON fe_partner_contact (partner_id)
    WHERE del_flag = '0' AND is_primary = true;


-- ----------------------------------------------------------------------------
-- 三、资质证照
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_qualification (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    qual_type       varchar(64),
    qual_name       varchar(200),
    cert_no         varchar(128),
    issue_org       varchar(200),
    issue_date      date,
    expire_date     date,
    status          varchar(32)   NOT NULL DEFAULT 'valid',
    file_name       varchar(255),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_qualification PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_qualification IS '伙伴资质证照';
COMMENT ON COLUMN fe_partner_qualification.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_qualification.qual_type IS '资质类型（营业执照 / ISO9001 / 行业许可等）';
COMMENT ON COLUMN fe_partner_qualification.qual_name IS '证照名称';
COMMENT ON COLUMN fe_partner_qualification.cert_no IS '证书编号';
COMMENT ON COLUMN fe_partner_qualification.issue_org IS '发证机构';
COMMENT ON COLUMN fe_partner_qualification.issue_date IS '发证日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_qualification.expire_date IS '到期日期 yyyy-MM-dd（30/15/7 天梯度预警依据）';
COMMENT ON COLUMN fe_partner_qualification.status IS 'valid 有效 / expiring 临期 / expired 已过期 / revoked 已吊销';
COMMENT ON COLUMN fe_partner_qualification.file_name IS '附件文件名（文件实体走 fe_file 域）';

CREATE INDEX IF NOT EXISTS idx_partner_qual_partner ON fe_partner_qualification (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_qual_status  ON fe_partner_qualification (status);
CREATE INDEX IF NOT EXISTS idx_partner_qual_expire  ON fe_partner_qualification (expire_date);


-- ----------------------------------------------------------------------------
-- 四、跟进记录
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_follow (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    follow_type     varchar(32),
    content         text,
    next_plan       varchar(500),
    next_time       timestamp,
    follower_name   varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_follow PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_follow IS '伙伴跟进记录';
COMMENT ON COLUMN fe_partner_follow.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_follow.follow_type IS '跟进方式：phone 电话 / visit 拜访 / online 线上 / meeting 会议 / other 其他';
COMMENT ON COLUMN fe_partner_follow.content IS '跟进内容（必填）';
COMMENT ON COLUMN fe_partner_follow.next_plan IS '下一步计划';
COMMENT ON COLUMN fe_partner_follow.next_time IS '下次跟进时间';
COMMENT ON COLUMN fe_partner_follow.follower_name IS '跟进人姓名';
COMMENT ON COLUMN fe_partner_follow.create_time IS '跟进时间（契约 createTime 字段映射此列）';

CREATE INDEX IF NOT EXISTS idx_partner_follow_partner ON fe_partner_follow (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_follow_time    ON fe_partner_follow (create_time);


-- ----------------------------------------------------------------------------
-- 五、变更流水（只写不改）
-- ----------------------------------------------------------------------------

-- 01 卷 §1.6：changelog 任何人不得 UPDATE/DELETE。状态流转、档案合并、
-- 敏感变更生效等副作用都写这里；reason_code 记录状态流转原因码（N10）。
CREATE TABLE IF NOT EXISTS fe_partner_change_log (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    change_type     varchar(64),
    field_name      varchar(128),
    old_value       text,
    new_value       text,
    operator        varchar(64),
    reason_code     varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_change_log PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_change_log IS '伙伴变更流水（只写不改，禁止 UPDATE/DELETE）';
COMMENT ON COLUMN fe_partner_change_log.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_change_log.change_type IS '变更类型（status 状态流转 / merge 合并 / sensitive 敏感变更 / field 字段修改等）';
COMMENT ON COLUMN fe_partner_change_log.field_name IS '变更字段名';
COMMENT ON COLUMN fe_partner_change_log.old_value IS '旧值（长文本/JSON 用 text）';
COMMENT ON COLUMN fe_partner_change_log.new_value IS '新值';
COMMENT ON COLUMN fe_partner_change_log.operator IS '操作人姓名（展示用；登录账号在 create_by）';
COMMENT ON COLUMN fe_partner_change_log.reason_code IS '状态流转原因码（N10）：quota_exceeded / credit_exceeded / compliance_frozen / risk_review / no_business / contract_expired / manual / blacklist';
COMMENT ON COLUMN fe_partner_change_log.create_time IS '变更时间（契约 createTime 字段映射此列）';

CREATE INDEX IF NOT EXISTS idx_partner_changelog_partner ON fe_partner_change_log (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_changelog_time    ON fe_partner_change_log (create_time);


-- ----------------------------------------------------------------------------
-- 六、等级调整流水（只写不改）
-- ----------------------------------------------------------------------------

-- 🔴 role_id 口径说明：新契约形状下角色落 fe_partner.roles JSON（无独立角色表），
-- 因此 role_id 存 partner_role_type 代码（supplier / dealer / …），不是 bigint 外键。
-- 调级走 POST /partner/info/role/grade，写本表 + 同步 roles[].grade。
CREATE TABLE IF NOT EXISTS fe_partner_grade_log (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    role_id         varchar(32)   NOT NULL,
    old_grade       varchar(8),
    new_grade       varchar(8)    NOT NULL,
    reason          varchar(500),
    process_inst_id varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_grade_log PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_grade_log IS '伙伴等级调整流水（只写不改）';
COMMENT ON COLUMN fe_partner_grade_log.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_grade_log.role_id IS '角色标识：存 partner_role_type 代码（roles 落 JSON 无独立角色表，此列非外键）';
COMMENT ON COLUMN fe_partner_grade_log.old_grade IS '调级前等级 A~E（首次评级为空）';
COMMENT ON COLUMN fe_partner_grade_log.new_grade IS '调级后等级 A~E';
COMMENT ON COLUMN fe_partner_grade_log.reason IS '调级原因（必填）';
COMMENT ON COLUMN fe_partner_grade_log.process_inst_id IS '审批流程实例 id 预留（决策 D1：只预留不实现 Flowable 对接）';

CREATE INDEX IF NOT EXISTS idx_partner_gradelog_partner ON fe_partner_grade_log (partner_id);


-- ----------------------------------------------------------------------------
-- 七、合同关联 / 客户关联（共用一表，contract_type 区分）
-- ----------------------------------------------------------------------------

-- 01 卷 §1.1：前端 db.contracts 只有一个集合，contractType 区分 contract / customer，
-- 后端不另建客户关联资源。status 是中文枚举（前端类型逐字）：履行中 / 已到期 / 待签署。
CREATE TABLE IF NOT EXISTS fe_partner_contract_rel (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    contract_no     varchar(64),
    contract_name   varchar(200),
    contract_type   varchar(32),
    amount          numeric(18,2),
    sign_date       date,
    expire_date     date,
    status          varchar(32),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_contract_rel PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_contract_rel IS '伙伴合同/客户关联（contract_type 区分，共用一表）';
COMMENT ON COLUMN fe_partner_contract_rel.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_contract_rel.contract_no IS '合同编号';
COMMENT ON COLUMN fe_partner_contract_rel.contract_name IS '合同名称';
COMMENT ON COLUMN fe_partner_contract_rel.contract_type IS '关联类型：contract 合同 / customer 客户关联';
COMMENT ON COLUMN fe_partner_contract_rel.amount IS '合同金额（万元）';
COMMENT ON COLUMN fe_partner_contract_rel.sign_date IS '签署日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_contract_rel.expire_date IS '到期日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_contract_rel.status IS '中文枚举（前端逐字）：履行中 / 已到期 / 待签署';

CREATE INDEX IF NOT EXISTS idx_partner_contractrel_partner ON fe_partner_contract_rel (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_contractrel_type    ON fe_partner_contract_rel (contract_type);


-- ----------------------------------------------------------------------------
-- 八、伙伴间关系
-- ----------------------------------------------------------------------------

-- desc 近保留字，落库列名 relation_desc，Converter 映射契约字段 desc。
CREATE TABLE IF NOT EXISTS fe_partner_relation (
    id                  bigint        NOT NULL,
    partner_id          bigint        NOT NULL,
    related_partner_id  bigint,
    related_name        varchar(200),
    relation_type       varchar(32),
    relation_desc       varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_fe_partner_relation PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_relation IS '伙伴间关系（股权 / 母子 / 同一法人等）';
COMMENT ON COLUMN fe_partner_relation.partner_id IS '主体伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_relation.related_partner_id IS '关联伙伴 fe_partner.id（可为空：关联外部未建档主体）';
COMMENT ON COLUMN fe_partner_relation.related_name IS '关联伙伴名称（冗余展示）';
COMMENT ON COLUMN fe_partner_relation.relation_type IS '关系类型：equity 股权关联 / parent_child 母子公司 / same_legal 同一法人 / other 其他';
COMMENT ON COLUMN fe_partner_relation.relation_desc IS '关系描述（契约字段 desc，避开近保留字）';

CREATE INDEX IF NOT EXISTS idx_partner_relation_partner ON fe_partner_relation (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_relation_related ON fe_partner_relation (related_partner_id);


-- ----------------------------------------------------------------------------
-- 九、分类树（company 档：公司级基础字典，跨部门共享，豁免 owner 收敛）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_category (
    id              bigint        NOT NULL,
    parent_id       bigint,
    name            varchar(100)  NOT NULL,
    code            varchar(64),
    type            varchar(32)   NOT NULL DEFAULT 'purchase',
    sort            integer       NOT NULL DEFAULT 0,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_category PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_category IS '伙伴分类树（采购品类 / 渠道类型双树，company 档）';
COMMENT ON COLUMN fe_partner_category.parent_id IS '父分类 id（根节点为 NULL）';
COMMENT ON COLUMN fe_partner_category.name IS '分类名称';
COMMENT ON COLUMN fe_partner_category.code IS '分类编码（同类型内唯一，部分索引）';
COMMENT ON COLUMN fe_partner_category.type IS 'purchase 采购品类 / channel 渠道类型';
COMMENT ON COLUMN fe_partner_category.sort IS '排序号';

CREATE INDEX IF NOT EXISTS idx_partner_category_parent ON fe_partner_category (parent_id);
CREATE INDEX IF NOT EXISTS idx_partner_category_type   ON fe_partner_category (type);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_category_code ON fe_partner_category (type, code)
    WHERE del_flag = '0' AND code IS NOT NULL AND code <> '';


-- ----------------------------------------------------------------------------
-- 十、标签（company 档，同分类）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_tag (
    id              bigint        NOT NULL,
    name            varchar(64)   NOT NULL,
    color           varchar(32),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_tag PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_tag IS '伙伴标签（company 档，自定义标签 + 多标签分群）';
COMMENT ON COLUMN fe_partner_tag.name IS '标签名（未删除内唯一）';
COMMENT ON COLUMN fe_partner_tag.color IS '标签颜色（前端展示色值）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_tag_name ON fe_partner_tag (name) WHERE del_flag = '0';