-- Batch 4: Remaining functional tables (final batch)
-- 2026-10-09 chenweihua
-- 功能类表：sys_carousel, sys_carousel_image, sys_checkin_*, sys_user_contact*, sys_user_program_favorite
-- 日志/备份/演示类表不在此列（纳入租户 excludes，见 application.yml）

-- === Carousel (2) ===
ALTER TABLE sys_carousel ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_carousel_tenant_id ON sys_carousel(tenant_id);
COMMENT ON COLUMN sys_carousel.tenant_id IS '租户编号';

ALTER TABLE sys_carousel_image ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_carousel_image_tenant_id ON sys_carousel_image(tenant_id);
COMMENT ON COLUMN sys_carousel_image.tenant_id IS '租户编号';

-- === Checkin (3) ===
ALTER TABLE sys_checkin_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_tenant_id ON sys_checkin_config(tenant_id);
COMMENT ON COLUMN sys_checkin_config.tenant_id IS '租户编号';

ALTER TABLE sys_checkin_location ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_checkin_location_tenant_id ON sys_checkin_location(tenant_id);
COMMENT ON COLUMN sys_checkin_location.tenant_id IS '租户编号';

ALTER TABLE sys_checkin_shift ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_checkin_shift_tenant_id ON sys_checkin_shift(tenant_id);
COMMENT ON COLUMN sys_checkin_shift.tenant_id IS '租户编号';

-- === User Contact & Favorite (3) ===
ALTER TABLE sys_user_contact ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_contact_tenant_id ON sys_user_contact(tenant_id);
COMMENT ON COLUMN sys_user_contact.tenant_id IS '租户编号';

ALTER TABLE sys_user_contact_person ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_contact_person_tenant_id ON sys_user_contact_person(tenant_id);
COMMENT ON COLUMN sys_user_contact_person.tenant_id IS '租户编号';

ALTER TABLE sys_user_program_favorite ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_user_program_favorite_tenant_id ON sys_user_program_favorite(tenant_id);
COMMENT ON COLUMN sys_user_program_favorite.tenant_id IS '租户编号';