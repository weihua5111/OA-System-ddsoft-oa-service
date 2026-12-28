-- 20261227-chenweihua STUDIO-AI-07：视觉模型登记（fe_ai_model + sys_model_endpoint.capabilities 含 vision）
-- 幂等：均以 NOT EXISTS 条件插入，可重复执行；不改动既有 chat 端点与既有默认模型配置。
--
-- 1) fe_ai_model 登记 qwen3.8-flash 的 CHAT 行（VISION 备选；与 deepseek-v4.1-flash-1214 同一百炼 Token Plan 兼容端点）。
--    provider_id 优先取 fe_ai_provider.code='dashscope'，否则回落到默认 deepseek 模型所属 provider。
INSERT INTO fe_ai_model (id, provider_id, model_key, display_name, model_type, context_length, max_output,
                         input_price, output_price, is_default, status, sort, remark, tenant_id, del_flag,
                         revision, create_by, create_time)
SELECT 1297900000000000001::bigint,
       COALESCE(
           (SELECT p.id FROM fe_ai_provider p
             WHERE p.tenant_id = '000000' AND p.code = 'dashscope' AND p.del_flag = '0'
             ORDER BY p.id LIMIT 1),
           (SELECT m.provider_id FROM fe_ai_model m
             WHERE m.tenant_id = '000000' AND m.model_key = 'deepseek-v4.1-flash-1214' AND m.del_flag = '0'
             ORDER BY m.id LIMIT 1)
       ),
       'qwen3.8-flash', 'qwen3.8-flash', 'CHAT', 131072, 4096,
       0, 0, '0', '0', 10,
       'STUDIO-AI-07 VISION 备选模型登记（与 deepseek-v4.1-flash-1214 同一端点）', '000000', '0',
       0, 1, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM fe_ai_model m
    WHERE m.tenant_id = '000000' AND m.model_key = 'qwen3.8-flash' AND m.del_flag = '0'
)
AND COALESCE(
    (SELECT p.id FROM fe_ai_provider p
      WHERE p.tenant_id = '000000' AND p.code = 'dashscope' AND p.del_flag = '0'
      ORDER BY p.id LIMIT 1),
    (SELECT m.provider_id FROM fe_ai_model m
      WHERE m.tenant_id = '000000' AND m.model_key = 'deepseek-v4.1-flash-1214' AND m.del_flag = '0'
      ORDER BY m.id LIMIT 1)
) IS NOT NULL;

-- 2) 视觉端点登记：capabilities = ['vision']（与 chat 端点隔离，不影响既有 chat 路由），
--    路由按 ModelGatewayActionService.candidates() 的 parseList(capabilities).contains('vision') 精确匹配。
--    主选 deepseek-v4.1-flash-1214（priority 200）：仅当 sys_eval_run 存在该模型的 MODEL 评测门禁
--    PASSED 且 gate_passed=true 的记录时才落 ACTIVE，否则落 GRAY（不绕过门禁）。
--    备选 qwen3.8-flash（priority 100）：同样按门禁结果落 ACTIVE/GRAY；当前库无 qwen 的 MODEL
--    评测 PASSED run，故实际落 GRAY（待激活）。
--    激活步骤（备选 qwen）：
--      a. 在 EvalOps 为 targetType=MODEL, targetVersion='qwen3.8-flash' 执行评测套件并生成
--         status='PASSED' 且 gate_passed=true 的 sys_eval_run 记录；
--      b. 调 /model-gateway/endpoints（registerEndpoint，status=ACTIVE）复验门禁后更新，
--         或人工执行：UPDATE sys_model_endpoint SET status='ACTIVE'
--         WHERE tenant_id='000000' AND code='vision-backup-qwen3.8-flash';
--      c. 验证 GET /model-gateway/route capability=vision 返回主选在前、备选在后。
--    apiKeyRef 仅允许 env://WORKAI_AI_API_KEY 或 secret://，禁止明文。
INSERT INTO sys_model_endpoint (tenant_id, code, provider, model, capabilities, priority, weight, status,
                                api_key_ref, base_url, data_region, quota_tokens, cost_per_1k, created_at)
SELECT '000000', 'vision-primary-deepseek-v4.1-flash-1214', 'aliyun-dashscope', 'deepseek-v4.1-flash-1214',
       '["vision"]', 200, 100,
       CASE WHEN EXISTS (
           SELECT 1 FROM sys_eval_run r
           WHERE r.tenant_id = '000000' AND r.target_type = 'MODEL'
             AND r.target_version = 'deepseek-v4.1-flash-1214'
             AND r.status = 'PASSED' AND r.gate_passed = true
       ) THEN 'ACTIVE' ELSE 'GRAY' END,
       'env://WORKAI_AI_API_KEY',
       'https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1',
       'CN', 200000, 0.01, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM sys_model_endpoint e
    WHERE e.tenant_id = '000000' AND e.code = 'vision-primary-deepseek-v4.1-flash-1214'
);

INSERT INTO sys_model_endpoint (tenant_id, code, provider, model, capabilities, priority, weight, status,
                                api_key_ref, base_url, data_region, quota_tokens, cost_per_1k, created_at)
SELECT '000000', 'vision-backup-qwen3.8-flash', 'aliyun-dashscope', 'qwen3.8-flash',
       '["vision"]', 100, 100,
       CASE WHEN EXISTS (
           SELECT 1 FROM sys_eval_run r
           WHERE r.tenant_id = '000000' AND r.target_type = 'MODEL'
             AND r.target_version = 'qwen3.8-flash'
             AND r.status = 'PASSED' AND r.gate_passed = true
       ) THEN 'ACTIVE' ELSE 'GRAY' END,
       'env://WORKAI_AI_API_KEY',
       'https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1',
       'CN', 200000, 0.01, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM sys_model_endpoint e
    WHERE e.tenant_id = '000000' AND e.code = 'vision-backup-qwen3.8-flash'
);
