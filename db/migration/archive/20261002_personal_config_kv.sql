-- ============================================================
-- 20261002_personal_config_kv.sql
-- 个人设置-系统配置 KV 存储表（整改 /svc/basic 假成功问题）
-- 2026-10-02 chenweihua
--
-- 实际执行由 Flyway 加载，见
--   script/ddl/postgresql/migrations/V20261002__personal_config_kv.sql
-- （本文件为版本化源文件副本，内容与 V20261002 保持一致）
--
-- 背景：PersonalSettingConfigController 原先 8 个接口（getSystemConfig/
-- saveBasicsConfig/getAppLogo/saveAppLogo/getRegisterSettings/
-- saveRegisterSettings/getAllVersion/addVersion）均为 TODO 空实现，
-- 保存"成功"但实际不落库，造成前端"假成功"。本次新增统一 KV 表，
-- 以 config_key 唯一键承载各配置 JSON，保存真实写库、读取真实回源。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_personal_config (
    id           BIGINT        PRIMARY KEY,
    config_key   VARCHAR(100)  NOT NULL,
    config_value TEXT          NOT NULL,
    description  VARCHAR(255),
    create_by    VARCHAR(64),
    create_time  TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag     CHAR(1)       NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  sys_personal_config IS '个人设置-系统配置 KV 存储（system_config/app_logo/register_settings/app_version/device_license）';
COMMENT ON COLUMN sys_personal_config.config_key   IS '配置键：system_config/app_logo/register_settings/app_version/device_license';
COMMENT ON COLUMN sys_personal_config.config_value IS '配置值 JSON 文本';

CREATE UNIQUE INDEX IF NOT EXISTS uk_sys_personal_config_key ON sys_personal_config (config_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_sys_personal_config_del ON sys_personal_config (del_flag);