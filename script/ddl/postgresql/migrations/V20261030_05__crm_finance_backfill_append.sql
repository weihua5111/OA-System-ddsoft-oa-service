-- =============================================================================
-- CMR 模块 · 迁移 15：财务域历史数据回填（追加，BP-11）
-- 20261031-chenweihua
--
-- 背景（BP-11）：
--   V20261030_04 回填了归属部门 / 计划期次 / 回款类型，
--   还有两处页面上仍然显示「—」的历史数据没有值，这里补上：
--   1) 回款单期次 —— 「回款期次」列；
--   2) 费用名称   —— 「费用名称」列。
--
-- 幂等：全部 UPDATE 都带 IS NULL / 条件判据，重复执行结果一致。
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1) 回款单期次：该订单下首个「已回款金额 > 0」的回款计划期次。
--    历史数据里唯一对得上的口径 —— 审批通过时后端也是按「计划日期升序依次冲抵」记期次的，
--    已回款金额 > 0 的那一期就是被回款冲抵掉的那一期。
--    该订单下还没有任何已回款期次时留空：历史单据里没有的事实不硬造。
-- ---------------------------------------------------------------------------
UPDATE fe_crm_payment p
   SET period = s.period
  FROM (SELECT DISTINCT ON (order_id) order_id, period
          FROM fe_crm_payment_plan
         WHERE del_flag = '0'
           AND order_id IS NOT NULL
           AND period IS NOT NULL
           AND received_amount IS NOT NULL
           AND received_amount > 0
         ORDER BY order_id, plan_date, id) s
 WHERE s.order_id = p.order_id
   AND p.period IS NULL;

-- ---------------------------------------------------------------------------
-- 2) 费用名称：按费用类型推导（类型文案 + 「费」）。
--    原型《费用管理》的「费用名称」示例值就是「招待费」—— 与费用类型同源，
--    所以这里按类型推导不是编数据，而是把原型本来的口径补到库里。
-- ---------------------------------------------------------------------------
UPDATE fe_crm_expense
   SET expense_name = CASE expense_type
         WHEN 'travel' THEN '差旅费'
         WHEN 'entertain' THEN '招待费'
         WHEN 'transport' THEN '交通费'
         WHEN 'gift' THEN '礼品费'
         WHEN 'other' THEN '其它费'
       END
 WHERE expense_name IS NULL
   AND expense_type IS NOT NULL;
