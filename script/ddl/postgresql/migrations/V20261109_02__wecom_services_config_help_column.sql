-- ============================================================================
-- 20261109-chenweihua 企业微信服务页配置：帮助中心栏目
--
-- 依赖：V20261109_01__wecom_services_config.sql
-- 被依赖：org.flowengine.system.domain.WecomServicesConfig
-- 约束：01 已在本地库/其它环境应用过，Flyway 已应用迁移不可修改，故用增量脚本加列；
--       ADD COLUMN IF NOT EXISTS 保证手工重跑或跨环境补跑幂等。
-- 口径：与 info_column_id 同源（sys_app_classify.id，businessType=info），
--       但两块卡片各自绑定，便于「即将上线功能」与「帮助中心」展示不同栏目。
-- ============================================================================

ALTER TABLE public.sys_wecom_services_config
    ADD COLUMN IF NOT EXISTS help_column_id character varying(32) NOT NULL DEFAULT ''::character varying;

COMMENT ON COLUMN public.sys_wecom_services_config.help_column_id IS '帮助中心绑定信息栏目 ID（sys_app_classify.id，业务类型=info），空串=未配置';
