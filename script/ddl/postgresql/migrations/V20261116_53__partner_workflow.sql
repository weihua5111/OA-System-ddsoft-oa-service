-- =============================================================================
-- 伙伴关系管理系统 · 05 卷 Batch E6 · 统一审批待办 workflow（20261116-chenweihua）
-- 契约：05-机会服务与治理域.md §5.9；附录 A.100.20（ApprovalTask）；demo workflow.ts TASK_ROWS/SLA_RULES
-- 表：fe_partner_approval_task（统一审批待办，无 version 列——附录 A.100.20 未列 version）
-- 裁决：
--   1) submittedAt date 粒度；amount 万元 numeric(18,2)（无金额单据 0）；trail 对象数组 JSON text。
--   2) slaResult（normal/due/overdue）为后端派生 transient 字段，附录无此列 ⇒ 不建列、PO 无、converter 不映射。
--   3) SLA 排序为跨 source 派生计算，零裸 SQL ⇒ 应用层内存排序+分页（repo.selectList 过滤无分页 order id asc）。
--   4) 种子 20 条 ap01–ap20 → id 9261–9280；partnerId p0NN→90NN（迁移 49 演示伙伴）；逐字搬 demo。
--      trail 初始 [{"at":submittedAt,"actor":submitter,"action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]。
--   5) 仅 task/list + task/{id}/handle 端点；无创建/删除端点（repo 无 insert/delete）。
-- 幂等：ON CONFLICT (id) DO NOTHING；create_by='system'。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_partner_approval_task (
    id            bigint        NOT NULL,
    biz_no        varchar(64)   NOT NULL,
    source        varchar(30)   NOT NULL,
    partner_id    bigint        NOT NULL,
    title         varchar(200)  NOT NULL,
    amount        numeric(18,2) NOT NULL DEFAULT 0,
    submitter     varchar(64)   NOT NULL,
    submitted_at  date          NOT NULL,
    current_node  varchar(64)   NOT NULL,
    status        varchar(20)   NOT NULL,
    delegate_to   varchar(64),
    trail         text          NOT NULL DEFAULT '[]',
    remark        varchar(500),
    del_flag      char(1)       NOT NULL DEFAULT '0',
    tenant_id     varchar(20)   NOT NULL DEFAULT '000000',
    create_by     varchar(64),
    create_time   timestamp,
    update_by     varchar(64),
    update_time   timestamp,
    CONSTRAINT pk_fe_partner_approval_task PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_partner_approval_source  ON fe_partner_approval_task (del_flag, source);
CREATE INDEX IF NOT EXISTS idx_partner_approval_status  ON fe_partner_approval_task (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_partner_approval_partner ON fe_partner_approval_task (del_flag, partner_id);

COMMENT ON TABLE  fe_partner_approval_task IS '伙伴统一审批待办（05 卷 §5.9 workflow）';
COMMENT ON COLUMN fe_partner_approval_task.id IS '雪花 id（字符串出参）';
COMMENT ON COLUMN fe_partner_approval_task.biz_no IS '业务单号（各域原单号）';
COMMENT ON COLUMN fe_partner_approval_task.source IS '业务来源 admission/sourcing/purchase_order/price_protection/incentive/tier/exit/contract';
COMMENT ON COLUMN fe_partner_approval_task.partner_id IS '关联伙伴 id';
COMMENT ON COLUMN fe_partner_approval_task.title IS '审批标题';
COMMENT ON COLUMN fe_partner_approval_task.amount IS '金额（万元），无金额单据为 0';
COMMENT ON COLUMN fe_partner_approval_task.submitter IS '提交人';
COMMENT ON COLUMN fe_partner_approval_task.submitted_at IS '提交日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_approval_task.current_node IS '当前处理岗位';
COMMENT ON COLUMN fe_partner_approval_task.status IS '状态 pending/in_progress/approved/rejected/delegated/withdrawn';
COMMENT ON COLUMN fe_partner_approval_task.delegate_to IS '转办对象（可空）';
COMMENT ON COLUMN fe_partner_approval_task.trail IS '审批轨迹 JSON 数组（只追加）';
COMMENT ON COLUMN fe_partner_approval_task.remark IS '备注';
COMMENT ON COLUMN fe_partner_approval_task.del_flag IS '逻辑删 0 存在 1 删除';
COMMENT ON COLUMN fe_partner_approval_task.tenant_id IS '租户 id';
COMMENT ON COLUMN fe_partner_approval_task.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_approval_task.create_time IS '创建时间';
COMMENT ON COLUMN fe_partner_approval_task.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_approval_task.update_time IS '更新时间';

-- 统一审批待办种子（20 条，逐字搬 demo workflow.ts TASK_ROWS；trail 初始提交轨迹）
INSERT INTO fe_partner_approval_task
    (id, biz_no, source, partner_id, title, amount, submitter, submitted_at, current_node, status, delegate_to, trail,
     del_flag, tenant_id, create_by, create_time)
VALUES
    (9261, 'ADM20261101', 'admission', 9013, '宏远汽配供应商准入评审', 0, '采购部·周敏', '2026-11-08', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-08","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9262, 'ADM20261102', 'admission', 9017, '数智云图 ISV 角色准入评审', 0, '采购部·周敏', '2026-11-11', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-11","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9263, 'ADM20261103', 'admission', 9022, '海纳百川服务伙伴准入评审', 0, '渠道部·林川', '2026-11-13', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-13","actor":"渠道部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9264, 'RFQ2026-018', 'sourcing', 9006, '东方宏业防腐涂料年度寻源比价', 320, '采购部·周敏', '2026-11-02', '采购经理', 'in_progress', NULL, '[{"at":"2026-11-02","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9265, 'RFQ2026-021', 'sourcing', 9011, '瑞泽生物培养基原料比价', 180, '采购部·林川', '2026-11-08', '采购经理', 'in_progress', NULL, '[{"at":"2026-11-08","actor":"采购部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9266, 'PO2026-0431', 'purchase_order', 9012, '晶科新能源模组 PO 确认', 1250, '采购部·周敏', '2026-11-12', '采购经理', 'in_progress', NULL, '[{"at":"2026-11-12","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9267, 'PO2026-0432', 'purchase_order', 9001, '华鼎精密齿轮 PO 确认', 86, '采购部·周敏', '2026-11-13', '采购经理', 'in_progress', NULL, '[{"at":"2026-11-13","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9268, 'PP2026-0075', 'price_protection', 9010, '西部天成渠道价保护申请', 42, '渠道部·林川', '2026-10-28', '财务总监', 'in_progress', NULL, '[{"at":"2026-10-28","actor":"渠道部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9269, 'PP2026-0081', 'price_protection', 9007, '广联达渠道价保护申请', 26, '渠道部·林川', '2026-11-10', '财务总监', 'in_progress', NULL, '[{"at":"2026-11-10","actor":"渠道部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9270, 'INC2026-Q3-014', 'incentive', 9024, '星驰分销 Q3 返利计提审批', 96, '财务部·王雅琴', '2026-10-25', '财务总监', 'in_progress', NULL, '[{"at":"2026-10-25","actor":"财务部·王雅琴","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9271, 'INC2026-Q3-019', 'incentive', 9012, '晶科新能源 Q3 SPIF 计提审批', 210, '财务部·王雅琴', '2026-11-06', '财务总监', 'in_progress', NULL, '[{"at":"2026-11-06","actor":"财务部·王雅琴","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9272, 'TIER2026-0031', 'tier', 9001, '华鼎精密供应商分层调整至战略', 0, '采购部·周敏', '2026-11-01', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-01","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9273, 'TIER2026-0034', 'tier', 9010, '西部天成渠道分层调整', 0, '渠道部·林川', '2026-11-12', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-12","actor":"渠道部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9274, 'EX2026-0003', 'exit', 9005, '云启信息退出与承接方案审批', 0, '采购部·周敏', '2026-11-03', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-03","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9275, 'EX2026-0007', 'exit', 9014, '味源食品退出审批', 0, '渠道部·林川', '2026-11-09', '采购总监', 'in_progress', NULL, '[{"at":"2026-11-09","actor":"渠道部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9276, 'CT2026-0088', 'contract', 9015, '天工智能年度框架合同审批', 780, '法务部·钱律', '2026-11-05', '法务负责人', 'in_progress', NULL, '[{"at":"2026-11-05","actor":"法务部·钱律","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9277, 'CT2026-0092', 'contract', 9019, '盛达包装补充协议审批', 35, '法务部·钱律', '2026-11-13', '法务负责人', 'in_progress', NULL, '[{"at":"2026-11-13","actor":"法务部·钱律","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9278, 'RFQ2026-009', 'sourcing', 9003, '恒通新材改性粒子比价（已通过）', 96, '采购部·周敏', '2026-10-20', '采购经理', 'approved', NULL, '[{"at":"2026-10-20","actor":"采购部·周敏","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9279, 'PP2026-0061', 'price_protection', 9019, '盛达包装价保护申请（已驳回）', 58, '渠道部·林川', '2026-10-18', '财务总监', 'rejected', NULL, '[{"at":"2026-10-18","actor":"渠道部·林川","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9280, 'INC2026-Q3-008', 'incentive', 9011, '瑞泽生物 Q3 MDF 计提（已撤回）', 44, '财务部·王雅琴', '2026-10-30', '财务总监', 'withdrawn', NULL, '[{"at":"2026-10-30","actor":"财务部·王雅琴","action":"提交申请","opinion":"已按流程提交，请审批。","node":"发起人"}]', '0', '000000', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;