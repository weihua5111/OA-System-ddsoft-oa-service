-- =============================================================================
-- CMR 模块 · 迁移 07：修正商机种子漏斗形状
-- 20261026-chenweihua
--
-- 背景：
--   契约 §3.4 定义的阶段转化率 = 本阶段数量 ÷ 上一阶段数量（initial → communicate
--   → quote → won / lost，won 与 lost 是 quote 的旁支，分母都取 quote）。
--   算法本身没有问题，出现「深入沟通 300.00%」是种子数据的形状问题：
--   V03 的阶段分布是 initial=1 / communicate=3 / quote=2 / won=1 / lost=1，
--   3 ÷ 1 = 300%。转化率超过 100% 在销售漏斗里不成立，页面上的数字没有参考价值。
--
-- 处理方式：
--   只增不改 —— 不修改任何已有商机的阶段、金额、归属人，避免动到种子之间已建立的
--   订单 / 跟进 / 日程引用关系。改为补 3 条 initial 阶段的商机，把分布调整成
--   initial=4 / communicate=3 / quote=2 / won=1 / lost=1（合计 11 条），
--   对应转化率 100% / 75% / 66.67% / 50% / 50%，沿链条单调不增。
--
-- 归属口径：
--   新商机的归属人、归属部门、联系人归属与客户归属保持一致，
--   都指向 V20261026_04 已对齐过的 sys_user 真实账号（3=张三/101、4=李四/102、
--   2054014278260736002=王五/100），不引入新的归属人取值。
--
-- 幂等：INSERT ... WHERE NOT EXISTS，重复执行不会重复插入。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 补充 initial 阶段商机 3 条
--    联系人选择：优先挑「有联系人但还没有商机」的客户，让新增商机挂在真实存在的
--    客户与联系人上，而不是凭空造客户。
--      9003000000000005 王明    → 客户 9001000000000004 明远建材贸易行（该客户暂无商机）
--      9003000000000001 周建国  → 客户 9001000000000001 华创智能制造（该联系人暂无商机）
--      9003000000000004 孙丽    → 客户 9001000000000003 恒瑞医药（同客户第二条商机）
-- -----------------------------------------------------------------------------
INSERT INTO fe_crm_opportunity (id, opp_no, opp_name, customer_id, customer_name, contact_id, contact_name, amount, stage, probability, status, products, expected_close_date, actual_close_date, loss_reason, owner_id, owner_name, dept_id, team, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9005000000000009::bigint,'SJ2026010009','明远建材仓储系统采购','9001000000000004'::bigint,'明远建材贸易行',9003000000000005::bigint,'王明',360000.00,'initial',20,'open','[]'::jsonb,CURRENT_DATE + 120,NULL::date,NULL,2054014278260736002,'王五',100,'[]'::jsonb,'首次接触，等待需求确认','0','000000',0,1,NOW()),
 (9005000000000010::bigint,'SJ2026010010','华创智能仓储规划','9001000000000001'::bigint,'华创智能制造有限公司',9003000000000001::bigint,'周建国',220000.00,'initial',15,'open','[]'::jsonb,CURRENT_DATE + 100,NULL::date,NULL,3,'张三',101,'[]'::jsonb,'新产线前期方案沟通','0','000000',0,1,NOW()),
 (9005000000000011::bigint,'SJ2026010011','恒瑞医药新业务线立项','9001000000000003'::bigint,'恒瑞医药集团股份有限公司',9003000000000004::bigint,'孙丽',640000.00,'initial',20,'open','[]'::jsonb,CURRENT_DATE + 150,NULL::date,NULL,4,'李四',102,'[]'::jsonb,'新业务线立项调研','0','000000',0,1,NOW())
) AS t(id,opp_no,opp_name,customer_id,customer_name,contact_id,contact_name,amount,stage,probability,status,products,expected_close_date,actual_close_date,loss_reason,owner_id,owner_name,dept_id,team,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_opportunity o WHERE o.id = t.id);

-- -----------------------------------------------------------------------------
-- 2) 阶段取值说明随实现同步
-- -----------------------------------------------------------------------------
COMMENT ON COLUMN fe_crm_opportunity.stage IS 'initial 初步沟通 / communicate 深入沟通 / quote 产品报价 / won 成交商机 / lost 流失商机';
