-- ============================================================================
-- V20261116_48 伙伴关系管理 · 05 卷机会服务与治理域：专项族 exit 退出流程 3 表
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.8（退出流程）+ 附录 A.100.17（ExitCase / SuccessorPlan / RecoveryItem）。
-- 真源：oa-web src/views/partner/demo/exit.ts（xdb.cases / successors / recoveries）
--       + demo/governance.ts exitChecklist（前置清单只读复用，不重建）。
-- 口径与 V20261116_47 完全一致（varchar 审计 / 幂等 DDL / date 列日期粒度 / 金额比率 numeric）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 3 新表：
--   fe_partner_exit_case       退出案件（draft → checklist → approved → executing → completed / cancelled）
--   fe_partner_successor_plan  承接方案（proposed → confirmed → active；同案件份额合计 ≤ 1）
--   fe_partner_recovery_item   资产回收项（pending → processing → recovered / written_off）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 三表均运行期产生，不补业务种子（demo 种子仅演示态）。
--   * 编号前缀+年份+完整雪花（EX-，demo 年份序号尾 4 位仅演示态会碰撞）；successor/recovery 无编号字段，用雪花 id。
--   * 同一伙伴存在进行中案件（draft/checklist/approved/executing）不可重复发起（hasActiveExit 查重门禁）。
--   * 审批人≠发起人（不相容职务分离）+ 意见必填 + 前置清单阻塞项未清零禁止批准。
--   * 承接方须 qualified 且≠退出方；同案件承接比例合计 ≤ 1（SHARE_FULL=0.999 容差）；完成退出须承接全覆盖 + 回收全结清。
--   * 完成退出落地关系保留策略 retainStatusMap：archive→exited / blacklist→blacklisted / reactivate→frozen，
--     mirror demo setPartnerStatus（系统动作直接置位，不走 STATUS_FLOW 校验；frozen/blacklisted 角色全 suspended），写变更流水。
--   * 前置清单 7 项 partner 级跨域聚合（order/invoice/incentive/sensitive/review/kyb/qbr），后端算；
--     KYB P3 暂缓计 0（沿用 01 卷 health/riskOf 约定）；未回收资产不做第 8 项，按 demo 在 complete 门禁强制。
--   * 补全 recover/write-off/remove 三动作端点（附录 C demo 动作），否则回收项无法结清、complete 永不可达。
--   * initiated_at/approved_at/started_at/completed_at/cancelled_at/created_at/confirmed_at/settled_at 均 date 列
--     （demo 日期粒度 yyyy-MM-dd），实体对外文本，PO LocalDate。share numeric(9,6)（0–1）；amount numeric(18,2)（万元）。
--   * 读面补充三 list（/partner/exit/list、/successor/list、/recovery/list）按 partnerId/exitId/status 等过滤；
--     exit 三表无 owner_id/dept_id 列，不做 owner 三档收敛（与 audit 同口径，契约 §5.8 未定义读面）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、退出案件 fe_partner_exit_case（exit.ts ExitCase）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_exit_case (
    id              bigint        NOT NULL,
    exit_no         varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    type            varchar(16)   NOT NULL,
    reason          varchar(1000) NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'draft',
    initiator       varchar(64)   NOT NULL,
    initiated_at    date          NOT NULL,
    retain_strategy varchar(16)   NOT NULL,
    approver        varchar(64),
    approved_at     date,
    opinion         varchar(1000),
    started_at      date,
    completed_at    date,
    complete_note   varchar(1000),
    cancelled_at    date,
    cancel_operator varchar(64),
    cancel_reason   varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_exit_case PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_exit_case IS '退出案件（05 卷 §5.8 专项族 exit，exit.ts ExitCase；运行期产生，不补种子）';
COMMENT ON COLUMN fe_partner_exit_case.exit_no IS '退出编号 EX-年份-完整雪花';
COMMENT ON COLUMN fe_partner_exit_case.partner_id IS '退出方伙伴主档 id';
COMMENT ON COLUMN fe_partner_exit_case.type IS 'exit_type：voluntary 主动退出 / involuntary 被动退出';
COMMENT ON COLUMN fe_partner_exit_case.reason IS '退出原因（必填）';
COMMENT ON COLUMN fe_partner_exit_case.status IS 'exit_status：draft 草稿 / checklist 清单核查 / approved 已批准·待执行 / executing 执行中 / completed 已完成 / cancelled 已取消';
COMMENT ON COLUMN fe_partner_exit_case.initiator IS '发起人（必填；审批人不得与之相同）';
COMMENT ON COLUMN fe_partner_exit_case.initiated_at IS '发起日期 yyyy-MM-dd（创建落当日）';
COMMENT ON COLUMN fe_partner_exit_case.retain_strategy IS 'retain_strategy：archive 归档退出 / blacklist 列入黑名单 / reactivate 保留可再激活';
COMMENT ON COLUMN fe_partner_exit_case.approver IS '审批人（审批通过落，不得与发起人相同）';
COMMENT ON COLUMN fe_partner_exit_case.approved_at IS '批准日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_exit_case.opinion IS '审批意见（审批必填）';
COMMENT ON COLUMN fe_partner_exit_case.started_at IS '启动执行日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_exit_case.completed_at IS '完成退出日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_exit_case.complete_note IS '退出完成说明（完成必填）';
COMMENT ON COLUMN fe_partner_exit_case.cancelled_at IS '取消日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_exit_case.cancel_operator IS '取消操作人（取消必填）';
COMMENT ON COLUMN fe_partner_exit_case.cancel_reason IS '取消原因（取消必填）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_exit_case_partner ON fe_partner_exit_case (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_exit_case_status ON fe_partner_exit_case (del_flag, status);


-- ----------------------------------------------------------------------------
-- 二、承接方案 fe_partner_successor_plan（exit.ts SuccessorPlan）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_successor_plan (
    id              bigint        NOT NULL,
    exit_id         bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    successor_id    bigint        NOT NULL,
    category        varchar(16)   NOT NULL,
    share           numeric(9,6)  NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'proposed',
    note            varchar(1000) NOT NULL,
    created_at      date          NOT NULL,
    confirmed_at    date,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_successor_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_successor_plan IS '承接方案（05 卷 §5.8 专项族 exit，exit.ts SuccessorPlan；proposed→confirmed→active，同案件份额合计≤1）';
COMMENT ON COLUMN fe_partner_successor_plan.exit_id IS '所属退出案件 id';
COMMENT ON COLUMN fe_partner_successor_plan.partner_id IS '退出方伙伴主档 id（借父案件派生）';
COMMENT ON COLUMN fe_partner_successor_plan.successor_id IS '承接方伙伴主档 id（须 qualified 且≠退出方）';
COMMENT ON COLUMN fe_partner_successor_plan.category IS 'successor_category：region 区域承接 / product 产品线承接 / customer 客户群承接 / service 服务承接';
COMMENT ON COLUMN fe_partner_successor_plan.share IS '承接比例 0–1（同案件合计≤1，SHARE_FULL=0.999 容差）';
COMMENT ON COLUMN fe_partner_successor_plan.status IS 'successor_status：proposed 待确认 / confirmed 已确认 / active 承接生效';
COMMENT ON COLUMN fe_partner_successor_plan.note IS '承接说明（必填）';
COMMENT ON COLUMN fe_partner_successor_plan.created_at IS '登记日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_successor_plan.confirmed_at IS '确认日期 yyyy-MM-dd';
CREATE INDEX IF NOT EXISTS idx_fe_partner_successor_plan_exit ON fe_partner_successor_plan (del_flag, exit_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_successor_plan_partner ON fe_partner_successor_plan (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_successor_plan_status ON fe_partner_successor_plan (del_flag, status);


-- ----------------------------------------------------------------------------
-- 三、资产回收项 fe_partner_recovery_item（exit.ts RecoveryItem）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_recovery_item (
    id              bigint        NOT NULL,
    exit_id         bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    type            varchar(16)   NOT NULL,
    name            varchar(200)  NOT NULL,
    quantity        integer       NOT NULL,
    amount          numeric(18,2) NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'pending',
    handler         varchar(64),
    note            varchar(1000),
    settled_at      date,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_recovery_item PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_recovery_item IS '资产回收项（05 卷 §5.8 专项族 exit，exit.ts RecoveryItem；pending→processing→recovered/written_off）';
COMMENT ON COLUMN fe_partner_recovery_item.exit_id IS '所属退出案件 id';
COMMENT ON COLUMN fe_partner_recovery_item.partner_id IS '退出方伙伴主档 id（借父案件派生）';
COMMENT ON COLUMN fe_partner_recovery_item.type IS 'recovery_type：inventory 库存 / asset 资产 / tooling 工装模具 / document 资料文档';
COMMENT ON COLUMN fe_partner_recovery_item.name IS '回收项名称（必填）';
COMMENT ON COLUMN fe_partner_recovery_item.quantity IS '数量（正整数）';
COMMENT ON COLUMN fe_partner_recovery_item.amount IS '金额（万元，≥0）';
COMMENT ON COLUMN fe_partner_recovery_item.status IS 'recovery_status：pending 待回收 / processing 回收中 / recovered 已回收 / written_off 已核销';
COMMENT ON COLUMN fe_partner_recovery_item.handler IS '回收负责人 / 核销经办人';
COMMENT ON COLUMN fe_partner_recovery_item.note IS '回收说明 / 核销原因（确认回收/核销必填）';
COMMENT ON COLUMN fe_partner_recovery_item.settled_at IS '结清日期 yyyy-MM-dd（回收/核销落当日）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_recovery_item_exit ON fe_partner_recovery_item (del_flag, exit_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_recovery_item_partner ON fe_partner_recovery_item (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_recovery_item_status ON fe_partner_recovery_item (del_flag, status);