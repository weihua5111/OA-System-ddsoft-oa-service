-- ============================================================================
-- V20261115_10 伙伴关系管理 · 准入与风险治理域 schema（20261115-chenweihua）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   字段以附录 A 为准；公共列与分层纪律以 00 卷为准；语义以 01 卷为准。
-- 口径与 V20261115_09 完全一致（text JSON / varchar 审计 / boolean / 部分唯一索引）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 6 表：fe_partner_admission / blacklist / invitation / tier /
--   review_plan / sensitive_change。
-- kyb_check 是 P3（Q5 拍板：手工核验先行），本期不建表。
-- 审批预留（决策 D1，只预留不实现）：admission / blacklist / review_plan
--   带 process_inst_id varchar(64) 默认 null，不写任何 Flowable 对接代码。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、准入申请
-- ----------------------------------------------------------------------------

-- X4 门禁（旧 P0 契约保留口径）：负债率 > 0.85 判 risk、加权总分 < 70 拒通过
-- （权重 0.22/0.20/0.15/0.18/0.15/0.10）。form_data 存评分卡输入快照，
-- 是内部存储列（附录 A 响应不含），避免后续实现审核门禁时再补迁移。
CREATE TABLE IF NOT EXISTS fe_partner_admission (
    id              bigint        NOT NULL,
    admission_no    varchar(64)   NOT NULL,
    partner_id      bigint,
    partner_name    varchar(200),
    role_type       varchar(32),
    source          varchar(32)   NOT NULL DEFAULT 'manual',
    status          varchar(32)   NOT NULL DEFAULT 'draft',
    submit_date     date,
    review_by       varchar(64),
    review_time     timestamp,
    review_opinion  varchar(1000),
    score           numeric(5,2),
    form_data       text,
    process_inst_id varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_admission PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_admission IS '伙伴准入申请';
COMMENT ON COLUMN fe_partner_admission.admission_no IS '准入单号（部分唯一索引）';
COMMENT ON COLUMN fe_partner_admission.partner_id IS '关联伙伴 fe_partner.id（邀请转正前可为空）';
COMMENT ON COLUMN fe_partner_admission.partner_name IS '伙伴名称（冗余展示）';
COMMENT ON COLUMN fe_partner_admission.role_type IS '申请角色：supplier / dealer / service / agent / isv / outsourcer / strategic';
COMMENT ON COLUMN fe_partner_admission.source IS '来源：manual 手动 / import 导入 / invite 邀请 / portal 门户自助';
COMMENT ON COLUMN fe_partner_admission.status IS 'draft 草稿 / submitted 已提交 / approved 已通过 / rejected 已驳回 / cancelled 已取消';
COMMENT ON COLUMN fe_partner_admission.submit_date IS '提交日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_admission.review_by IS '审核人姓名';
COMMENT ON COLUMN fe_partner_admission.review_time IS '审核时间';
COMMENT ON COLUMN fe_partner_admission.review_opinion IS '审核意见（驳回必填）';
COMMENT ON COLUMN fe_partner_admission.score IS '准入评分（加权总分 0~100，X4 门禁 <70 拒通过）';
COMMENT ON COLUMN fe_partner_admission.form_data IS '准入表单/评分卡输入快照 JSON 文本（内部列，供 X4 门禁：负债率>0.85 判 risk）';
COMMENT ON COLUMN fe_partner_admission.process_inst_id IS '审批流程实例 id 预留（决策 D1：只预留不实现）';

CREATE INDEX IF NOT EXISTS idx_partner_admission_partner ON fe_partner_admission (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_admission_status  ON fe_partner_admission (status);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_admission_no ON fe_partner_admission (admission_no) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 二、黑名单 / 灰名单
-- ----------------------------------------------------------------------------

-- 列入 → 伙伴主档置 blacklisted 并写状态流转流水（原因码 blacklist）；
-- 解禁 → 主档回 frozen（不是 qualified，需重新准入审核）。
-- 同一伙伴至多一条生效记录（部分唯一索引兜底）。
CREATE TABLE IF NOT EXISTS fe_partner_blacklist (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    partner_name    varchar(200),
    type            varchar(16)   NOT NULL DEFAULT 'black',
    reason          varchar(1000),
    effective_date  date,
    status          varchar(16)   NOT NULL DEFAULT 'active',
    scope           varchar(32),
    release_reason  varchar(1000),
    release_by      varchar(64),
    release_time    timestamp,
    process_inst_id varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_blacklist PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_blacklist IS '伙伴黑名单/灰名单';
COMMENT ON COLUMN fe_partner_blacklist.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_blacklist.partner_name IS '伙伴名称（冗余展示）';
COMMENT ON COLUMN fe_partner_blacklist.type IS 'black 黑名单 / gray 灰名单';
COMMENT ON COLUMN fe_partner_blacklist.reason IS '列入原因（必填）';
COMMENT ON COLUMN fe_partner_blacklist.effective_date IS '生效日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_blacklist.status IS 'active 生效中 / released 已解除';
COMMENT ON COLUMN fe_partner_blacklist.scope IS '生效范围：group 集团 / company 本公司';
COMMENT ON COLUMN fe_partner_blacklist.release_reason IS '解禁原因（解禁必填）';
COMMENT ON COLUMN fe_partner_blacklist.release_by IS '解禁操作人姓名';
COMMENT ON COLUMN fe_partner_blacklist.release_time IS '解禁时间（内部留痕列）';
COMMENT ON COLUMN fe_partner_blacklist.process_inst_id IS '审批流程实例 id 预留（决策 D1：只预留不实现）';

CREATE INDEX IF NOT EXISTS idx_partner_blacklist_partner ON fe_partner_blacklist (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_blacklist_status  ON fe_partner_blacklist (status);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_blacklist_active ON fe_partner_blacklist (partner_id)
    WHERE del_flag = '0' AND status = 'active';


-- ----------------------------------------------------------------------------
-- 三、邀请
-- ----------------------------------------------------------------------------

-- token / invite_no 由后端生成（默认 7 天有效期）；inviter_id 是 owner 档收敛依据
-- （内部列，附录 A 只暴露 inviterName）。
CREATE TABLE IF NOT EXISTS fe_partner_invitation (
    id              bigint        NOT NULL,
    invite_no       varchar(64)   NOT NULL,
    partner_name    varchar(200),
    role_type       varchar(32),
    invitee_contact varchar(128),
    invitee_phone   varchar(32),
    token           varchar(128)  NOT NULL,
    expire_time     timestamp,
    status          varchar(16)   NOT NULL DEFAULT 'pending',
    inviter_id      bigint,
    inviter_name    varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_invitation PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_invitation IS '伙伴邀请（token 唯一 + 有效期，默认 7 天）';
COMMENT ON COLUMN fe_partner_invitation.invite_no IS '邀请单号（部分唯一索引）';
COMMENT ON COLUMN fe_partner_invitation.partner_name IS '拟邀请伙伴名称';
COMMENT ON COLUMN fe_partner_invitation.role_type IS '邀请角色：partner_role_type 枚举';
COMMENT ON COLUMN fe_partner_invitation.invitee_contact IS '被邀请人联系方式（邮箱）';
COMMENT ON COLUMN fe_partner_invitation.invitee_phone IS '被邀请人手机号';
COMMENT ON COLUMN fe_partner_invitation.token IS '邀请令牌（后端生成，部分唯一索引；免登录报备 P3 才启用）';
COMMENT ON COLUMN fe_partner_invitation.expire_time IS '过期时间';
COMMENT ON COLUMN fe_partner_invitation.status IS 'pending 待接受 / accepted 已接受 / expired 已过期 / cancelled 已取消';
COMMENT ON COLUMN fe_partner_invitation.inviter_id IS '邀请人 userId（内部列，owner 档数据权限收敛依据）';
COMMENT ON COLUMN fe_partner_invitation.inviter_name IS '邀请人姓名';

CREATE INDEX IF NOT EXISTS idx_partner_invitation_status ON fe_partner_invitation (status);
CREATE INDEX IF NOT EXISTS idx_partner_invitation_expire ON fe_partner_invitation (expire_time);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_invitation_no    ON fe_partner_invitation (invite_no) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_invitation_token ON fe_partner_invitation (token) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 四、Kraljic 分层治理策略
-- ----------------------------------------------------------------------------

-- 分层主轴：spend_amount 年度采购额（万元）× risk_level 供应风险（0~100）。
-- 契约 updatedAt 字段由 Converter 映射 update_time，不另设列。
-- 每伙伴每角色至多一条分层档案（部分唯一索引）。
CREATE TABLE IF NOT EXISTS fe_partner_tier (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    role_type         varchar(32),
    quadrant          varchar(32),
    tier_code         varchar(32),
    tier_name         varchar(64),
    spend_amount      numeric(18,2) NOT NULL DEFAULT 0,
    risk_level        integer       NOT NULL DEFAULT 0,
    governance_level  varchar(8),
    review_cycle      integer,
    approval_level    varchar(64),
    payment_term      integer,
    qbr_enabled       boolean       NOT NULL DEFAULT false,
    owner             varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_tier PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_tier IS '伙伴 Kraljic 分层与治理策略';
COMMENT ON COLUMN fe_partner_tier.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_tier.role_type IS '角色维度：partner_role_type 枚举';
COMMENT ON COLUMN fe_partner_tier.quadrant IS 'Kraljic 象限：strategic 战略 / leverage 杠杆 / bottleneck 瓶颈 / routine 常规';
COMMENT ON COLUMN fe_partner_tier.tier_code IS '分层编码';
COMMENT ON COLUMN fe_partner_tier.tier_name IS '分层名称';
COMMENT ON COLUMN fe_partner_tier.spend_amount IS '年度采购额（万元），分层主轴之一';
COMMENT ON COLUMN fe_partner_tier.risk_level IS '供应风险评分 0~100，越高越危险，分层主轴之二';
COMMENT ON COLUMN fe_partner_tier.governance_level IS '治理强度：L1 事务化 / L2 常规 / L3 优选 / L4 战略';
COMMENT ON COLUMN fe_partner_tier.review_cycle IS '复审周期（月）';
COMMENT ON COLUMN fe_partner_tier.approval_level IS '审批层级';
COMMENT ON COLUMN fe_partner_tier.payment_term IS '付款账期（天）';
COMMENT ON COLUMN fe_partner_tier.qbr_enabled IS '是否纳入 QBR';
COMMENT ON COLUMN fe_partner_tier.owner IS '分层负责人姓名';
COMMENT ON COLUMN fe_partner_tier.update_time IS '更新时间（契约 updatedAt 字段映射此列）';

CREATE INDEX IF NOT EXISTS idx_partner_tier_partner ON fe_partner_tier (partner_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_tier_role ON fe_partner_tier (partner_id, role_type)
    WHERE del_flag = '0' AND role_type IS NOT NULL AND role_type <> '';


-- ----------------------------------------------------------------------------
-- 五、复审计划（P0 建表，P1 启用定时驱动）
-- ----------------------------------------------------------------------------

-- 🔴 status 取值以前端类型 ReviewStatus 为准：pending / in_progress / done / overdue。
-- 01 卷 §1.5 表写的是 doing，与前端 demo/governance.ts 的 in_progress 不一致；
-- 附录 A 的 status 类型直接引用前端 ReviewStatus，故从前端（文档集回填时修正 §1.5）。
CREATE TABLE IF NOT EXISTS fe_partner_review_plan (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    review_type       varchar(64),
    last_review_date  date,
    next_review_date  date,
    reviewer          varchar(64),
    status            varchar(16)   NOT NULL DEFAULT 'pending',
    result            varchar(16),
    score             numeric(5,2),
    notes             varchar(1000),
    process_inst_id   varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_review_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_review_plan IS '伙伴复审计划（P0 建表，P1 启用）';
COMMENT ON COLUMN fe_partner_review_plan.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_review_plan.review_type IS '复审类型（年度复审 / 专项复审等）';
COMMENT ON COLUMN fe_partner_review_plan.last_review_date IS '上次复审日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_review_plan.next_review_date IS '下次复审日期 yyyy-MM-dd（逾期判定依据）';
COMMENT ON COLUMN fe_partner_review_plan.reviewer IS '复审人姓名';
COMMENT ON COLUMN fe_partner_review_plan.status IS 'pending 待复审 / in_progress 复审中 / done 已完成 / overdue 已逾期（前端 ReviewStatus 逐字）';
COMMENT ON COLUMN fe_partner_review_plan.result IS '复审结论：pass 通过 / conditional 有条件通过 / fail 不通过';
COMMENT ON COLUMN fe_partner_review_plan.score IS '复审得分 0~100';
COMMENT ON COLUMN fe_partner_review_plan.notes IS '复审结论说明（完成时必填）';
COMMENT ON COLUMN fe_partner_review_plan.process_inst_id IS '审批流程实例 id 预留（决策 D1：只预留不实现）';

CREATE INDEX IF NOT EXISTS idx_partner_reviewplan_partner ON fe_partner_review_plan (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_reviewplan_status  ON fe_partner_review_plan (status);
CREATE INDEX IF NOT EXISTS idx_partner_reviewplan_next    ON fe_partner_review_plan (next_review_date);


-- ----------------------------------------------------------------------------
-- 六、敏感字段变更（双人复核 + 冷静期 + 通知旧联系人，防 BEC 诈骗）
-- ----------------------------------------------------------------------------

-- 🔴 status 取值以前端类型 SensitiveChangeStatus 为准（5 值，含冷静期机制）：
-- pending / approved / cooling / rejected / effective。01 卷 §1.5 只列 3 值，
-- 附录 A 直接引用前端类型，故从前端（文档集回填时修正 §1.5）。
CREATE TABLE IF NOT EXISTS fe_partner_sensitive_change (
    id                  bigint        NOT NULL,
    partner_id          bigint        NOT NULL,
    field_type          varchar(32)   NOT NULL,
    old_value           varchar(500),
    new_value           varchar(500),
    reason              varchar(1000),
    submitter           varchar(64),
    submit_time         timestamp,
    status              varchar(16)   NOT NULL DEFAULT 'pending',
    approver            varchar(64),
    approve_time        timestamp,
    dual_confirmed      boolean       NOT NULL DEFAULT false,
    notify_old_contact  boolean       NOT NULL DEFAULT false,
    cooling_hours       integer       NOT NULL DEFAULT 24,
    effect_at           timestamp,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_fe_partner_sensitive_change PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_sensitive_change IS '伙伴敏感字段变更申请（银行账号/税号/收款主体）';
COMMENT ON COLUMN fe_partner_sensitive_change.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_sensitive_change.field_type IS '敏感字段类型：bank_account 银行账号 / tax_no 税号 / payee_name 收款主体';
COMMENT ON COLUMN fe_partner_sensitive_change.old_value IS '变更前值';
COMMENT ON COLUMN fe_partner_sensitive_change.new_value IS '变更后值';
COMMENT ON COLUMN fe_partner_sensitive_change.reason IS '变更原因';
COMMENT ON COLUMN fe_partner_sensitive_change.submitter IS '申请人姓名（审批人不得与之相同，双人复核）';
COMMENT ON COLUMN fe_partner_sensitive_change.submit_time IS '申请时间';
COMMENT ON COLUMN fe_partner_sensitive_change.status IS 'pending 待复核 / approved 已通过 / cooling 冷静期 / rejected 已驳回 / effective 已生效（前端 SensitiveChangeStatus 逐字）';
COMMENT ON COLUMN fe_partner_sensitive_change.approver IS '审批人姓名';
COMMENT ON COLUMN fe_partner_sensitive_change.approve_time IS '审批时间';
COMMENT ON COLUMN fe_partner_sensitive_change.dual_confirmed IS '双人复核标记：提交人 ≠ 审批人';
COMMENT ON COLUMN fe_partner_sensitive_change.notify_old_contact IS '是否已通知旧联系人（防 BEC 诈骗要点）';
COMMENT ON COLUMN fe_partner_sensitive_change.cooling_hours IS '冷静期（小时），期满后生效';
COMMENT ON COLUMN fe_partner_sensitive_change.effect_at IS '生效时间（冷静期满）';

CREATE INDEX IF NOT EXISTS idx_partner_sensitive_partner ON fe_partner_sensitive_change (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_sensitive_status  ON fe_partner_sensitive_change (status);