-- =============================================================================
-- CMR 模块 · 迁移：财务各表「归属部门」补回填
-- 20261104-chenweihua（BP-04 回归修复）
--
-- 背景（BP-04 收尾回归时暴露）：
--   BP-11 交付时用 V20261030_04 把财务 5 张表的 dept_id 全量回填了，
--   口径是「先取所属订单的归属部门，没有订单时取负责人（sys_user）所在部门」。
--
--   但 **V20261031_04（BP-05a-2 提成规则种子）跑在 BP-11 回填之后**，
--   它往 fe_crm_payment 插了 3 条种子回款（金额档 1% / 2.5% / 时间档 1.5% 三条规则分支），
--   那条 INSERT 的列清单里**没有 dept_id**，于是这 3 行的 dept_id 是 NULL。
--
--   后果：回款单的「归属部门」列出现空值，且这 3 行在财务三页的「下属」页签里
--   （dept_id 收敛口径）查不出来 —— 页面上表现为「这单没有部门」，
--   实际是种子数据漏填，不是业务事实。
--
--   为什么不用「改 V20261031_04 补上 dept_id」：
--     迁移一旦被 Flyway 应用就不能再改（校验和会变），只能追加新版本号。
--
--   为什么不在运行期代码里兜：
--     运行期新建回款单的路径（PaymentApplicationService.create → resolveDeptId）
--     本来就会写 dept_id，漏的只有种子数据。所以这是**一次性数据修复**，
--     不是代码缺陷 —— 代码补一个兜底反而会让「种子没填部门」和「运行期没部门」两种情况分不清。
--
-- 幂等：全部 UPDATE 带 dept_id IS NULL 判据，重复执行结果一致。
--
-- 口径与 V20261030_04 完全一致（先订单后负责人），不要在这里另立一套口径 ——
-- 新老单据在「下属」页签里必须落在同一个口径上。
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
-- 2) 归属部门：没有订单的行取负责人（sys_user）的部门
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
