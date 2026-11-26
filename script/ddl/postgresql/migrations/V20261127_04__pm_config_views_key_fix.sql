-- 20261127-chenweihua: 种子配置 views.default 键名修正为 defaultView。
-- 为什么：PmConfigModel.Views 字段是 defaultView，Jackson 严格模式拒收未知字段 default，
-- 会导致项目配置解析整体失败。仅替换 views 对象内的键名，幂等。
BEGIN;

UPDATE pm_project_type
SET config_json = replace(config_json, '"views":{"default":', '"views":{"defaultView":'),
    update_time = CURRENT_TIMESTAMP
WHERE config_json LIKE '%"views":{"default":%';

UPDATE pm_project
SET config_json = replace(config_json, '"views":{"default":', '"views":{"defaultView":'),
    update_time = CURRENT_TIMESTAMP
WHERE config_json LIKE '%"views":{"default":%';

COMMIT;