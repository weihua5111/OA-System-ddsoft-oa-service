-- ============================================================================
-- 20261110-chenweihua：OKR 关键结果 / 计划 附件
--
-- 背景：
--   产品要求「目标、关键结果、计划、任务」四级都能挂附件并在线预览。
--   目标已有 attach_json（V20261107_04），任务走协同任务域的 collab_task_attachment
--   （/oa/task/attachment 一整套接口已可用），只缺中间两层。
--
-- 设计取舍：
--   与目标同构——用 attach_json 文本列存 JSON 数组，不建附件表：
--   四级附件都是「只随本体读写、不按附件反查宿主」的场景，单列最简、不新增实体，
--   读路径也就多带一个字段，不需要 join。
--   JSON 结构统一 [{"ossId":"..","name":"文件名","url":"访问路径"}]，
--   ossId 便于复用 OSS 管理端的删除/预览能力，url 交给全站统一预览入口 openFilePreview。
-- ============================================================================

BEGIN;

ALTER TABLE fe_okr_key_result ADD COLUMN IF NOT EXISTS attach_json text;

COMMENT ON COLUMN fe_okr_key_result.attach_json IS '关键结果附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]';

ALTER TABLE fe_okr_plan ADD COLUMN IF NOT EXISTS attach_json text;

COMMENT ON COLUMN fe_okr_plan.attach_json IS '计划附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]';

COMMIT;
