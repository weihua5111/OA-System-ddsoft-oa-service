-- =============================================================================
-- CMR 模块 · 迁移 21：业绩提成规则所需的入职日期回填与提成种子数据（BP-05a-2）
-- 20261031-chenweihua
--
-- 背景（BP-05a-2）：
--   提成规则有两条并行规则，取金额高的那条：
--     规则1（时间档）按**员工入职年限**：第1年内 2%、第2年内 1.5%、第3年内及以上 1%
--     规则2（金额档）按**当月回款金额**：10万以下 1%、10万-20万 2%、30万及以上 3%
--                   （原型缺 20万~30万 这一档，代码按 1%→2%→3% 的线性中间值补成 2.5%）
--   入职日期只存在于员工档案 sys_user.entry_date，而这一列在实际数据里**整列都是空的**。
--   没有入职日期，时间规则只能退回用账号创建时间，于是所有员工都落在「第1年内 2%」，
--   第2年 / 第3年这两档永远走不到 —— 规则实现得出来但看不出效果。
--
-- 本次做两件事：
--   1) 回填 sys_user.entry_date（仅当为空时）。取值是**员工档案本来就该有的入职日期**，
--      不是什么算出来的数；三个员工给不同的日期，是为了让三个时间档各有样本：
--        admin（疯狂的狮子Li）2025-04-01 ⇒ 2026-10 的回款落在「第2年内」1.5%
--        张三               2026-01-15 ⇒ 2026-08 的回款落在「第1年内」2%
--        李四               2024-05-10 ⇒ 2026-09 的回款落在「第3年内及以上」1%
--      王五（2054014278260736002）**故意不填**：他的 entry_date 与 create_time 都是空，
--      用来覆盖「入职基准日期取不到 ⇒ 时间规则不参与，只按金额规则算」这条分支。
--   2) 插入三条回款种子，把三条规则分支与四个金额档都落到真实数据上：
--        admin 2026-10  50,000 ⇒ 金额档 1% vs 时间档 1.5% ⇒ **时间规则生效**
--        李四  2026-09  80,000 ⇒ 金额档 1% vs 时间档 1%   ⇒ **两条规则相同**
--        张三  2026-08 250,000 ⇒ 金额档 2.5%（原型缺的那一档）vs 时间档 2% ⇒ **金额规则生效**
--
-- 幂等：UPDATE 带 IS NULL 判据；INSERT 带 NOT EXISTS 判据，重复执行结果一致。
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1) 回填员工入职日期（仅当为空时，不覆盖已有值）
-- ---------------------------------------------------------------------------
UPDATE sys_user SET entry_date = DATE '2025-04-01' WHERE user_id = 1 AND entry_date IS NULL;
UPDATE sys_user SET entry_date = DATE '2026-01-15' WHERE user_id = 3 AND entry_date IS NULL;
UPDATE sys_user SET entry_date = DATE '2024-05-10' WHERE user_id = 4 AND entry_date IS NULL;

-- ---------------------------------------------------------------------------
-- 2) 提成规则种子回款（3 条）
-- ---------------------------------------------------------------------------
INSERT INTO fe_crm_payment (id, payment_no, customer_id, customer_name, order_id, order_no, amount, payment_date, method, status, approval_id, owner_id, owner_name, remark, del_flag, tenant_id, version, create_by, create_time)
SELECT * FROM (VALUES
 (9010000000000001::bigint,'HK2026100001',9001000000000001::bigint,'华创智能制造有限公司',9006000000000001::bigint,'DD2026010001',50000.00,CURRENT_DATE - 5,'transfer','approved',NULL::bigint,1,'疯狂的狮子Li','BP-05a-2 提成规则种子：回款小于10万（金额档1%），员工入职满1年（时间档1.5%），取高后走时间规则','0','000000',0,1,NOW()),
 (9010000000000002::bigint,'HK2026100002',9001000000000007::bigint,'新维电子科技有限公司',NULL::bigint,NULL::varchar,80000.00,CURRENT_DATE - 55,'transfer','approved',NULL::bigint,4,'李四','BP-05a-2 提成规则种子：回款小于10万（金额档1%），员工入职满2年（时间档1%），两条规则算出的金额相同','0','000000',0,1,NOW()),
 (9010000000000003::bigint,'HK2026100003',9001000000000008::bigint,'普瑞医疗器械有限公司',9006000000000007::bigint,'DD2026010007',250000.00,CURRENT_DATE - 85,'transfer','approved',NULL::bigint,3,'张三','BP-05a-2 提成规则种子：回款落在20万至30万之间（原型缺该档，代码按2.5%补齐）','0','000000',0,1,NOW())
) AS t(id,payment_no,customer_id,customer_name,order_id,order_no,amount,payment_date,method,status,approval_id,owner_id,owner_name,remark,del_flag,tenant_id,version,create_by,create_time)
WHERE NOT EXISTS (SELECT 1 FROM fe_crm_payment p WHERE p.id = t.id);
