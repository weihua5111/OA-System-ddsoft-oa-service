-- =============================================================================
-- CRM 模块 · 迁移：数据范围口径的库侧缺口
-- 20261106-chenweihua（审计 20261106-CRM审计与优化清单 C-1f / C-2 / M-3）
--
-- 【这是什么】
--   契约 §2.2 与原型《通用底层能力》都写着「数据权限范围：我的 / 下属的 / 我协作的 /
--   部门 / 全部，**贯穿所有列表页**」。逐表核对后，库侧真正的缺口只有两类：
--     1) 客户关怀表没有任何归属列 —— 列表想收敛也没有列可筛；
--     2) 业务编号没有唯一约束、且有一列重复索引。
--   其余「没收敛」的列表（跟进 / 通话 / 工单 / 邮件群发 / 短信群发 / 短信记录）
--   库里**本来就有归属列**，只是列名不叫 owner_id（叫 creator_id / caller_id），
--   那部分是代码侧漏接线，不在本脚本里。
--
-- 【口径决定】
--   · 关怀的归属 = **这条提醒对应的客户归谁**。所以在生成提醒时从 fe_crm_customer
--     冗余一份 owner_id / dept_id，查询期直接命中本表列 —— CRM 域有「零裸 SQL / 零 XML」
--     红线，跨表 EXISTS 子查询在 LambdaQueryWrapper 里表达不出来，冗余列是这里唯一
--     不破规范的做法（与 fe_crm_customer 上已有的 dept_id / owner_id 索引同思路）。
--   · 公海客户（owner_id 为空）的提醒不属于任何人的待办，owner_id 留空即「非超管看不到」，
--     这是预期行为而不是数据缺失：没人负责的客户生日提醒，本来就不该进某个人的队列。
--   · 编号唯一约束用**部分唯一索引**（WHERE del_flag = '0'）而不是普通 UNIQUE：
--     本域全部表逻辑删除，普通 UNIQUE 会让「删掉再建同号」直接报库错，
--     而回收站恢复又要求历史行还在 —— 唯一性只对「活着的」记录成立。
--   · 重复索引 idx_fe_crm_customer_last_followup_time 与 idx_crm_customer_last_followup_time
--     列完全相同（都是 last_followup_time 单列 btree），留着只增加写入放大。
--
-- 【幂等】ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / DROP INDEX IF EXISTS，
--        回填 UPDATE 带 owner_id IS NULL 条件 —— 重跑不改变结果。
-- =============================================================================

-- ---------------------------------------------------------------- 1. 客户关怀补归属列
ALTER TABLE fe_crm_customer_care
    ADD COLUMN IF NOT EXISTS owner_id bigint,
    ADD COLUMN IF NOT EXISTS dept_id  bigint;

COMMENT ON COLUMN fe_crm_customer_care.owner_id IS '归属人：冗余自关联客户的 owner_id，公海客户为空';
COMMENT ON COLUMN fe_crm_customer_care.dept_id IS '归属部门：冗余自关联客户的 dept_id，供「下属的」口径按部门收敛';

-- 回填：只对还没归属的行按客户补齐，重跑为 no-op
UPDATE fe_crm_customer_care care
   SET owner_id = cu.owner_id,
       dept_id  = cu.dept_id
  FROM fe_crm_customer cu
 WHERE cu.id = care.customer_id
   AND care.owner_id IS NULL
   AND care.dept_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_crm_care_owner ON fe_crm_customer_care (owner_id);
CREATE INDEX IF NOT EXISTS idx_crm_care_dept  ON fe_crm_customer_care (dept_id);

-- ---------------------------------------------------------------- 2. 业务编号唯一约束
-- 先确认没有重复（上面已核对，0 条）再建；普通索引由唯一索引接管，旧的不删也能用，
-- 但保留会让优化器在两个同列索引间摇摆，这里直接换成部分唯一索引。
DROP INDEX IF EXISTS idx_crm_customer_no;
CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_customer_no
    ON fe_crm_customer (customer_no) WHERE del_flag = '0';

DROP INDEX IF EXISTS idx_crm_product_no;
CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_product_no
    ON fe_crm_product (product_no) WHERE del_flag = '0';

-- ---------------------------------------------------------------- 3. 删重复索引
DROP INDEX IF EXISTS idx_fe_crm_customer_last_followup_time;
