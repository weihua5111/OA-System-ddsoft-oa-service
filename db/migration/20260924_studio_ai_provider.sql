-- 20260924
-- Studio AI 供应商配置迁移源文件。
-- 实际运行由 Flyway 加载 script/ddl/postgresql/migrations/V20260924__studio_ai_provider.sql。
-- 作者：chenweihua

CREATE TABLE IF NOT EXISTS public.studio_ai_provider (
    id                 bigint                      NOT NULL,
    tenant_id          character varying(32)       NOT NULL DEFAULT '000000',
    name               character varying(128)      NOT NULL,
    provider_type      character varying(32)       NOT NULL,
    base_url           character varying(512),
    model              character varying(128)      NOT NULL,
    api_key_cipher     text,
    enabled            character(1)                NOT NULL DEFAULT '0',
    timeout_seconds    integer                     NOT NULL DEFAULT 60,
    max_output_tokens  integer                     NOT NULL DEFAULT 4096,
    max_concurrent     integer                     NOT NULL DEFAULT 2,
    sort_no            integer                     NOT NULL DEFAULT 0,
    revision           integer                     NOT NULL DEFAULT 0,
    create_by          character varying(64),
    create_time        timestamp(6) without time zone,
    update_by          character varying(64),
    update_time        timestamp(6) without time zone,
    del_flag            character(1)                NOT NULL DEFAULT '0',
    CONSTRAINT pk_studio_ai_provider PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_ai_provider IS 'Studio AI 供应商配置（密钥仅存密文）';
COMMENT ON COLUMN public.studio_ai_provider.provider_type IS 'OPENAI_COMPATIBLE | ANTHROPIC';
COMMENT ON COLUMN public.studio_ai_provider.api_key_cipher IS 'API Key AES 密文；对外永不回显明文';
COMMENT ON COLUMN public.studio_ai_provider.enabled IS '1 启用 0 停用';

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_ai_provider_tenant_name
    ON public.studio_ai_provider (tenant_id, name)
    WHERE del_flag = '0';

CREATE INDEX IF NOT EXISTS idx_studio_ai_provider_tenant_enabled
    ON public.studio_ai_provider (tenant_id, enabled, del_flag, sort_no);
