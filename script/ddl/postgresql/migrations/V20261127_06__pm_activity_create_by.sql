-- 20261127-chenweihua: pm_activity 补 create_by 列（实体含 createBy，建表漏给）。
BEGIN;
ALTER TABLE pm_activity ADD COLUMN IF NOT EXISTS create_by varchar(64);
COMMIT;