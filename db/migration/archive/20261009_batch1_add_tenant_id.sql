-- Batch 1: Add tenant_id to system_* tables missing the column
-- 2026-10-09 chenweihua
-- Triggered by: PlusTenantLineHandler now active after @Configuration fix
-- Tables currently throwing "字段 tenant_id 不存在" errors

-- 1. system_user_config
ALTER TABLE system_user_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_user_config_tenant_id ON system_user_config(tenant_id);

-- 2. system_basic_config
ALTER TABLE system_basic_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_basic_config_tenant_id ON system_basic_config(tenant_id);

-- 3. system_tabbar_config
ALTER TABLE system_tabbar_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_tabbar_config_tenant_id ON system_tabbar_config(tenant_id);

-- 4. system_theme_config
ALTER TABLE system_theme_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_theme_config_tenant_id ON system_theme_config(tenant_id);

-- 5. system_watermark_config
ALTER TABLE system_watermark_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_watermark_config_tenant_id ON system_watermark_config(tenant_id);

-- 6. system_blacklist_whitelist_config
ALTER TABLE system_blacklist_whitelist_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_blacklist_whitelist_config_tenant_id ON system_blacklist_whitelist_config(tenant_id);

-- 7. system_contextmenu_config
ALTER TABLE system_contextmenu_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_contextmenu_config_tenant_id ON system_contextmenu_config(tenant_id);

-- 8. system_float_config
ALTER TABLE system_float_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_float_config_tenant_id ON system_float_config(tenant_id);

-- 9. system_access_monitoring_config
ALTER TABLE system_access_monitoring_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_system_access_monitoring_config_tenant_id ON system_access_monitoring_config(tenant_id);

COMMENT ON COLUMN system_user_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_basic_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_tabbar_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_theme_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_watermark_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_blacklist_whitelist_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_contextmenu_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_float_config.tenant_id IS '租户编号';
COMMENT ON COLUMN system_access_monitoring_config.tenant_id IS '租户编号';
