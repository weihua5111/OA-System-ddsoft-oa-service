-- Batch 2: Core high-frequency tables missing tenant_id
-- 2026-10-09 chenweihua
-- Tables: sys_menu_extend, sys_role_extend, sys_user_degree, sys_user_extend, 
--         sys_user_extension, sys_user_job_info, sys_user_other_info

ALTER TABLE sys_menu_extend ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_menu_extend_tenant_id ON sys_menu_extend(tenant_id);
COMMENT ON COLUMN sys_menu_extend.tenant_id IS '租户编号';

ALTER TABLE sys_role_extend ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_role_extend_tenant_id ON sys_role_extend(tenant_id);
COMMENT ON COLUMN sys_role_extend.tenant_id IS '租户编号';

ALTER TABLE sys_user_degree ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_degree_tenant_id ON sys_user_degree(tenant_id);
COMMENT ON COLUMN sys_user_degree.tenant_id IS '租户编号';

ALTER TABLE sys_user_extend ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_extend_tenant_id ON sys_user_extend(tenant_id);
COMMENT ON COLUMN sys_user_extend.tenant_id IS '租户编号';

ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_tenant_id ON sys_user_extension(tenant_id);
COMMENT ON COLUMN sys_user_extension.tenant_id IS '租户编号';

ALTER TABLE sys_user_job_info ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_job_info_tenant_id ON sys_user_job_info(tenant_id);
COMMENT ON COLUMN sys_user_job_info.tenant_id IS '租户编号';

ALTER TABLE sys_user_other_info ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_other_info_tenant_id ON sys_user_other_info(tenant_id);
COMMENT ON COLUMN sys_user_other_info.tenant_id IS '租户编号';
