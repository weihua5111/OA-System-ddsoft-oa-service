-- Batch 3: Medium-frequency auxiliary & business support tables
-- 2026-10-09 chenweihua
-- Scope: portal, desktop, OA, personal, design, contract, app, business tables

-- === Portal & Desktop (12) ===
ALTER TABLE sys_desktop_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_desktop_config_tenant_id ON sys_desktop_config(tenant_id);
COMMENT ON COLUMN sys_desktop_config.tenant_id IS '租户编号';

ALTER TABLE sys_desktop_menu ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_desktop_menu_tenant_id ON sys_desktop_menu(tenant_id);
COMMENT ON COLUMN sys_desktop_menu.tenant_id IS '租户编号';

ALTER TABLE sys_desktop_toolbar ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_desktop_toolbar_tenant_id ON sys_desktop_toolbar(tenant_id);
COMMENT ON COLUMN sys_desktop_toolbar.tenant_id IS '租户编号';

ALTER TABLE sys_index_setting ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_index_setting_tenant_id ON sys_index_setting(tenant_id);
COMMENT ON COLUMN sys_index_setting.tenant_id IS '租户编号';

ALTER TABLE sys_portal_announcement ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_announcement_tenant_id ON sys_portal_announcement(tenant_id);
COMMENT ON COLUMN sys_portal_announcement.tenant_id IS '租户编号';

ALTER TABLE sys_portal_icon ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_icon_tenant_id ON sys_portal_icon(tenant_id);
COMMENT ON COLUMN sys_portal_icon.tenant_id IS '租户编号';

ALTER TABLE sys_portal_icon_collection ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_icon_collection_tenant_id ON sys_portal_icon_collection(tenant_id);
COMMENT ON COLUMN sys_portal_icon_collection.tenant_id IS '租户编号';

ALTER TABLE sys_portal_login_function ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_login_function_tenant_id ON sys_portal_login_function(tenant_id);
COMMENT ON COLUMN sys_portal_login_function.tenant_id IS '租户编号';

ALTER TABLE sys_portal_login_style ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_login_style_tenant_id ON sys_portal_login_style(tenant_id);
COMMENT ON COLUMN sys_portal_login_style.tenant_id IS '租户编号';

ALTER TABLE sys_portal_panel ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_panel_tenant_id ON sys_portal_panel(tenant_id);
COMMENT ON COLUMN sys_portal_panel.tenant_id IS '租户编号';

ALTER TABLE sys_portal_panel_usage ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_panel_usage_tenant_id ON sys_portal_panel_usage(tenant_id);
COMMENT ON COLUMN sys_portal_panel_usage.tenant_id IS '租户编号';

ALTER TABLE sys_portal_theme_option ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_theme_option_tenant_id ON sys_portal_theme_option(tenant_id);
COMMENT ON COLUMN sys_portal_theme_option.tenant_id IS '租户编号';

ALTER TABLE sys_portal_user_layout ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_portal_user_layout_tenant_id ON sys_portal_user_layout(tenant_id);
COMMENT ON COLUMN sys_portal_user_layout.tenant_id IS '租户编号';

-- === Theme & Personal (6) ===
ALTER TABLE sys_theme_assignment ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_theme_assignment_tenant_id ON sys_theme_assignment(tenant_id);
COMMENT ON COLUMN sys_theme_assignment.tenant_id IS '租户编号';

ALTER TABLE sys_theme_option ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_theme_option_tenant_id ON sys_theme_option(tenant_id);
COMMENT ON COLUMN sys_theme_option.tenant_id IS '租户编号';

ALTER TABLE sys_personal_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_personal_config_tenant_id ON sys_personal_config(tenant_id);
COMMENT ON COLUMN sys_personal_config.tenant_id IS '租户编号';

ALTER TABLE sys_personal_information ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_personal_information_tenant_id ON sys_personal_information(tenant_id);
COMMENT ON COLUMN sys_personal_information.tenant_id IS '租户编号';

ALTER TABLE sys_oa_menu ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_oa_menu_tenant_id ON sys_oa_menu(tenant_id);
COMMENT ON COLUMN sys_oa_menu.tenant_id IS '租户编号';

ALTER TABLE sys_oa_menu_type ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_oa_menu_type_tenant_id ON sys_oa_menu_type(tenant_id);
COMMENT ON COLUMN sys_oa_menu_type.tenant_id IS '租户编号';

-- === Design & Page (2) ===
ALTER TABLE sys_page_design ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_page_design_tenant_id ON sys_page_design(tenant_id);
COMMENT ON COLUMN sys_page_design.tenant_id IS '租户编号';

ALTER TABLE sys_oa_planning ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_oa_planning_tenant_id ON sys_oa_planning(tenant_id);
COMMENT ON COLUMN sys_oa_planning.tenant_id IS '租户编号';

-- === App & Business (7) ===
ALTER TABLE sys_app_icon ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_app_icon_tenant_id ON sys_app_icon(tenant_id);
COMMENT ON COLUMN sys_app_icon.tenant_id IS '租户编号';

