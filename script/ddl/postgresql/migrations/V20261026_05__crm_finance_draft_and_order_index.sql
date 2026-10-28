-- =============================================================================
-- CMR 模块 · 迁移 05：财务草稿态 + 审批单关联回填 + 订单按商机索引
-- 20261026-chenweihua
--
-- 背景：
--   1) 回款 / 退款 / 报销三张单据表原先没有草稿态，「审批中」被同时当成草稿与待审批使用，
--      导致新建的单据在列表里看不出到底提交没提交。功能清单 §8.2 / §9 规定这三类单据
--      「同订单审批模式」，而订单有「未提交（草稿）」态，因此补齐 unsubmitted 状态。
--   2) 种子里 payment / reimbursement 的审批单 biz_id 为空，审批中心点进去找不到源单据。
--   3) 商机删除规则要判断「是否已转订单」，且商机详情要列关联订单，
--      需要按 opportunity_id 反查订单，该列原先无索引。
--
-- 幂等：全部为 UPDATE / CREATE INDEX IF NOT EXISTS，可重复执行。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 财务单据草稿态回填
--    判据：status='approving' 且 approval_id 为空 —— 有审批单才是真的待审批，
--    没有审批单的只可能是建好还没提交审批的草稿。
-- -----------------------------------------------------------------------------
UPDATE fe_crm_payment
SET status = 'unsubmitted', update_time = NOW()
WHERE status = 'approving' AND approval_id IS NULL AND del_flag = '0';

UPDATE fe_crm_refund
SET status = 'unsubmitted', update_time = NOW()
WHERE status = 'approving' AND approval_id IS NULL AND del_flag = '0';

UPDATE fe_crm_reimbursement
SET status = 'unsubmitted', update_time = NOW()
WHERE status = 'approving' AND approval_id IS NULL AND del_flag = '0';

-- -----------------------------------------------------------------------------
-- 2) 审批单补回源单据
--    biz_id 指向业务单据 id，biz_name 带上单据名称，审批中心才点得进去。
-- -----------------------------------------------------------------------------
UPDATE fe_crm_approval a
SET biz_id = p.id,
    biz_name = COALESCE(p.customer_name, p.customer_id::varchar),
    update_time = NOW()
FROM fe_crm_payment p
WHERE a.biz_type = 'payment'
  AND a.biz_id IS NULL
  AND p.approval_id = a.id
  AND p.del_flag = '0';

UPDATE fe_crm_approval a
SET biz_id = r.id,
    biz_name = r.applicant_name,
    update_time = NOW()
FROM fe_crm_reimbursement r
WHERE a.biz_type = 'reimbursement'
  AND a.biz_id IS NULL
  AND r.approval_id = a.id
  AND r.del_flag = '0';

UPDATE fe_crm_approval a
SET biz_id = f.id,
    biz_name = COALESCE(f.customer_name, f.customer_id::varchar),
    update_time = NOW()
FROM fe_crm_refund f
WHERE a.biz_type = 'refund'
  AND a.biz_id IS NULL
  AND f.approval_id = a.id
  AND f.del_flag = '0';

-- -----------------------------------------------------------------------------
-- 3) 订单按商机反查索引
--    商机删除要判「是否已转订单」，商机详情要列关联订单，两处都按 opportunity_id 查。
-- -----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_crm_order_opportunity ON fe_crm_order (opportunity_id);

-- -----------------------------------------------------------------------------
-- 4) 状态取值说明随实现同步
-- -----------------------------------------------------------------------------
COMMENT ON COLUMN fe_crm_payment.status IS '未提交 unsubmitted / 审批中 approving / 已通过 approved / 被否决 rejected / 已撤销 revoked / 被驳回 returned';
COMMENT ON COLUMN fe_crm_refund.status IS '未提交 unsubmitted / 审批中 approving / 已通过 approved / 被否决 rejected / 已撤销 revoked / 被驳回 returned';
COMMENT ON COLUMN fe_crm_reimbursement.status IS '未提交 unsubmitted / 审批中 approving / 已通过 approved / 被否决 rejected / 已撤销 revoked / 被驳回 returned';
COMMENT ON COLUMN fe_crm_approval.status IS '审批中 approving / 已通过 approved / 被否决 rejected / 已撤销 revoked / 被驳回 returned（审批单无草稿态，未提交的单据不产生审批单）';
