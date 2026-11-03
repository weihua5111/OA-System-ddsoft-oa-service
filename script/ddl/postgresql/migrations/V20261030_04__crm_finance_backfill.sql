-- =============================================================================
-- CMR 模块 · 迁移 14：财务域历史数据回填（BP-11）
-- 20261030-chenweihua
--
-- 背景（BP-11）：
--   V20261030_03 补齐了财务六张表的新列，但历史行全是 NULL，
--   结果是页面上「订单归属部门」「回款期次」「回款类型」依旧显示「—」，
--   「下属」页签按 dept_id 收敛时也一条都查不出来。
--
-- 本次回填的三类值都是**可由现有数据唯一推导**的，不编造业务事实：
--   1) dept_id      = 所属订单的归属部门；没有订单时取负责人（sys_user）的部门。
--                    与页面「订单归属部门」列的口径一致。
--   2) period       = 同订单内按「计划回款日期」升序的期次序号（1 起）。
--                    回款计划本来就是「同一订单分几期还钱」，序号是数据的自然序。
--   3) payment_type = 本次回款金额 >= 订单总金额 记全款(full)，否则记部分(partial)。
--
-- 不回填的：apply_time / approve_time。
--   提交时间与审批时间只能来自真实的提交/审批动作，
--   拿创建时间冒充提交时间是谎报业务事实 —— 没有值就显示「—」。
--
-- 幂等：全部 UPDATE 都带 IS NULL / 条件判据，重复执行结果一致。
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1) 归属部门：先取所属订单的归属部门
-- ---------------------------------------------------------------------------
UPDATE fe_crm_payment p
   SET dept_id = o.dept_id
  FROM fe_crm_order o
 WHERE o.id = p.order_id
   AND p.dept_id IS NULL
   AND o.dept_id IS NOT NULL;

UPDATE fe_crm_payment_plan p
   SET dept_id = o.dept_id
  FROM fe_crm_order o
 WHERE o.id = p.order_id
   AND p.dept_id IS NULL
   AND o.dept_id IS NOT NULL;

UPDATE fe_crm_refund r
   SET dept_id = o.dept_id
  FROM fe_crm_order o
 WHERE o.id = r.order_id
   AND r.dept_id IS NULL
   AND o.dept_id IS NOT NULL;

UPDATE fe_crm_expense e
   SET dept_id = o.dept_id
  FROM fe_crm_order o
 WHERE o.id = e.order_id
   AND e.dept_id IS NULL
   AND o.dept_id IS NOT NULL;

UPDATE fe_crm_invoice i
   SET dept_id = o.dept_id
  FROM fe_crm_order o
 WHERE o.id = i.order_id
   AND i.dept_id IS NULL
   AND o.dept_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- 1b) 归属部门：没有订单的行取负责人（sys_user）的部门
-- ---------------------------------------------------------------------------
UPDATE fe_crm_payment p
   SET dept_id = u.dept_id
  FROM sys_user u
 WHERE u.user_id = p.owner_id
   AND p.dept_id IS NULL
   AND u.dept_id IS NOT NULL;

UPDATE fe_crm_payment_plan p
   SET dept_id = u.dept_id
  FROM sys_user u
 WHERE u.user_id = p.owner_id
   AND p.dept_id IS NULL
   AND u.dept_id IS NOT NULL;

UPDATE fe_crm_refund r
   SET dept_id = u.dept_id
  FROM sys_user u
 WHERE u.user_id = r.owner_id
   AND r.dept_id IS NULL
   AND u.dept_id IS NOT NULL;

UPDATE fe_crm_expense e
   SET dept_id = u.dept_id
  FROM sys_user u
 WHERE u.user_id = e.owner_id
   AND e.dept_id IS NULL
   AND u.dept_id IS NOT NULL;

UPDATE fe_crm_invoice i
   SET dept_id = u.dept_id
  FROM sys_user u
 WHERE u.user_id = i.owner_id
   AND i.dept_id IS NULL
   AND u.dept_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- 2) 回款计划期次：同订单内按计划回款日期升序的序号
-- ---------------------------------------------------------------------------
UPDATE fe_crm_payment_plan p
   SET period = s.rn
  FROM (SELECT id,
               ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY plan_date, id) AS rn
          FROM fe_crm_payment_plan
         WHERE del_flag = '0'
           AND order_id IS NOT NULL) s
 WHERE s.id = p.id
   AND p.period IS NULL;

-- ---------------------------------------------------------------------------
-- 3) 回款类型：本笔金额 >= 订单总金额 记全款，否则记部分
-- ---------------------------------------------------------------------------
UPDATE fe_crm_payment p
   SET payment_type = CASE WHEN p.amount >= o.amount THEN 'full' ELSE 'partial' END
  FROM fe_crm_order o
 WHERE o.id = p.order_id
   AND p.payment_type IS NULL
   AND p.amount IS NOT NULL
   AND o.amount IS NOT NULL;
