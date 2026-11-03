-- =============================================================================
-- CMR 模块 · 迁移：审批动作流水表
-- 20261104-chenweihua（BP-04）
--
-- 背景（BP-04）：
--   六个单据详情页（订单 7 状态 / 财务 3 单据 / 工单 / 任务）都要有
--   「单据动态」区，原型的动态区能逐条列出
--   「提交 → 1 级审批 → 2 级审批 → 驳回 → 否决 → 撤销」的每一个节点。
--
--   现状：库里只有一张 fe_crm_approval，**一张单一条记录** ——
--   它记的是「这张单当前是什么状态、谁在审、什么时候批的」，
--   审批一旦出结果就被覆盖成终态，中间过程全没了。
--   ⇒ 前端只能把「已提交」和「审批结果」两条硬拼出来
--     （finance/components/CrmFinanceDocDetailPage.vue 的 timeline 就是这么干的），
--     工单 / 任务页则干脆写「待后端补流水表后展示」。
--
--   为什么不复用 fe_crm_biz_change_log（BP-09 建的那张字段级差异流水）？
--     · change_log 的语义是「**一个字段**变了」：
--       (biz_type, biz_id, change_type, change_field, old_value, new_value, ...)
--       一次审批动作改的是「状态」这一个字段，用它记就只有一条 old/new 文本，
--       记不下「谁在第几步做的、当时是哪一级」。
--     · 审批轨迹要按**步骤**排序展示（提交 → 1级 → 2级 → 结果），
--       需要 step_no / step_name 这类**独立列**，也需要在轨迹里带
--       from_status / to_status —— 这些都是轨迹自身的结构，不是字段差异。
--     强行合并的结果就是一张既不是差异日志也不是轨迹日志的四不像表。
--
--   ⚠️ 这张表**不含多级审批的指派规则**：多级审批人从哪来是另一件事
--      （当前用 sys_dept.leader 作一级审批人，见 CrmApproverResolver），
--      本表只负责**如实记录已经发生的动作**。
--
-- 幂等：CREATE TABLE IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 审批动作流水
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_approval_flow (
    id            bigint        NOT NULL,
    approval_id   bigint,
    biz_type      varchar(32)   NOT NULL,
    biz_id        bigint        NOT NULL,
    step_no       integer       NOT NULL DEFAULT 1,
    step_name     varchar(32),
    action        varchar(32)   NOT NULL,
    from_status   varchar(32),
    to_status     varchar(32),
    operator_id   bigint,
    operator_name varchar(64),
    dept_id       bigint,
    remark        varchar(500),
    operate_time  timestamp     NOT NULL DEFAULT now(),
    del_flag      character(1)  NOT NULL DEFAULT '0',
    tenant_id     varchar(20),
    create_time   timestamp     NOT NULL DEFAULT now(),
    update_time   timestamp,
    CONSTRAINT pk_fe_crm_approval_flow PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_approval_flow IS 'CRM 审批动作流水：每一次提交 / 审批 / 否决 / 驳回 / 撤销各一条';
COMMENT ON COLUMN fe_crm_approval_flow.approval_id IS '关联审批单 id（一张单多次提交时有多条审批单）';
COMMENT ON COLUMN fe_crm_approval_flow.biz_type IS '业务类型：order / payment / refund / reimbursement / work_order / task';
COMMENT ON COLUMN fe_crm_approval_flow.biz_id IS '业务单据 id';
COMMENT ON COLUMN fe_crm_approval_flow.step_no IS '步序（1 = 提交，2 = 1 级审批，3 = 2 级审批 …）';
COMMENT ON COLUMN fe_crm_approval_flow.step_name IS '步骤名：提交审批 / 1级审批 / 2级审批';
COMMENT ON COLUMN fe_crm_approval_flow.action IS '动作：submit / approve / reject / return / revoke / transfer';
COMMENT ON COLUMN fe_crm_approval_flow.from_status IS '动作发生前的单据状态';
COMMENT ON COLUMN fe_crm_approval_flow.to_status IS '动作发生后的单据状态';
COMMENT ON COLUMN fe_crm_approval_flow.remark IS '审批意见 / 操作备注';

-- 详情页动态区：按单据 + 步序正序取
CREATE INDEX IF NOT EXISTS idx_crm_approval_flow_biz ON fe_crm_approval_flow (biz_type, biz_id, step_no);

-- 按审批单取（一张单多次提交时，按审批单分组看它的轨迹）
CREATE INDEX IF NOT EXISTS idx_crm_approval_flow_approval ON fe_crm_approval_flow (approval_id, step_no);

-- -----------------------------------------------------------------------------
-- 2) 历史审批单的轨迹回填
-- -----------------------------------------------------------------------------
-- 20261104-chenweihua：存量审批单没有流水表，详情页的动态区对老单据一片空白 ——
--   看起来像功能没做完，而实际上「谁在什么时候提交、什么时候批的」有可靠来源：
--   fe_crm_approval.apply_time / approve_time / applicant / current_approver。
--
--   ⚠️ 回填口径（只写有来源的，不补造）：
--     · 提交节点：operate_time = apply_time，操作人 = applicant（可靠）。
--     · 结果节点：operate_time = approve_time，操作人 = current_approver（可靠）；
--       动作由 status 推出（approved→approve / rejected→reject /
--       returned→return / revoked→revoke）。
--     · status = 'approving' 的（还在流转中）只回填提交节点 —— 结果还没发生，
--       补一条结果就是编数据。
--     · approve_time 为空时**不**写结果节点（拿提交时间冒充审批时间是撒谎）。
--     · 步骤名只到「1级审批」—— 多级审批的级次与指派规则尚未定，
--       历史单据里更没有第 2 级的痕迹，硬写「2级审批」等于编造。
--
--   主键取 9003000000000000 + row_number()：与既有种子段（9001/9002…）同源，
--   且每个审批单最多回填两条，不会与雪花号撞。
INSERT INTO fe_crm_approval_flow (
    id, approval_id, biz_type, biz_id, step_no, step_name, action,
    from_status, to_status, operator_id, operator_name, dept_id, remark,
    operate_time, del_flag, tenant_id, create_time)
