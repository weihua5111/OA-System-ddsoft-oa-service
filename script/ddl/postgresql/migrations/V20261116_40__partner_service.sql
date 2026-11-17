-- ============================================================================
-- V20261116_40 伙伴关系管理 · 05 卷机会服务与治理域：专项族 service 工单 2 表（纯 DDL，无业务种子）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.4（服务工单专用接口）+ 附录 A.100.11（Ticket/KnowledgeArticle）。
-- 真源：oa-web src/views/partner/demo/service.ts（svdb 形状）。
-- 口径与 V20261116_39 完全一致（varchar 审计 / 幂等 DDL）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 2 新表：
--   fe_partner_service_ticket  服务工单（SLA 计时 → 受理/反馈/解决/关闭/重开 → 满意度回访 → 知识库引用）
--   fe_partner_knowledge       知识库条目（只读投影，引用次数由工单 kb_ids 实时聚合）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 与桥接 fe_partner_ticket 是两套形状，各自独立建表不复用（桥接是 open/assigned/resolved
--     通用 CRUD 台账，本表是五状态 SLA 流转专项）。
--   * 无 owner_id/dept_id 列：服务工单流转天然跨部门（demo 种子处理人各异），
--     契约 §5.4 未要求 owner 收敛，列表与动作均不做归属裁剪。
--   * 工单时间戳精确到分钟（yyyy-MM-dd HH:mm）：SLA 以小时计，日期粒度无法判定超时
--     （demo/service.ts 头注释逐字）。created_at/responded_at/resolved_at/closed_at 用 timestamp 列。
--   * demo 字段 desc 是 SQL 保留字 ⇒ 列名 ticket_desc，PO 字段 ticketDesc，实体对外仍 desc。
--   * kb_ids/satisfaction 落 text JSON（契约 00 卷 §4：JSON 一律 text），
--     形状分别为 string[]（知识条目 id）与 {score,comment,at}（未评价为 NULL）。
--   * responseDue/resolveDue/isResponseOverdue/isResolveOverdue/wasResolveOverdue/
--     responseRemainHours/resolveRemainHours/sla 均为派生值，不落库，服务层按 demo 同套
--     SLA 时限计算后随出参返回；sla 的 due 窗口契约/demo 未定义，后端裁决为
--     「剩余 ≤ 对应时限窗口 25%」（§5.13）。
--   * 知识库无业务种子：契约 §5.4 无 knowledge create 端点，与 03 卷 terminalStore 只读桥接
--     同口径——不补种子、不扩契约加 CRUD；运行期条目需运维导入或后续期次补创建入口。
--     updated_at 是 date 列（demo 种子 yyyy-MM-dd），实体对外 yyyy-MM-dd 文本。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、服务工单 fe_partner_service_ticket（service.ts Ticket）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_service_ticket (
    id              bigint        NOT NULL,
    ticket_no       varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    category        varchar(16)   NOT NULL,
    priority        varchar(16)   NOT NULL,
    title           varchar(200)  NOT NULL,
    ticket_desc     text          NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'open',
    created_at      timestamp     NOT NULL,
    assignee        varchar(64),
    responded_at    timestamp,
    resolved_at     timestamp,
    closed_at       timestamp,
    resolution      varchar(1000),
    reopen_note     varchar(500),
    kb_ids          text          NOT NULL DEFAULT '[]',
    satisfaction    text,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_service_ticket PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_service_ticket IS '服务工单（05 卷 §5.4 专项族 service，service.ts Ticket；与桥接 fe_partner_ticket 两套形状）';
COMMENT ON COLUMN fe_partner_service_ticket.ticket_no IS '工单号 TK-{年}-{雪花 id}（demo 全局 seq 仅演示态，后端雪花保唯一）';
COMMENT ON COLUMN fe_partner_service_ticket.partner_id IS '伙伴主档 id（create 校验存在于主档）';
COMMENT ON COLUMN fe_partner_service_ticket.category IS 'service_ticket_category：quality/delivery/tech/finance/policy/complaint';
COMMENT ON COLUMN fe_partner_service_ticket.priority IS 'service_ticket_priority：urgent/high/medium/low（驱动 SLA 时限）';
COMMENT ON COLUMN fe_partner_service_ticket.ticket_desc IS '问题描述（demo 字段 desc，SQL 保留字改列名）';
COMMENT ON COLUMN fe_partner_service_ticket.status IS 'service_ticket_status：open 待受理 / processing 处理中 / pending 待伙伴反馈 / resolved 已解决 / closed 已关闭';
COMMENT ON COLUMN fe_partner_service_ticket.created_at IS '工单创建时刻（业务字段，精确到分钟 yyyy-MM-dd HH:mm，SLA 计时起点）';
COMMENT ON COLUMN fe_partner_service_ticket.assignee IS '处理人（受理时必填，责任到人）';
COMMENT ON COLUMN fe_partner_service_ticket.responded_at IS '受理时刻（精确到分钟；受理即停止响应计时）';
COMMENT ON COLUMN fe_partner_service_ticket.resolved_at IS '解决时刻（精确到分钟；重开清空，历史超时留痕不抹除）';
COMMENT ON COLUMN fe_partner_service_ticket.closed_at IS '关闭时刻（精确到分钟；重开清空）';
COMMENT ON COLUMN fe_partner_service_ticket.resolution IS '解决方案（解决时必填；重开保留供追溯）';
COMMENT ON COLUMN fe_partner_service_ticket.reopen_note IS '重开原因（重开时必填）';
COMMENT ON COLUMN fe_partner_service_ticket.kb_ids IS '引用知识条目 id 数组 JSON（link-knowledge 去重追加）';
COMMENT ON COLUMN fe_partner_service_ticket.satisfaction IS '满意度回访 JSON {score 1-5,comment,at}；未评价为 NULL，低分（≤3）comment 必填';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_service_ticket_no ON fe_partner_service_ticket (ticket_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_service_ticket_partner ON fe_partner_service_ticket (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_service_ticket_status ON fe_partner_service_ticket (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_service_ticket_priority ON fe_partner_service_ticket (del_flag, priority);
CREATE INDEX IF NOT EXISTS idx_fe_partner_service_ticket_created ON fe_partner_service_ticket (del_flag, created_at);


-- ----------------------------------------------------------------------------
-- 二、知识库条目 fe_partner_knowledge（service.ts KnowledgeArticle）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_knowledge (
    id              bigint        NOT NULL,
    code            varchar(32)   NOT NULL,
    title           varchar(200)  NOT NULL,
    category        varchar(16)   NOT NULL,
    summary         varchar(1000) NOT NULL,
    updated_at      date          NOT NULL,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_knowledge PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_knowledge IS '知识库条目（05 卷 §5.4 专项族 service，service.ts KnowledgeArticle；只读投影，无 create 端点，引用次数由工单 kb_ids 聚合）';
COMMENT ON COLUMN fe_partner_knowledge.code IS '条目编号（如 KB-001，link-knowledge 重复引用文案点名）';
COMMENT ON COLUMN fe_partner_knowledge.category IS 'service_ticket_category：与工单分类同字典';
COMMENT ON COLUMN fe_partner_knowledge.summary IS '标准解法摘要';
COMMENT ON COLUMN fe_partner_knowledge.updated_at IS '条目维护日期 yyyy-MM-dd（demo 种子日期粒度）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_knowledge_code ON fe_partner_knowledge (code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_knowledge_category ON fe_partner_knowledge (del_flag, category);