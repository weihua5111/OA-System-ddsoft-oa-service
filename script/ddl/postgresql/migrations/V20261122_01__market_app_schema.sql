-- =============================================
-- 20261122-01 HHY 集市：应用市场表 market_app
-- 背景：flowengine-market-api 的 /hhy/app/* 接口（MarketAppController ->
--       MarketAppMapper -> MarketAppPO）自建仓起就没有随 Flyway 落库，
--       库里仅有 V20260402_market_gap.sql 覆盖的 market_notice / market_category /
--       market_contributor / market_forum_post / market_forum_reply / market_ranking，
--       因此 /hhy/app/list、/hhy/app/detail 报 relation "market_app" does not exist。
-- 列定义来源：MarketAppPO 全部字段 + MyBatis-Plus 租户拦截器要求的 tenant_id
--           （PlusTenantLineHandler 对未登记 excludes 的表自动追加 tenant_id = 默认租户）。
-- 幂等：全部 IF NOT EXISTS，可重复执行。
-- =============================================

CREATE TABLE IF NOT EXISTS market_app (
    id              VARCHAR(32) PRIMARY KEY,
    app_name        VARCHAR(200) NOT NULL,
    app_desc        TEXT,
    app_icon        VARCHAR(500),
    category_id     VARCHAR(32),
    app_url         VARCHAR(500),
    app_type        VARCHAR(20),
    version         VARCHAR(50),
    download_count  INTEGER NOT NULL DEFAULT 0,
    rating          INTEGER NOT NULL DEFAULT 0,
    status          VARCHAR(10) NOT NULL DEFAULT '1',
    create_user     VARCHAR(32),
    create_time     TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    del_flag        INTEGER NOT NULL DEFAULT 0,
    tenant_id       VARCHAR(20) NOT NULL DEFAULT '000000'
);

CREATE INDEX IF NOT EXISTS idx_market_app_tenant_id ON market_app (tenant_id);
CREATE INDEX IF NOT EXISTS idx_market_app_category_id ON market_app (category_id);

COMMENT ON TABLE market_app IS 'HHY 集市-应用市场应用表';
COMMENT ON COLUMN market_app.id IS '应用ID（雪花ID字符串）';
COMMENT ON COLUMN market_app.app_name IS '应用名称';
COMMENT ON COLUMN market_app.app_desc IS '应用描述';
COMMENT ON COLUMN market_app.status IS '状态：1-已发布，0-待审核，-1-已驳回';
COMMENT ON COLUMN market_app.del_flag IS '删除标记：0-存在，1-已删除';
COMMENT ON COLUMN market_app.tenant_id IS '租户ID';
