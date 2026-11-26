-- 20261127-chenweihua: 无 del_flag 三表补 update_by/update_time 列。
-- 为什么：实体生成器对 noDel 表仍含 updateBy/updateTime 字段（仓储增量更新会 SET），
-- 而建表生成器只给了 create_by/create_time，导致 column "update_by" does not exist。
-- 对齐实体与表结构；幂等（ADD COLUMN IF NOT EXISTS）。
BEGIN;

ALTER TABLE pm_calendar ADD COLUMN IF NOT EXISTS update_by varchar(64);
ALTER TABLE pm_calendar ADD COLUMN IF NOT EXISTS update_time timestamp;

ALTER TABLE pm_daily_snapshot ADD COLUMN IF NOT EXISTS update_by varchar(64);
ALTER TABLE pm_daily_snapshot ADD COLUMN IF NOT EXISTS update_time timestamp;

ALTER TABLE pm_recycle ADD COLUMN IF NOT EXISTS update_by varchar(64);
ALTER TABLE pm_recycle ADD COLUMN IF NOT EXISTS update_time timestamp;

COMMIT;