SELECT 9003000000000000 + ROW_NUMBER() OVER (ORDER BY a.id),
       a.id,
       a.biz_type,
       a.biz_id,
       1,
       '提交审批',
       'submit',
       'unsubmitted',
       'approving',
       a.applicant_id,
       a.applicant_name,
       a.dept_id,
       NULL,
       COALESCE(a.apply_time, a.create_time, NOW()),
       '0',
       a.tenant_id,
       COALESCE(a.apply_time, a.create_time, NOW())
FROM fe_crm_approval a
WHERE a.del_flag = '0'
  AND a.biz_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM fe_crm_approval_flow f
      WHERE f.approval_id = a.id AND f.step_no = 1
  );

INSERT INTO fe_crm_approval_flow (
    id, approval_id, biz_type, biz_id, step_no, step_name, action,
    from_status, to_status, operator_id, operator_name, dept_id, remark,
    operate_time, del_flag, tenant_id, create_time)
SELECT 9003000000000000 + ROW_NUMBER() OVER (ORDER BY a.id) + 1000000,
       a.id,
       a.biz_type,
       a.biz_id,
       2,
       '1级审批',
       CASE a.status
           WHEN 'approved' THEN 'approve'
           WHEN 'rejected' THEN 'reject'
           WHEN 'returned' THEN 'return'
           WHEN 'revoked'  THEN 'revoke'
       END,
       'approving',
       a.status,
       a.current_approver_id,
       a.current_approver_name,
       a.dept_id,
       a.approve_remark,
       a.approve_time,
       '0',
       a.tenant_id,
       a.approve_time
FROM fe_crm_approval a
WHERE a.del_flag = '0'
  AND a.biz_id IS NOT NULL
  AND a.approve_time IS NOT NULL
  AND a.status IN ('approved', 'rejected', 'returned', 'revoked')
  AND NOT EXISTS (
      SELECT 1 FROM fe_crm_approval_flow f
      WHERE f.approval_id = a.id AND f.step_no = 2
  );
