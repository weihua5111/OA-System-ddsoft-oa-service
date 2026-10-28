-- ============================================================================
-- V20261026_04 CRM 种子数据归属人对齐真实账号（20261026-chenweihua）
--
-- 背景：V20261026_03 的种子数据把归属人写成 100/101/102（张三/李四/王五），
-- 但 sys_user 里这三个 id 并不存在 —— 真实账号是 3=张三、4=李四、
-- 2054014278260736002=王五，1=admin。
--
-- 后果（三条都很难第一时间想到）：
--   1. 归属人指向不存在的人：转交/领取写成这些 id 后，按人筛选查不到任何行；
--   2. 人员选择器下拉里没有这三个人，转交动作选不到目标；
--   3. 数据范围按 owner_id 收敛时，登录人是张三（id=3）却一条自己的数据都看不到。
--
-- 本脚本把各表的归属人 / 创建人 / 处理人 id 映射到真实账号，
-- 并把归属部门对齐到该账号在 sys_user 里的部门。
--
-- 幂等性：全部为 CASE 映射，已映射过的行再次执行是空操作，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 一、归属人 id 对齐
-- ----------------------------------------------------------------------------
UPDATE fe_crm_campaign SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_competitor SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_contact SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_customer SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_expense SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_invoice SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_lead SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_opportunity SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_order SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_payment SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_payment_plan SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_refund SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_schedule SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_target SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_task SET owner_id = CASE owner_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE owner_id END WHERE owner_id IN (100, 101, 102);
UPDATE fe_crm_email_task SET creator_id = CASE creator_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE creator_id END WHERE creator_id IN (100, 101, 102);
UPDATE fe_crm_export_record SET creator_id = CASE creator_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE creator_id END WHERE creator_id IN (100, 101, 102);
UPDATE fe_crm_followup SET creator_id = CASE creator_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE creator_id END WHERE creator_id IN (100, 101, 102);
UPDATE fe_crm_import_record SET creator_id = CASE creator_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE creator_id END WHERE creator_id IN (100, 101, 102);
UPDATE fe_crm_sms_record SET creator_id = CASE creator_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE creator_id END WHERE creator_id IN (100, 101, 102);
UPDATE fe_crm_sms_task SET creator_id = CASE creator_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE creator_id END WHERE creator_id IN (100, 101, 102);
UPDATE fe_crm_work_report SET submitter_id = CASE submitter_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE submitter_id END WHERE submitter_id IN (100, 101, 102);
UPDATE fe_crm_work_order SET handler_id = CASE handler_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE handler_id END WHERE handler_id IN (100, 101, 102);
UPDATE fe_crm_approval SET applicant_id = CASE applicant_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE applicant_id END WHERE applicant_id IN (100, 101, 102);
UPDATE fe_crm_reimbursement SET applicant_id = CASE applicant_id WHEN 100 THEN 3 WHEN 101 THEN 4 WHEN 102 THEN 2054014278260736002 ELSE applicant_id END WHERE applicant_id IN (100, 101, 102);

-- ----------------------------------------------------------------------------
-- 二、归属人姓名对齐（姓名取 sys_user.nick_name，避免 id 与姓名对不上）
-- ----------------------------------------------------------------------------
UPDATE fe_crm_campaign t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_competitor t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_contact t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_customer t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_expense t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_invoice t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_lead t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_opportunity t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_order t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_payment t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_payment_plan t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_refund t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_schedule t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_target t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;
UPDATE fe_crm_task t SET owner_name = u.nick_name FROM sys_user u WHERE t.owner_id = u.user_id AND t.owner_name IS DISTINCT FROM u.nick_name;

-- ----------------------------------------------------------------------------
-- 三、归属部门对齐到该账号所在部门
-- ----------------------------------------------------------------------------
UPDATE fe_crm_approval t SET dept_id = u.dept_id FROM sys_user u WHERE t.applicant_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_campaign t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_competitor t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_contact t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_customer t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_email_task t SET dept_id = u.dept_id FROM sys_user u WHERE t.creator_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_export_record t SET dept_id = u.dept_id FROM sys_user u WHERE t.creator_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_followup t SET dept_id = u.dept_id FROM sys_user u WHERE t.creator_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_import_record t SET dept_id = u.dept_id FROM sys_user u WHERE t.creator_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_lead t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_opportunity t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_order t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_reimbursement t SET dept_id = u.dept_id FROM sys_user u WHERE t.applicant_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_schedule t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_sms_record t SET dept_id = u.dept_id FROM sys_user u WHERE t.creator_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_sms_task t SET dept_id = u.dept_id FROM sys_user u WHERE t.creator_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_target t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_task t SET dept_id = u.dept_id FROM sys_user u WHERE t.owner_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_work_order t SET dept_id = u.dept_id FROM sys_user u WHERE t.handler_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;
UPDATE fe_crm_work_report t SET dept_id = u.dept_id FROM sys_user u WHERE t.submitter_id = u.user_id AND u.dept_id IS NOT NULL AND t.dept_id IS DISTINCT FROM u.dept_id;

-- 客户表的 dept_name 是部门名的冗余快照，要跟着 dept_id 一起对齐
UPDATE fe_crm_customer c SET dept_name = d.dept_name FROM sys_dept d WHERE c.dept_id = d.dept_id AND c.dept_name IS DISTINCT FROM d.dept_name;

-- ----------------------------------------------------------------------------
-- 四、协作人 team 里的 userId 同步（jsonb 数组，元素形如 {"userId":"101","name":"李四"}）
-- ----------------------------------------------------------------------------
UPDATE fe_crm_customer c
SET team = (
    SELECT jsonb_agg(
        CASE e->>'userId'
            WHEN '100' THEN e || jsonb_build_object('userId', '3')
            WHEN '101' THEN e || jsonb_build_object('userId', '4')
            WHEN '102' THEN e || jsonb_build_object('userId', '2054014278260736002')
            ELSE e END
        ORDER BY ord)
    FROM jsonb_array_elements(c.team) WITH ORDINALITY AS t(e, ord))
WHERE jsonb_typeof(c.team) = 'array'
  AND EXISTS (SELECT 1 FROM jsonb_array_elements(c.team) x WHERE x->>'userId' IN ('100', '101', '102'));
UPDATE fe_crm_opportunity c
SET team = (
    SELECT jsonb_agg(
        CASE e->>'userId'
            WHEN '100' THEN e || jsonb_build_object('userId', '3')
            WHEN '101' THEN e || jsonb_build_object('userId', '4')
            WHEN '102' THEN e || jsonb_build_object('userId', '2054014278260736002')
            ELSE e END
        ORDER BY ord)
    FROM jsonb_array_elements(c.team) WITH ORDINALITY AS t(e, ord))
WHERE jsonb_typeof(c.team) = 'array'
  AND EXISTS (SELECT 1 FROM jsonb_array_elements(c.team) x WHERE x->>'userId' IN ('100', '101', '102'));
UPDATE fe_crm_order c
SET team = (
    SELECT jsonb_agg(
        CASE e->>'userId'
            WHEN '100' THEN e || jsonb_build_object('userId', '3')
            WHEN '101' THEN e || jsonb_build_object('userId', '4')
            WHEN '102' THEN e || jsonb_build_object('userId', '2054014278260736002')
            ELSE e END
        ORDER BY ord)
    FROM jsonb_array_elements(c.team) WITH ORDINALITY AS t(e, ord))
WHERE jsonb_typeof(c.team) = 'array'
  AND EXISTS (SELECT 1 FROM jsonb_array_elements(c.team) x WHERE x->>'userId' IN ('100', '101', '102'));
