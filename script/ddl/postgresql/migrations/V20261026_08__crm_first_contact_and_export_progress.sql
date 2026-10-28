-- =============================================================================
-- CMR 模块 · 迁移 08：客户首联系人字段 + 导出任务进度列
-- 20261026-chenweihua
--
-- 背景：
--   1) 原型客户列表的默认列里有「首联系人」与「手机号码」，母版列设置面板里写的是
--      「(首联系人手机号)」—— 手机号取的是**首联系人的手机**，不是客户自己的字段。
--      fe_crm_contact 没有「首/次要联系人」的标记，fe_crm_customer 也没有首联系人列，
--      这两列在库里无处可取，前端只能画一列空的。
--   2) 全量导出按原型是异步任务（「导出处理中」面板 + 进度 + 下载导出文件），
--      fe_crm_export_record 少一个进度列，前端只能假装 0% 或 100%。
--
-- 处理方式：
--   只增不改 —— 两处都是加列 + 回填，不动任何已有行的原有字段值。
--   首联系人回填取每个客户**最早创建**的那个联系人（与「首个联系人」的语义一致），
--   客户没有联系人的保持空值，不臆造。
--
-- 幂等：ADD COLUMN IF NOT EXISTS + UPDATE，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 客户表补首联系人
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_customer ADD COLUMN IF NOT EXISTS first_contact_name varchar(64);
ALTER TABLE fe_crm_customer ADD COLUMN IF NOT EXISTS first_contact_phone varchar(32);

COMMENT ON COLUMN fe_crm_customer.first_contact_name IS '首联系人姓名（取最早创建的联系人）';
COMMENT ON COLUMN fe_crm_customer.first_contact_phone IS '首联系人手机号（原型列表「手机号码」列即取此值）';

-- 回填：每个客户取最早创建的联系人
UPDATE fe_crm_customer c
SET first_contact_name = t.contact_name,
    first_contact_phone = t.phone
FROM (
  SELECT DISTINCT ON (customer_id) customer_id, contact_name, phone
  FROM fe_crm_contact
  WHERE del_flag = '0'
  ORDER BY customer_id, create_time, id
) t
WHERE c.id = t.customer_id
  AND (c.first_contact_name IS NULL OR c.first_contact_phone IS NULL);

-- -----------------------------------------------------------------------------
-- 2) 导出记录补进度
-- -----------------------------------------------------------------------------
ALTER TABLE fe_crm_export_record ADD COLUMN IF NOT EXISTS progress integer NOT NULL DEFAULT 0;

COMMENT ON COLUMN fe_crm_export_record.progress IS '导出进度 0-100（processing 期间递增，success 为 100）';
COMMENT ON COLUMN fe_crm_export_record.status IS 'processing 处理中 / success 成功 / failed 失败';