ALTER TABLE sys_area ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_area_tenant_id ON sys_area(tenant_id);
COMMENT ON COLUMN sys_area.tenant_id IS '租户编号';

ALTER TABLE sys_business_entrance ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_business_entrance_tenant_id ON sys_business_entrance(tenant_id);
COMMENT ON COLUMN sys_business_entrance.tenant_id IS '租户编号';

ALTER TABLE sys_configuration ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_configuration_tenant_id ON sys_configuration(tenant_id);
COMMENT ON COLUMN sys_configuration.tenant_id IS '租户编号';

ALTER TABLE sys_context_menu ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_context_menu_tenant_id ON sys_context_menu(tenant_id);
COMMENT ON COLUMN sys_context_menu.tenant_id IS '租户编号';

ALTER TABLE sys_context_menu_item ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_context_menu_item_tenant_id ON sys_context_menu_item(tenant_id);
COMMENT ON COLUMN sys_context_menu_item.tenant_id IS '租户编号';

ALTER TABLE sys_custom_program ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_tenant_id ON sys_custom_program(tenant_id);
COMMENT ON COLUMN sys_custom_program.tenant_id IS '租户编号';

-- === Contract & CSS (6) ===
ALTER TABLE sys_contract_file ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_contract_file_tenant_id ON sys_contract_file(tenant_id);
COMMENT ON COLUMN sys_contract_file.tenant_id IS '租户编号';

ALTER TABLE sys_contract_info ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_contract_info_tenant_id ON sys_contract_info(tenant_id);
COMMENT ON COLUMN sys_contract_info.tenant_id IS '租户编号';

ALTER TABLE sys_contract_log ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_contract_log_tenant_id ON sys_contract_log(tenant_id);
COMMENT ON COLUMN sys_contract_log.tenant_id IS '租户编号';

ALTER TABLE sys_contract_member ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_contract_member_tenant_id ON sys_contract_member(tenant_id);
COMMENT ON COLUMN sys_contract_member.tenant_id IS '租户编号';

ALTER TABLE sys_contract_reminder ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_contract_reminder_tenant_id ON sys_contract_reminder(tenant_id);
COMMENT ON COLUMN sys_contract_reminder.tenant_id IS '租户编号';

ALTER TABLE sys_css_setting ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_css_setting_tenant_id ON sys_css_setting(tenant_id);
COMMENT ON COLUMN sys_css_setting.tenant_id IS '租户编号';

-- === Menu Type & Personnel (8) ===
ALTER TABLE sys_menu_menu_type ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_menu_menu_type_tenant_id ON sys_menu_menu_type(tenant_id);
COMMENT ON COLUMN sys_menu_menu_type.tenant_id IS '租户编号';

ALTER TABLE sys_menu_type ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_tenant_id ON sys_menu_type(tenant_id);
COMMENT ON COLUMN sys_menu_type.tenant_id IS '租户编号';

ALTER TABLE sys_menu_type_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_config_tenant_id ON sys_menu_type_config(tenant_id);
COMMENT ON COLUMN sys_menu_type_config.tenant_id IS '租户编号';

ALTER TABLE sys_menu_use_user ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_menu_use_user_tenant_id ON sys_menu_use_user(tenant_id);
COMMENT ON COLUMN sys_menu_use_user.tenant_id IS '租户编号';

ALTER TABLE sys_menu_verify_token ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_menu_verify_token_tenant_id ON sys_menu_verify_token(tenant_id);
COMMENT ON COLUMN sys_menu_verify_token.tenant_id IS '租户编号';

ALTER TABLE sys_dept_extend ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_dept_extend_tenant_id ON sys_dept_extend(tenant_id);
COMMENT ON COLUMN sys_dept_extend.tenant_id IS '租户编号';

ALTER TABLE sys_personnel ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_personnel_tenant_id ON sys_personnel(tenant_id);
COMMENT ON COLUMN sys_personnel.tenant_id IS '租户编号';

ALTER TABLE sys_personnel_pay_record ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_personnel_pay_record_tenant_id ON sys_personnel_pay_record(tenant_id);
COMMENT ON COLUMN sys_personnel_pay_record.tenant_id IS '租户编号';

-- === OSS & Party & Program (4) ===
ALTER TABLE sys_oss_access_url ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_oss_access_url_tenant_id ON sys_oss_access_url(tenant_id);
COMMENT ON COLUMN sys_oss_access_url.tenant_id IS '租户编号';

ALTER TABLE sys_party_member_log ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_party_member_log_tenant_id ON sys_party_member_log(tenant_id);
COMMENT ON COLUMN sys_party_member_log.tenant_id IS '租户编号';

ALTER TABLE sys_program_category ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_program_category_tenant_id ON sys_program_category(tenant_id);
COMMENT ON COLUMN sys_program_category.tenant_id IS '租户编号';

ALTER TABLE sys_websocket_config ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT '000000';
CREATE INDEX IF NOT EXISTS idx_sys_websocket_config_tenant_id ON sys_websocket_config(tenant_id);
COMMENT ON COLUMN sys_websocket_config.tenant_id IS '租户编号';
