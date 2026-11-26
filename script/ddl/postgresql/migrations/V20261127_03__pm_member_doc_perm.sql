-- 20261127-chenweihua: 成员角色补 doc:add 权限点。
-- 为什么：B9 文档写操作（登记/新版本/改名/验收/删除）判 doc:add，目录管理判 doc:manage；
-- 种子 member 角色只有 doc:view，成员无法上传文档——产品预期成员可上传，故补点。
-- 幂等：仅处理含 doc:view 且不含 doc:add 的配置行；config_json 是 text，用字符串替换。
BEGIN;

UPDATE pm_project_type
SET config_json = replace(config_json, '"doc:view"', '"doc:view","doc:add"'),
    update_time = CURRENT_TIMESTAMP
WHERE config_json LIKE '%"doc:view"%'
  AND config_json NOT LIKE '%"doc:add"%';

UPDATE pm_project
SET config_json = replace(config_json, '"doc:view"', '"doc:view","doc:add"'),
    update_time = CURRENT_TIMESTAMP
WHERE config_json LIKE '%"doc:view"%'
  AND config_json NOT LIKE '%"doc:add"%';

COMMIT;