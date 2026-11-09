-- ============================================================================
-- 20261109-chenweihua 企业微信「服务」页后台配置表 sys_wecom_services_config
--
-- 依赖：无（全新表，不引用任何既有表的外键）
-- 被依赖：org.flowengine.system.domain.WecomServicesConfig
-- 约束：整份配置是单条文档型记录，由固定主键 config_key='wecom_services' 保证唯一
--
-- 为什么单独建表：既有 sys_service_page_config 承载 /wecom/edit 的政务大厅配置，
--   其编辑列表会加载全部记录并按大厅 schema 覆写 configJson；把服务页配置塞进去，
--   用户在旧编辑器点一次「编辑/保存」就会把本页三项配置清掉。
--
-- 为什么业务列全部 NOT NULL DEFAULT ''：MyBatis-Plus 默认字段策略是 NOT_NULL，
--   实体里为 null 的列会被 UPDATE 整列省略，导致「清空图片/清空富文本」静默失效；
--   应用层写入前统一把 null 归一为 ''，参与写入的列永远不为 null。
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.sys_wecom_services_config
(
    config_key      character varying(64)  NOT NULL,
    carousel_id     character varying(32)  NOT NULL DEFAULT ''::character varying,
    info_column_id  character varying(32)  NOT NULL DEFAULT ''::character varying,
    service_image   text                   NOT NULL DEFAULT ''::text,
    service_html    text                   NOT NULL DEFAULT ''::text,
    app_ids         text                   NOT NULL DEFAULT ''::text,
    create_time     timestamp without time zone,
    update_time     timestamp without time zone,
    CONSTRAINT pk_sys_wecom_services_config PRIMARY KEY (config_key)
);

COMMENT ON TABLE public.sys_wecom_services_config IS '企业微信服务页（/wecom/services）后台配置';
COMMENT ON COLUMN public.sys_wecom_services_config.carousel_id IS '绑定轮播 ID（sys_carousel.id），空串=未配置';
COMMENT ON COLUMN public.sys_wecom_services_config.info_column_id IS '绑定信息栏目 ID（sys_app_classify.id，业务类型=info），空串=未配置';
COMMENT ON COLUMN public.sys_wecom_services_config.service_image IS '服务支持图片资源路径（统一附件 fileHref）';
COMMENT ON COLUMN public.sys_wecom_services_config.service_html IS '服务支持富文本 HTML（落库前经白名单清洗）';
COMMENT ON COLUMN public.sys_wecom_services_config.app_ids IS '服务支持应用 ID 列表，逗号分隔，最多 4 个';
