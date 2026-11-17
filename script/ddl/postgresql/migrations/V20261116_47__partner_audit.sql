-- ============================================================================
-- V20261116_47 伙伴关系管理 · 05 卷机会服务与治理域：专项族 audit 合规审计 3 表
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.7（合规审计）+ 附录 A.100.16（AuditPlan / Finding / MonitorAlert）。
-- 真源：oa-web src/views/partner/demo/audit.ts（adb.audits / adb.findings / adb.alerts）。
-- 口径与 V20261116_46 完全一致（varchar 审计 / 幂等 DDL / date 列日期粒度 / 金额比率 numeric）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 3 新表：
--   fe_partner_audit_plan     审核计划（planned → in_progress → completed / cancelled）
--   fe_partner_audit_finding  发现项整改闭环（open → rectifying → verified → closed，验证退回回 open）
--   fe_partner_monitor_alert  持续监控告警（open → acknowledged → resolved；系统/KYB 派生，无 create 端点）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 三表均运行期产生，不补业务种子（demo 种子仅演示态）；monitor_alert 契约无 create 端点（告警由系统/KYB 联动派生）。
--   * 整改时限按严重度后端算（RECTIFY_DAYS：major 30 / minor 60 / observation 90），due_date = opened_at + 时限。
--   * 发现项验证未通过退回整改（verify pass=false）清空 rectify_note：全局 updateStrategy=NOT_NULL 会省略 null 列，
--     PO rectify_note 挂 @TableField(updateStrategy=ALWAYS)（与资质 review_note 同口径）。
--   * 验证人不得与整改责任人相同（不相容职务分离），后端守卫。
--   * 编号前缀+年份+完整雪花（AUD-/FND-，demo 年份序号尾 4 位仅演示态会碰撞）。
--   * planned_date/actual_date/opened_at/due_date/verified_at/closed_at/triggered_at/resolved_at 均 date 列
--     （demo 日期粒度 yyyy-MM-dd），实体对外文本，PO LocalDate。score numeric(5,2)（0–100）。
--   * 读面补充三 list（/partner/audit/list、/finding/list、/alert/list）按 partnerId/status 等过滤；
--     audit 三表无 owner_id/dept_id 列，不做 owner 三档收敛（与门户身份裁剪同口径，契约 §5.7 未定义读面）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、审核计划 fe_partner_audit_plan（audit.ts AuditPlan）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_audit_plan (
    id              bigint        NOT NULL,
    audit_no        varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    type            varchar(16)   NOT NULL,
    scope           varchar(500)  NOT NULL,
    planned_date    date          NOT NULL,
    actual_date     date,
    auditor         varchar(64)   NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'planned',
    score           numeric(5,2),
    conclusion      varchar(500),
    cancel_reason   varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_audit_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_audit_plan IS '审核计划（05 卷 §5.7 专项族 audit，audit.ts AuditPlan；运行期产生，不补种子）';
COMMENT ON COLUMN fe_partner_audit_plan.audit_no IS '审核编号 AUD-年份-完整雪花';
COMMENT ON COLUMN fe_partner_audit_plan.partner_id IS '被审核伙伴主档 id';
COMMENT ON COLUMN fe_partner_audit_plan.type IS 'audit_type：onsite 现场审核 / document 文档审核 / special 专项审核';
COMMENT ON COLUMN fe_partner_audit_plan.scope IS '审核范围（必填）';
COMMENT ON COLUMN fe_partner_audit_plan.planned_date IS '计划日期 yyyy-MM-dd（必填）';
COMMENT ON COLUMN fe_partner_audit_plan.actual_date IS '实际审核日期 yyyy-MM-dd（启动时落当日）';
COMMENT ON COLUMN fe_partner_audit_plan.auditor IS '审核员（必填）';
COMMENT ON COLUMN fe_partner_audit_plan.status IS 'audit_status：planned 待审核 / in_progress 审核中 / completed 已完成 / cancelled 已取消';
COMMENT ON COLUMN fe_partner_audit_plan.score IS '审核得分 0–100（完成时必填）';
COMMENT ON COLUMN fe_partner_audit_plan.conclusion IS '审核结论（完成时必填）';
COMMENT ON COLUMN fe_partner_audit_plan.cancel_reason IS '取消原因（取消时必填）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_audit_plan_partner ON fe_partner_audit_plan (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_audit_plan_status ON fe_partner_audit_plan (del_flag, status);


-- ----------------------------------------------------------------------------
-- 二、发现项 fe_partner_audit_finding（audit.ts Finding）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_audit_finding (
    id              bigint        NOT NULL,
    finding_no      varchar(64)   NOT NULL,
    audit_id        bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    severity        varchar(16)   NOT NULL,
    category        varchar(16)   NOT NULL,
    description     varchar(1000) NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'open',
    owner           varchar(64)   NOT NULL,
    opened_at       date          NOT NULL,
    due_date        date          NOT NULL,
    rectify_note    varchar(1000),
    verifier        varchar(64),
    verified_at     date,
    closed_at       date,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_audit_finding PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_audit_finding IS '审核发现项（05 卷 §5.7 专项族 audit，audit.ts Finding；open→rectifying→verified→closed 闭环）';
COMMENT ON COLUMN fe_partner_audit_finding.finding_no IS '发现项编号 FND-年份-完整雪花';
COMMENT ON COLUMN fe_partner_audit_finding.audit_id IS '所属审核计划 id（partner_id 借父审核派生）';
COMMENT ON COLUMN fe_partner_audit_finding.partner_id IS '伙伴主档 id（取自所属审核）';
COMMENT ON COLUMN fe_partner_audit_finding.severity IS 'finding_severity：major 重大 / minor 一般 / observation 观察（决定整改时限 30/60/90 天）';
COMMENT ON COLUMN fe_partner_audit_finding.category IS 'finding_category：quality 质量 / process 工艺 / compliance 合规 / safety 安全 / environment 环境';
COMMENT ON COLUMN fe_partner_audit_finding.description IS '发现项描述（必填）';
COMMENT ON COLUMN fe_partner_audit_finding.status IS 'finding_status：open 待整改 / rectifying 整改中 / verified 已验证 / closed 已关闭';
COMMENT ON COLUMN fe_partner_audit_finding.owner IS '整改责任人（必填；验证人不得与之相同）';
COMMENT ON COLUMN fe_partner_audit_finding.opened_at IS '登记日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_audit_finding.due_date IS '整改期限 yyyy-MM-dd（opened_at + RECTIFY_DAYS[severity]，后端算）';
COMMENT ON COLUMN fe_partner_audit_finding.rectify_note IS '整改措施说明（验证未通过退回整改清空，PO 挂 ALWAYS）';
COMMENT ON COLUMN fe_partner_audit_finding.verifier IS '验证人（验证通过落，不得与责任人相同）';
COMMENT ON COLUMN fe_partner_audit_finding.verified_at IS '验证日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_audit_finding.closed_at IS '关闭日期 yyyy-MM-dd';
CREATE INDEX IF NOT EXISTS idx_fe_partner_audit_finding_audit ON fe_partner_audit_finding (del_flag, audit_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_audit_finding_partner ON fe_partner_audit_finding (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_audit_finding_status ON fe_partner_audit_finding (del_flag, status);


-- ----------------------------------------------------------------------------
-- 三、持续监控告警 fe_partner_monitor_alert（audit.ts MonitorAlert）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_monitor_alert (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    source          varchar(16)   NOT NULL,
    level           varchar(16)   NOT NULL,
    title           varchar(200)  NOT NULL,
    detail          varchar(1000) NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'open',
    triggered_at    date          NOT NULL,
    handler         varchar(64),
    resolve_note    varchar(1000),
    resolved_at     date,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_monitor_alert PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_monitor_alert IS '持续监控告警（05 卷 §5.7 专项族 audit，audit.ts MonitorAlert；系统/KYB 派生，无 create 端点，不补种子）';
COMMENT ON COLUMN fe_partner_monitor_alert.partner_id IS '伙伴主档 id';
COMMENT ON COLUMN fe_partner_monitor_alert.source IS 'alert_source：kyb KYB 核验 / financial 财务 / quality 质量 / delivery 交付 / compliance 合规';
COMMENT ON COLUMN fe_partner_monitor_alert.level IS 'alert_level：high 高 / medium 中 / low 低';
COMMENT ON COLUMN fe_partner_monitor_alert.title IS '告警标题';
COMMENT ON COLUMN fe_partner_monitor_alert.detail IS '告警详情';
COMMENT ON COLUMN fe_partner_monitor_alert.status IS 'alert_status：open 待处理 / acknowledged 已认领 / resolved 已解除';
COMMENT ON COLUMN fe_partner_monitor_alert.triggered_at IS '触发日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_monitor_alert.handler IS '认领/处理人';
COMMENT ON COLUMN fe_partner_monitor_alert.resolve_note IS '解除说明（解除时必填）';
COMMENT ON COLUMN fe_partner_monitor_alert.resolved_at IS '解除日期 yyyy-MM-dd';
CREATE INDEX IF NOT EXISTS idx_fe_partner_monitor_alert_partner ON fe_partner_monitor_alert (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_monitor_alert_status ON fe_partner_monitor_alert (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_monitor_alert_level ON fe_partner_monitor_alert (del_flag, level);