-- 20261227-chenweihua STUDIO-AI-07 回滚：移除本次新增的视觉端点与 qwen3.8-flash 模型登记。
-- 幂等：按固定 code / id 删除，重复执行无副作用；不触碰既有 chat 端点与默认模型。
DELETE FROM sys_model_endpoint
WHERE tenant_id = '000000'
  AND code IN ('vision-primary-deepseek-v4.1-flash-1214', 'vision-backup-qwen3.8-flash');

DELETE FROM fe_ai_model
WHERE tenant_id = '000000'
  AND id = 1297900000000000001::bigint
  AND model_key = 'qwen3.8-flash';
