-- 内控审计 AI 智能体种子：audit_copilot（P0）
-- 1) 草稿配置 fe_ai_agent + 已发布版本快照 fe_ai_agent_version 各一条，幂等写入；
-- 2) 绑定 10 个只读工具 + 4 个写工具（写工具由能力执行器自动走审批）；
-- 3) 仅注入租户 000000（演示与默认租户），已存在同编码智能体时不覆盖。

DO $$
DECLARE
    v_tenant CONSTANT varchar(32) := '000000';
    v_agent_id CONSTANT bigint := 20270212001;
    v_version_id CONSTANT bigint := 20270212002;
    v_model_id bigint;
    v_prompt text;
    v_snapshot text;
BEGIN
    IF EXISTS (SELECT 1 FROM fe_ai_agent WHERE tenant_id = v_tenant AND code = 'audit_copilot' AND del_flag = '0') THEN
        RETURN;
    END IF;

    SELECT m.id INTO v_model_id
    FROM fe_ai_model m
    JOIN fe_ai_provider p ON p.id = m.provider_id AND p.tenant_id = m.tenant_id AND p.del_flag = '0'
    WHERE m.tenant_id = v_tenant AND m.del_flag = '0' AND m.status = '0' AND p.status = '0'
    ORDER BY CASE WHEN m.model_key LIKE 'deepseek%' THEN 0 ELSE 1 END, m.is_default DESC, m.id DESC
    LIMIT 1;

    v_prompt := '你是 DDSOFT-OA 内控审计 Copilot（audit_copilot），服务于企业内控、审计、风控与合规团队。'
        || '你精通 COSO 2013 内部控制框架、《企业内部控制基本规范》及配套指引、ISO 31000 风险管理与 IIA 审计准则。'
        || E'\n回答要求：\n'
        || '1. 先给结论，再给依据与下一步行动；结构清晰、语言专业简洁。\n'
        || '2. 涉及企业内控数据（风险、控制、RCM、控制测试、CSA、缺陷、SoD 冲突、驾驶舱指标）时，必须先调用已授权的内控审计工具查询真实数据，禁止编造数据或编码。\n'
        || '3. 指标口径与内控审计驾驶舱保持一致；引用数据时注明来源工具与统计口径。\n'
        || '4. 写操作工具（audit.risk.assess、audit.risk.status.change、audit.deficiency.action.verify、audit.deficiency.close）会生成审批单并由审批通过后以申请人身份执行一次。未获审批结果前，只能告知“已提交审批（单号 xxx）”，不得声称已执行成功。\n'
        || '5. 当前页面上下文 pageContext 含路由、页面标题与 actualData（后台实时数据快照）时，优先结合当前页面数据分析；演示模式数据不可表述为后台真实数据。\n'
        || '6. 数据缺失、无权限或工具返回错误时如实说明原因与建议操作，不猜测、不补造。';

    v_snapshot := json_build_object(
        'id', v_agent_id,
        'code', 'audit_copilot',
        'name', '内控审计 Copilot',
        'avatar', '🛡️',
        'description', '面向内控、审计与风控团队的内控审计智能助手：查驾驶舱与风险/控制/RCM/测试/CSA/缺陷/SoD 数据，解读当前页面，生成风险评估、状态流转、整改验证与缺陷关闭审批。',
        'category', '内控审计',
        'welcome', '你好，我是内控审计 Copilot。可以帮你查驾驶舱指标、风险清单、RCM 覆盖率、控制测试与缺陷整改进展，也可以基于当前页面数据做解读；需要评估风险或验证整改时会先提交审批。',
        'suggestions', json_build_array(
            '解读我当前页面的数据并给出风险提示',
            '目前重大及高风险有多少？列出高风险清单',
            '最新已发布 RCM 控制矩阵覆盖率是多少？',
            '有哪些超期未整改缺陷？',
            '评估风险 R-001 的剩余风险等级'
        ),
        'systemPrompt', v_prompt,
        'modelId', v_model_id,
        'temperature', 0.30,
        'maxTokens', 2048,
        'toolCodes', json_build_array(
            'audit.dashboard.overview',
            'audit.risk.query',
            'audit.risk.detail',
            'audit.risk.heatmap',
            'audit.control.query',
            'audit.rcm.coverage',
            'audit.test.query',
            'audit.csa.query',
            'audit.deficiency.query',
            'audit.sod.conflict.query',
            'audit.risk.assess',
            'audit.risk.status.change',
            'audit.deficiency.action.verify',
            'audit.deficiency.close'
        ),
        'knowledgeIds', json_build_array(),
        'workflowId', null,
        'skillIds', json_build_array(),
        'scopeType', 'ALL',
        'scopeIds', json_build_array(),
        'outputSafety', true,
        'status', 'DRAFT',
        'publishedVersionId', null,
        'publishedVersion', 0,
        'sort', 10
    )::text;

    INSERT INTO fe_ai_agent (id, code, name, avatar, description, category, welcome, suggestions, system_prompt,
                             model_id, temperature, max_tokens, tool_codes, knowledge_ids, workflow_id, skill_ids,
                             scope_type, scope_ids, status, published_version_id, published_version, sort,
                             tenant_id, del_flag, revision, create_by, create_time, update_by, update_time)
    VALUES (v_agent_id, 'audit_copilot', '内控审计 Copilot', '🛡️',
            '面向内控、审计与风控团队的内控审计智能助手：查驾驶舱与风险/控制/RCM/测试/CSA/缺陷/SoD 数据，解读当前页面，生成风险评估、状态流转、整改验证与缺陷关闭审批。',
            '内控审计',
            '你好，我是内控审计 Copilot。可以帮你查驾驶舱指标、风险清单、RCM 覆盖率、控制测试与缺陷整改进展，也可以基于当前页面数据做解读；需要评估风险或验证整改时会先提交审批。',
            '["解读我当前页面的数据并给出风险提示","目前重大及高风险有多少？列出高风险清单","最新已发布 RCM 控制矩阵覆盖率是多少？","有哪些超期未整改缺陷？","评估风险 R-001 的剩余风险等级"]',
            v_prompt, v_model_id, 0.30, 2048,
            '["audit.dashboard.overview","audit.risk.query","audit.risk.detail","audit.risk.heatmap","audit.control.query","audit.rcm.coverage","audit.test.query","audit.csa.query","audit.deficiency.query","audit.sod.conflict.query","audit.risk.assess","audit.risk.status.change","audit.deficiency.action.verify","audit.deficiency.close"]',
            '[]', NULL, '[]', 'ALL', '[]', 'PUBLISHED', v_version_id, 1, 10,
            v_tenant, '0', 1, 1, now(), 1, now())
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO fe_ai_agent_version (id, agent_id, version_no, snapshot_json, publish_note, tenant_id, create_by, create_time)
    VALUES (v_version_id, v_agent_id, 1, v_snapshot, 'P0 种子：10 个只读工具 + 4 个审批写工具', v_tenant, 1, now())
    ON CONFLICT (id) DO NOTHING;
END $$;