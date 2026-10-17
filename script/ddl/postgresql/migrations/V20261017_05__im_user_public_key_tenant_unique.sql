-- =====================================================================
-- 20261017-chenweihua：公钥唯一约束纳入租户维度
--
-- 背景（IM 模块审计 P1-5）：
--   端到端加密公钥原先被写进 im_sync_record 的 device_id 列，已迁到
--   im_user_public_key 专表。但该表的唯一约束 uk_im_upk_user_id 只约束
--   user_id，不含 tenant_id——多租户下 A 租户与 B 租户若存在相同 user_id，
--   两人会互相覆盖对方的公钥，且因为是唯一约束还会直接撞 duplicate key。
--
--   参照 im_message 等其他表的租户隔离惯例，唯一键应为 (tenant_id, business_key)。
--
-- 现状：该表 0 行，放宽约束不存在数据冲突风险。
-- 脚本可重复执行。
-- =====================================================================

-- 旧约束只含 user_id，必须先去掉才能建立复合唯一约束。
-- PostgreSQL 不支持 ADD CONSTRAINT IF NOT EXISTS，只能用 DO 块判存在性，
-- 保证脚本可重复执行（Flyway 与手工补跑都可能跑第二遍）。
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'uk_im_upk_user_id'
          AND conrelid = 'im_user_public_key'::regclass
    ) THEN
        ALTER TABLE im_user_public_key DROP CONSTRAINT uk_im_upk_user_id;
    END IF;
END $$;

-- 复合唯一：同一租户内 user_id 唯一，跨租户互不影响
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'uk_im_upk_tenant_user'
          AND conrelid = 'im_user_public_key'::regclass
    ) THEN
        ALTER TABLE im_user_public_key
            ADD CONSTRAINT uk_im_upk_tenant_user UNIQUE (tenant_id, user_id);
    END IF;
END $$;

-- 原有 idx_im_upk_user_id 单列索引保留：按 user_id 跨租户查询仍会用到它，
-- 且复合唯一约束无法为「不带 tenant_id 前缀」的查询提供有序索引。
