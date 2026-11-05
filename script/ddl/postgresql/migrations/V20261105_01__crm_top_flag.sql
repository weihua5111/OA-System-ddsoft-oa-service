-- =============================================================================
-- CMR 模块 · 迁移：列表「置顶」标记（BP-14）
-- 20261105-chenweihua
--
-- 背景（BP-14）：
--   原型《客户列表》《销售线索》《公共线索》《全部商机》《全部订单》《回款管理》
--   《公海客户》《垃圾客户》《客户高级筛选》《确认报价》的**行内动作**与**底栏「更多操作」**
--   里都有「置顶 / 置顶记录」这一项（Axure 注释原文可查：
--   「下拉选项：添加协作 / 重点关注 / 置顶记录 / 删除记录」，
--   行内是「跟进 / 编辑 / 置顶 / 删除」）。
--
--   但库里从来没有置顶字段，前端只能逐处如实提示「后端没有置顶字段」——
--   客户列表 / 销售线索 / 公共线索 / 全部商机 / 全部订单 / 回款管理 / 客户高级筛选 / 确认报价
--   八个入口全部如此。这是一个「原型要、后端没有、点了没反应」的真缺口，
--   而不是一个可以靠前端绕过去的交互细节：置顶没有后端支撑就等于没有这个功能。
--
-- 口径决定（写在这里，避免以后各说各话）：
--   · **置顶 = 记录上的一个标志位（is_top），不是「个人置顶」**：
--     与库里已有的 is_key（重点客户）同性质 —— 都是「这条记录对我重要」的项目属性。
--     做成个人置顶需要另建「置顶记录表 + 列表排序用 EXISTS 子查询」，
--     而排序子查询要拼 SQL 片段，与 CRM 域「零裸 SQL / 零 XML」的硬约束冲突；
--     标志位列则可以直接用 MyBatis-Plus 的 LambdaQueryWrapper 排序，不破规范。
--   · **置顶是全局标记**：置顶后所有人在列表里都能看到它排在最前。
--     与 is_key 重点客户的可见性一致，不引入新的权限口径。
--   · **排序口径**：置顶优先是第一排序键，用户自己选的排序是第二排序键 ——
--     即 `ORDER BY is_top DESC, <用户排序>, id ASC`。
--     也就是说「置顶 + 按金额倒序」是「置顶的在前、组内按金额倒序」，不是「把用户排序顶掉」。
--   · **char(1) 的 '0'/'1'**：与 is_key / is_public / is_trash 一致，
--     出参统一挂 CrmFlagSerializer 成 boolean，避免同一个字段两套真假判断。
--   · **报价记录不单独建表**：原型《确认报价》的「置顶记录」针对的是报价记录，
--     而报价没有独立表（挂在商机上），所以《确认报价》页的置顶走商机域的 is_top。
--
-- 幂等：ALTER TABLE ... ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，
--      重复执行不报错、不重复加列。
-- =============================================================================

-- ---------------------------------------------------------------- 客户
ALTER TABLE fe_crm_customer
    ADD COLUMN IF NOT EXISTS is_top char(1) NOT NULL DEFAULT '0';

COMMENT ON COLUMN fe_crm_customer.is_top IS '1 置顶（BP-14：置顶的记录在列表里排最前）';

CREATE INDEX IF NOT EXISTS idx_crm_customer_top
    ON fe_crm_customer (is_top, create_time DESC)
    WHERE del_flag = '0';

-- ---------------------------------------------------------------- 线索
ALTER TABLE fe_crm_lead
    ADD COLUMN IF NOT EXISTS is_top char(1) NOT NULL DEFAULT '0';

COMMENT ON COLUMN fe_crm_lead.is_top IS '1 置顶（BP-14：置顶的记录在列表里排最前）';

CREATE INDEX IF NOT EXISTS idx_crm_lead_top
    ON fe_crm_lead (is_top, create_time DESC)
    WHERE del_flag = '0';

-- ---------------------------------------------------------------- 商机
ALTER TABLE fe_crm_opportunity
    ADD COLUMN IF NOT EXISTS is_top char(1) NOT NULL DEFAULT '0';

COMMENT ON COLUMN fe_crm_opportunity.is_top IS '1 置顶（BP-14：置顶的记录在列表里排最前）';

CREATE INDEX IF NOT EXISTS idx_crm_opportunity_top
    ON fe_crm_opportunity (is_top, create_time DESC)
    WHERE del_flag = '0';

-- ---------------------------------------------------------------- 订单
ALTER TABLE fe_crm_order
    ADD COLUMN IF NOT EXISTS is_top char(1) NOT NULL DEFAULT '0';

COMMENT ON COLUMN fe_crm_order.is_top IS '1 置顶（BP-14：置顶的记录在列表里排最前）';

CREATE INDEX IF NOT EXISTS idx_crm_order_top
    ON fe_crm_order (is_top, create_time DESC)
    WHERE del_flag = '0';

-- ---------------------------------------------------------------- 回款
ALTER TABLE fe_crm_payment
    ADD COLUMN IF NOT EXISTS is_top char(1) NOT NULL DEFAULT '0';

COMMENT ON COLUMN fe_crm_payment.is_top IS '1 置顶（BP-14：置顶的记录在列表里排最前）';

CREATE INDEX IF NOT EXISTS idx_crm_payment_top
    ON fe_crm_payment (is_top, create_time DESC)
    WHERE del_flag = '0';
