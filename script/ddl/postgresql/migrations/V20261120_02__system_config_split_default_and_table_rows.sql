-- =============================================================================
-- V20261120_02 : 系统设置八模块「全局默认配置」与「表格配置」分行存储
--
-- 背景：设置页「当前默认XX设置」表单与「XX配置」表格原先读写同一张表甚至同一行
--（save-or-update 按 effective_user=当前用户 盲选行），两份数据互相覆盖。
-- 现改为：
--   * 全局默认行：is_default=1，每模块至多一行，三 scope 强制空、enabled=1，
--     由 save-or-update（管理员门禁）upsert、get-current 读取；
--   * 表格配置行：is_default=0，按用户/部门/角色生效，page/get-matched 只查这类行；
--   * 生效值 = 全局默认 + 匹配当前用户的启用表格行逐字段合并（表格优先，客户端合并）。
--
-- 本迁移做两件事（幂等）：
--   1. 八张配置表补 is_default 列（实体早已映射该列，个别环境可能缺列）；
--   2. 存量行 is_default NULL → 0：历史「个人实时保存行」保留为按用户生效的表格行，
--      用户体验经「表格优先合并」延续；历史全局行保留为三 scope 全空的表格行。
--      不自动生成默认行：无默认行时客户端回退内置默认值，管理员首次保存默认表单时 insert。
-- =============================================================================

ALTER TABLE system_basic_config             ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_theme_config             ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_tabbar_config            ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_contextmenu_config       ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_float_config             ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_blacklist_whitelist_config ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_access_monitoring_config ADD COLUMN IF NOT EXISTS is_default smallint;
ALTER TABLE system_watermark_config         ADD COLUMN IF NOT EXISTS is_default smallint;

UPDATE system_basic_config               SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_theme_config               SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_tabbar_config              SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_contextmenu_config         SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_float_config               SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_blacklist_whitelist_config SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_access_monitoring_config   SET is_default = 0 WHERE is_default IS NULL;
UPDATE system_watermark_config           SET is_default = 0 WHERE is_default IS NULL;

COMMENT ON COLUMN system_basic_config.is_default               IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_theme_config.is_default               IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_tabbar_config.is_default              IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_contextmenu_config.is_default         IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_float_config.is_default               IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_blacklist_whitelist_config.is_default IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_access_monitoring_config.is_default   IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN system_watermark_config.is_default           IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';

-- =============================================================================
-- 回滚（仅在确认不再需要分行语义时执行；默认行会混回表格查询，需先人工处理 is_default=1 行）：
--   UPDATE system_basic_config SET is_default = NULL;  -- 其余七表同理
-- =============================================================================