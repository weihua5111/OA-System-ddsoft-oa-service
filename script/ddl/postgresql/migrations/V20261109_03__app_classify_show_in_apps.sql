-- =============================================================================
-- 应用分类 · 迁移：新增「在应用页面显示」开关列
--
-- 背景：
--   /wecom/apps-standalone 的应用分类来自 GET /sys/appClassify/listForAppPage（sys_app_classify），
--   此前没有任何字段能控制某个分类是否出现在应用页面。现在由 /app-admin 应用分类表单
--   维护该开关，应用页面只展示开关打开的分类，分类不展示时其下应用也不展示。
--
-- 口径：
--   0 = 不显示（默认），1 = 显示。存量 76 条分类一律默认关闭，避免升级后应用页面
--   突然多出大量分类；需要呈现的分类由管理员逐个开启。
--   列类型沿用本表 is_show / del_flag 的 CHAR(1) 风格，不引入布尔类型。
--
-- 注意：
--   不能复用 status 或 is_show 做过滤。status 默认值为 1 且现网存量多为 1
--   （见 V20261105_02 说明），is_show 另有「是否显示」的既有语义，混用会误伤。
-- =============================================================================

ALTER TABLE sys_app_classify ADD COLUMN IF NOT EXISTS show_in_apps CHAR(1) DEFAULT '0';

UPDATE sys_app_classify SET show_in_apps = '0' WHERE show_in_apps IS NULL;

COMMENT ON COLUMN sys_app_classify.show_in_apps IS '是否在应用页面显示：0-不显示（默认），1-显示';
