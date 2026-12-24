-- ============================================================================
-- D0-01-01 · 租户配额对象化与存量迁移（V20261231_01）
-- 约定：platform 级表不按租户过滤；tenant_id 与 sys_tenant.tenant_id 对齐；
-- 配额字段 -1 表示不限制；DDL 幂等；回滚见 docs/ai-native/d0-01-01-tenant-quota.md
-- ============================================================================

CREATE TABLE IF NOT EXISTS sys_tenant_quota (
  tenant_id             varchar(20) NOT NULL PRIMARY KEY,
  max_users             bigint      NOT NULL DEFAULT -1,
  max_storage_mb        bigint      NOT NULL DEFAULT -1,
  monthly_ai_tokens     bigint      NOT NULL DEFAULT -1,
  rate_limit_per_minute integer     NOT NULL DEFAULT 600,
  create_time           timestamptz NOT NULL DEFAULT NOW(),
  update_time           timestamptz NOT NULL DEFAULT NOW(),
  updated_by            bigint
);

COMMENT ON TABLE sys_tenant_quota IS '租户资源配额（平台级，tenant_id 与 sys_tenant.tenant_id 对应；-1 不限制）';
COMMENT ON COLUMN sys_tenant_quota.max_users IS '最大启用用户数，与 sys_tenant.account_count 保持同步';
COMMENT ON COLUMN sys_tenant_quota.max_storage_mb IS '最大存储空间 MB，-1 不限制';
COMMENT ON COLUMN sys_tenant_quota.monthly_ai_tokens IS '自然月 AI token 上限，-1 不限制';
COMMENT ON COLUMN sys_tenant_quota.rate_limit_per_minute IS '每租户每分钟请求配额';

-- 存量租户迁移：将历史 account_count 迁入统一配额表，幂等且不覆盖已存在配额
INSERT INTO sys_tenant_quota (tenant_id, max_users)
SELECT t.tenant_id, COALESCE(t.account_count, -1)
FROM sys_tenant t
WHERE t.del_flag = '0'
  AND t.tenant_id IS NOT NULL
  AND t.tenant_id <> ''
ON CONFLICT (tenant_id) DO NOTHING;

-- 反向约束：历史 account_count 有值而配额表缺失的租户补齐（重复执行无副作用）
UPDATE sys_tenant_quota q
SET max_users = COALESCE(t.account_count, q.max_users),
    update_time = NOW()
FROM sys_tenant t
WHERE t.tenant_id = q.tenant_id
  AND t.del_flag = '0'
  AND t.account_count IS NOT NULL
  AND q.max_users = -1
  AND t.account_count <> -1;