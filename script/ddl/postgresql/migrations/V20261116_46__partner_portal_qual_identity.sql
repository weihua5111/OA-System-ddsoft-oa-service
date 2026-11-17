-- ============================================================================
-- V20261116_46 伙伴关系管理 · 05 卷机会服务与治理域：专项族 portal 资质 + identity 注册 2 表
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.6（伙伴门户）+ 附录 A.100.14（PortalQual）/ A.100.15（RegisterRequest）。
-- 真源：oa-web src/views/partner/demo/portal.ts（ptdb.quals）、demo/identity.ts（idb.requests）。
-- 口径与 V20261116_45 完全一致（varchar 审计 / 幂等 DDL / date 列日期粒度 / JSON 一律 text 列）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 2 新表：
--   fe_partner_portal_qual       门户资质（提交审核 → 通过/驳回 → 驳回重提回审核中）
--   fe_partner_identity_register 门户注册申请（提交 → 审批通过/驳回；补正 fixRegister 属 06 卷）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 资质是伙伴自助数据（partner_id 归属），不补业务种子（运行期产生）；列表按 partnerId 身份裁剪。
--     门户准入：伙伴主档 status=qualified 才可提交资质（与 inquiry/order 门户闸一致适用）。
--   * 资质驳回重提（resubmit）清空 review_note：全局 updateStrategy=NOT_NULL 会省略 null 列，
--     PO review_note 挂 @TableField(updateStrategy=ALWAYS)（crm/authorization 同口径）。
--   * 注册申请是「注册前主体」数据，无 partner_id / 无 qualified 闸（主体尚未入伙伴主档）。
--     attachments / fix_history 为 JSON 数组 text 列（实体 String 承接 + JsonTextSerializer 出参）。
--     05 卷 fix_history 恒空 []（fixRegister 补正属 06 卷）；admission_id 简化引用本单 id（跨域准入队列属 06）。
--   * submitted_at/decided_at/valid_to 均 date 列（demo 日期粒度 yyyy-MM-dd；identity demo 虽 ISO 时间戳，
--     register-status.vue 仅 slice(0,10)，按日期粒度落库），实体对外文本，PO LocalDate。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、门户资质 fe_partner_portal_qual（portal.ts PortalQual）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_portal_qual (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    name            varchar(200)  NOT NULL,
    qual_no         varchar(64)   NOT NULL,
    valid_to        date          NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'pending',
    submitted_at    date          NOT NULL,
    file_name       varchar(255)  NOT NULL,
    reviewed_by     varchar(64),
    review_note     varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_portal_qual PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_portal_qual IS '门户资质（05 卷 §5.6 专项族 portal，portal.ts PortalQual；伙伴自助，按 partnerId 身份裁剪）';
COMMENT ON COLUMN fe_partner_portal_qual.partner_id IS '伙伴主档 id（门户身份裁剪；准入须 qualified）';
COMMENT ON COLUMN fe_partner_portal_qual.name IS '资质名称（同伙伴同名审核中不重复提交）';
COMMENT ON COLUMN fe_partner_portal_qual.qual_no IS '证照编号';
COMMENT ON COLUMN fe_partner_portal_qual.valid_to IS '资质有效期 yyyy-MM-dd（须晚于今天，过期证照不能提交）';
COMMENT ON COLUMN fe_partner_portal_qual.status IS 'qual_status：pending 审核中 / approved 已通过 / rejected 已驳回 / expired 已过期';
COMMENT ON COLUMN fe_partner_portal_qual.submitted_at IS '提交日期 yyyy-MM-dd（重提刷新为当日）';
COMMENT ON COLUMN fe_partner_portal_qual.file_name IS '资质附件文件名（须上传）';
COMMENT ON COLUMN fe_partner_portal_qual.reviewed_by IS '审核人（平台审核侧落，门户不做）';
COMMENT ON COLUMN fe_partner_portal_qual.review_note IS '审核意见（驳回重提清空，PO 挂 ALWAYS）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_qual_partner ON fe_partner_portal_qual (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_qual_status ON fe_partner_portal_qual (del_flag, status);


-- ----------------------------------------------------------------------------
-- 二、门户注册申请 fe_partner_identity_register（identity.ts RegisterRequest）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_identity_register (
    id              bigint        NOT NULL,
    role            varchar(16),
    party_snapshot  varchar(200)  NOT NULL,
    attachments     text,
    status          varchar(16)   NOT NULL DEFAULT 'submitted',
    conclusion      varchar(500),
    reject_reason   varchar(500),
    fix_history     text,
    submitted_at    date          NOT NULL,
    decided_at      date,
    decided_by      varchar(64),
    admission_id    varchar(64),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_identity_register PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_identity_register IS '门户注册申请（05 卷 §5.6 专项族 identity，identity.ts RegisterRequest；注册前主体，无 partnerId）';
COMMENT ON COLUMN fe_partner_identity_register.role IS '门户身份角色 portal_role：guest/supplier/dealer/partner/expert/judge/agent/buyer/supervisor（前端 ROLE_LABEL 展示）';
COMMENT ON COLUMN fe_partner_identity_register.party_snapshot IS '企业/机构名称快照（注册必填）';
COMMENT ON COLUMN fe_partner_identity_register.attachments IS '注册附件 JSON 数组（text 列，实体 String + JsonTextSerializer）';
COMMENT ON COLUMN fe_partner_identity_register.status IS 'register_status：submitted 待审核 / reviewing 审核中 / approved 已通过 / rejected 已驳回 / needs_fix 待补正';
COMMENT ON COLUMN fe_partner_identity_register.conclusion IS '通过结论（缺省「资料齐全，核验通过，已入库」）';
COMMENT ON COLUMN fe_partner_identity_register.reject_reason IS '驳回理由（驳回必填）';
COMMENT ON COLUMN fe_partner_identity_register.fix_history IS '补正历史 JSON 数组 {at,note}（text 列；05 卷恒空 []，fixRegister 属 06 卷）';
COMMENT ON COLUMN fe_partner_identity_register.submitted_at IS '提交日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_identity_register.decided_at IS '审批日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_identity_register.decided_by IS '审批人（缺省当前登录态 PartnerAudit，demo 硬编码「准入审核员」改登录态）';
COMMENT ON COLUMN fe_partner_identity_register.admission_id IS '准入队列单号（05 卷简化引用本单 id；跨域准入队列属 06 卷）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_identity_register_status ON fe_partner_identity_register (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_identity_register_role ON fe_partner_identity_register (del_flag, role);