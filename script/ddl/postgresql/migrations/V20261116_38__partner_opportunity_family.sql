-- ============================================================================
-- V20261116_38 伙伴关系管理 · 05 卷机会服务与治理域：专项族 opportunity 6 表（纯 DDL，无业务种子）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.2（商机与联合方案专用接口）+ 附录 A.100.9（Opportunity/Lead/JointSolution/Milestone/WinReview/EcoCert）。
-- 真源：oa-web src/views/partner/demo/opportunity.ts（odb 形状）。
-- 口径与 V20261116_37 完全一致（varchar 审计 / 幂等 DDL / 金额 numeric(18,2) / 比率 numeric(9,6)）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 6 新表：
--   fe_partner_opportunity      专项商机（owner 档，自有归属列；阶段 lead/qualified/proposal/negotiation/won/lost）
--   fe_partner_lead             线索（owner 档，自有归属列；status new/following/converted/invalid）
--   fe_partner_joint_solution   联合方案（owner 档，自有归属列；status draft/reviewing/approved/rejected，create 直接 reviewing）
--   fe_partner_milestone        里程碑（子资源，归属借父商机推导，无 owner_id/dept_id 列）
--   fe_partner_win_review       赢单/丢单复盘（子资源，close/backfill 动作生成，归属借父商机）
--   fe_partner_eco_cert         生态认证（子资源，归属借父伙伴主档推导，无 owner_id/dept_id 列）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 与桥接 fe_partner_joint_opportunity / fe_partner_certification 是两套形状，各自独立建表不复用。
--   * solution_status 从 demo（reviewing），契约 §5.11 枚举表 submitted 为漂移值，不采用。
--   * lead_status 含 invalid（demo 四值），契约 §5.11 枚举表漏列 invalid，按 demo 补齐。
--   * oppNo/leadNo/solNo 服务端生成「前缀+雪花」（01~04 卷编号先例），demo 的年份序号仅演示态。
--   * 日期列 date（created_at/expected_close_at/due_at/done_at/valid_from/valid_to），
--     实体对外 yyyy-MM-dd 文本，Converter 显式转换。
--   * 无业务种子：lead/milestone/eco_cert 契约未定义 create 端点，运行期数据经动作端点
--     （close→win_review、convert→opportunity）与后续契约修订入口创建。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、专项商机 fe_partner_opportunity（owner 档，opportunity.ts Opportunity）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_opportunity (
    id                bigint        NOT NULL,
    opp_no            varchar(64)   NOT NULL,
    title             varchar(256)  NOT NULL,
    partner_id        bigint        NOT NULL,
    customer_name     varchar(128)  NOT NULL,
    region            varchar(64)   NOT NULL,
    line              varchar(64)   NOT NULL,
    expected_amount   numeric(18,2) NOT NULL DEFAULT 0,
    stage             varchar(16)   NOT NULL DEFAULT 'lead',
    source            varchar(32)   NOT NULL DEFAULT '伙伴报备',
    owner             varchar(64)   NOT NULL DEFAULT '',
    created_at        date,
    expected_close_at date,
    close_note        varchar(500),
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_opportunity PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_opportunity IS '专项商机（05 卷 §5.2 opportunity 族，opportunity.ts Opportunity；与桥接 fe_partner_joint_opportunity 两套形状）';
COMMENT ON COLUMN fe_partner_opportunity.opp_no IS '商机编号（服务端生成 OPP+雪花）';
COMMENT ON COLUMN fe_partner_opportunity.partner_id IS '报备伙伴主档 id（必须 qualified）';
COMMENT ON COLUMN fe_partner_opportunity.expected_amount IS '预计金额（万元）';
COMMENT ON COLUMN fe_partner_opportunity.stage IS 'opp_stage：lead 线索 / qualified 已验证 / proposal 方案中 / negotiation 商务中 / won 赢单 / lost 丢单';
COMMENT ON COLUMN fe_partner_opportunity.source IS '来源：伙伴报备 / 自拓 / 转介绍 / 市场活动';
COMMENT ON COLUMN fe_partner_opportunity.owner IS '我方负责人姓名文本（与归属 owner_id 并存）';
COMMENT ON COLUMN fe_partner_opportunity.created_at IS '创建日期 yyyy-MM-dd（业务字段，区别于审计 create_time）';
COMMENT ON COLUMN fe_partner_opportunity.expected_close_at IS '预计关闭日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_opportunity.close_note IS '关闭时记录（赢单/丢单原因）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_opportunity_owner ON fe_partner_opportunity (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_opportunity_dept ON fe_partner_opportunity (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_opportunity_partner ON fe_partner_opportunity (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_opportunity_stage ON fe_partner_opportunity (del_flag, stage);


-- ----------------------------------------------------------------------------
-- 二、线索 fe_partner_lead（owner 档，opportunity.ts Lead）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_lead (
    id                bigint        NOT NULL,
    lead_no           varchar(64)   NOT NULL,
    company           varchar(128)  NOT NULL,
    contact           varchar(64)   NOT NULL DEFAULT '',
    region            varchar(64)   NOT NULL DEFAULT '',
    intent_line       varchar(64)   NOT NULL DEFAULT '',
    source            varchar(32)   NOT NULL DEFAULT '伙伴报备',
    status            varchar(16)   NOT NULL DEFAULT 'new',
    created_at        date,
    converted_opp_id  bigint,
    note              varchar(500),
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_lead PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_lead IS '线索（05 卷 §5.2 opportunity 族，opportunity.ts Lead；契约未定义 create 端点，转化走 lead/convert）';
COMMENT ON COLUMN fe_partner_lead.lead_no IS '线索编号（服务端生成 LD+雪花）';
COMMENT ON COLUMN fe_partner_lead.company IS '公司名称';
COMMENT ON COLUMN fe_partner_lead.contact IS '联系人';
COMMENT ON COLUMN fe_partner_lead.intent_line IS '意向产品线';
COMMENT ON COLUMN fe_partner_lead.source IS '来源：伙伴报备 / 市场活动 / 官网注册 / 转介绍';
COMMENT ON COLUMN fe_partner_lead.status IS 'lead_status：new 新建 / following 跟进中 / converted 已转化 / invalid 无效';
COMMENT ON COLUMN fe_partner_lead.converted_opp_id IS '转化后的商机 id（converted 时回写）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_lead_owner ON fe_partner_lead (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_lead_dept ON fe_partner_lead (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_lead_status ON fe_partner_lead (del_flag, status);


-- ----------------------------------------------------------------------------
-- 三、联合方案 fe_partner_joint_solution（owner 档，opportunity.ts JointSolution）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_joint_solution (
    id                bigint        NOT NULL,
    sol_no            varchar(64)   NOT NULL,
    title             varchar(256)  NOT NULL,
    opp_id            bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    status            varchar(16)   NOT NULL DEFAULT 'reviewing',
    our_share         numeric(9,6)  NOT NULL DEFAULT 0,
    partner_share     numeric(9,6)  NOT NULL DEFAULT 0,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    submitted_by      varchar(64)   NOT NULL,
    reviewed_by       varchar(64),
    review_note       varchar(500),
    created_at        date,
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_joint_solution PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_joint_solution IS '联合方案（05 卷 §5.2 opportunity 族，opportunity.ts JointSolution；create 直接 reviewing，审批通过才生效）';
COMMENT ON COLUMN fe_partner_joint_solution.sol_no IS '方案编号（服务端生成 SOL+雪花）';
COMMENT ON COLUMN fe_partner_joint_solution.opp_id IS '所属商机 id';
COMMENT ON COLUMN fe_partner_joint_solution.partner_id IS '伙伴 id（取自所属商机，不接受客户端入参）';
COMMENT ON COLUMN fe_partner_joint_solution.status IS 'solution_status：draft 草稿 / reviewing 待审批 / approved 已生效 / rejected 已驳回（从 demo，§5.11 submitted 为漂移值）';
COMMENT ON COLUMN fe_partner_joint_solution.our_share IS '我方分成 0–1，与 partner_share 合计必须为 1';
COMMENT ON COLUMN fe_partner_joint_solution.partner_share IS '伙伴分成 0–1，不得超过 SHARE_CAP=0.5';
COMMENT ON COLUMN fe_partner_joint_solution.amount IS '方案金额（万元）';
COMMENT ON COLUMN fe_partner_joint_solution.submitted_by IS '提交人（复核人不得与之相同）';
COMMENT ON COLUMN fe_partner_joint_solution.reviewed_by IS '复核人';
COMMENT ON COLUMN fe_partner_joint_solution.review_note IS '审批意见';
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_solution_owner ON fe_partner_joint_solution (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_solution_dept ON fe_partner_joint_solution (del_flag, dept_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_solution_opp ON fe_partner_joint_solution (del_flag, opp_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_joint_solution_status ON fe_partner_joint_solution (del_flag, status);


-- ----------------------------------------------------------------------------
-- 四、里程碑 fe_partner_milestone（子资源，归属借父商机，opportunity.ts Milestone）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_milestone (
    id                bigint        NOT NULL,
    opp_id            bigint        NOT NULL,
    name              varchar(128)  NOT NULL,
    owner             varchar(64)   NOT NULL DEFAULT '',
    due_at            date,
    status            varchar(16)   NOT NULL DEFAULT 'pending',
    done_at           date,
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_milestone PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_milestone IS '商机里程碑（05 卷 §5.2 opportunity 族子资源；归属借父商机推导，无 owner_id/dept_id 列；契约未定义 create 端点）';
COMMENT ON COLUMN fe_partner_milestone.opp_id IS '所属商机 id';
COMMENT ON COLUMN fe_partner_milestone.owner IS '里程碑负责人姓名文本';
COMMENT ON COLUMN fe_partner_milestone.due_at IS '截止日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_milestone.status IS 'pending 待完成 / done 已完成';
COMMENT ON COLUMN fe_partner_milestone.done_at IS '完成日期 yyyy-MM-dd（complete 动作回写）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_milestone_opp ON fe_partner_milestone (del_flag, opp_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_milestone_status ON fe_partner_milestone (del_flag, status);


-- ----------------------------------------------------------------------------
-- 五、赢单/丢单复盘 fe_partner_win_review（子资源，close/backfill 生成，opportunity.ts WinReview）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_win_review (
    id                bigint        NOT NULL,
    opp_id            bigint        NOT NULL,
    result            varchar(8)    NOT NULL,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    reason            varchar(500)  NOT NULL,
    lessons           varchar(500)  NOT NULL,
    reviewer          varchar(64)   NOT NULL,
    created_at        date,
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_win_review PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_win_review IS '赢单/丢单复盘（05 卷 §5.2 opportunity 族子资源；close 同步生成、review 补录，一个商机一条）';
COMMENT ON COLUMN fe_partner_win_review.opp_id IS '所属商机 id';
COMMENT ON COLUMN fe_partner_win_review.result IS 'won 赢单 / lost 丢单';
COMMENT ON COLUMN fe_partner_win_review.amount IS '商机预计金额快照（万元）';
COMMENT ON COLUMN fe_partner_win_review.reason IS '赢单/丢单原因';
COMMENT ON COLUMN fe_partner_win_review.lessons IS '经验教训';
COMMENT ON COLUMN fe_partner_win_review.reviewer IS '复盘人';
CREATE INDEX IF NOT EXISTS idx_fe_partner_win_review_opp ON fe_partner_win_review (del_flag, opp_id);


-- ----------------------------------------------------------------------------
-- 六、生态认证 fe_partner_eco_cert（子资源，归属借父伙伴主档，opportunity.ts EcoCert）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_eco_cert (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    level             varchar(16)   NOT NULL,
    status            varchar(16)   NOT NULL DEFAULT 'active',
    valid_from        date,
    valid_to          date,
    certified_by      varchar(64)   NOT NULL DEFAULT '',
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_eco_cert PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_eco_cert IS '生态认证（05 卷 §5.2 opportunity 族子资源；归属借父伙伴主档推导；与桥接 fe_partner_certification 两套形状；契约未定义 create 端点，续期走 cert/renew）';
COMMENT ON COLUMN fe_partner_eco_cert.partner_id IS '伙伴主档 id';
COMMENT ON COLUMN fe_partner_eco_cert.level IS 'cert_level：registered 注册伙伴 / certified 认证伙伴 / gold 金牌伙伴 / strategic 战略伙伴';
COMMENT ON COLUMN fe_partner_eco_cert.status IS 'cert_status：active 生效中 / expired 已过期 / suspended 已暂停';
COMMENT ON COLUMN fe_partner_eco_cert.valid_from IS '生效日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_eco_cert.valid_to IS '失效日期 yyyy-MM-dd（renew 必须晚于今天且晚于原值）';
COMMENT ON COLUMN fe_partner_eco_cert.certified_by IS '认证人';
CREATE INDEX IF NOT EXISTS idx_fe_partner_eco_cert_partner ON fe_partner_eco_cert (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_eco_cert_status ON fe_partner_eco_cert (del_flag, status);
