package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3StudioAiGen;
import org.flowengine.system.mapper.D3StudioAiGenMapper;
import org.flowengine.system.service.D3StudioAiGenActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Studio AI 生成/编辑/发布/代码导出：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3StudioAiGenActionService extends AbstractD3SliceService<D3StudioAiGen> implements D3StudioAiGenActionPort {

    private static final java.util.regex.Pattern XSS = java.util.regex.Pattern.compile(
            "(?is)<\\s*script\\b|javascript\\s*:|\\son[a-z]+\\s*=");

    public D3StudioAiGenActionService(D3StudioAiGenMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "studio:template:list"; }
    @Override protected String permWrite() { return "studio:template:save"; }
    @Override protected String permAct() { return "ai:skill:publish"; }
    @Override protected String aggregateType() { return "D3StudioAiGen"; }
    @Override protected String saveEvent() { return "D3StudioAiGenerated"; }
    @Override protected D3StudioAiGen newEmptyRow() { return new D3StudioAiGen(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("APPLIED"));
            m.put("APPLIED", java.util.Set.of("APPLIED"));
        return m;
    }

    @Override
    protected boolean requiresConfirmation(String action) {
        return java.util.Set.of("apply").contains(action);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated) {
        return super.save(bizKey, payloadJson, requestKey, aiOriginated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> act(Long id, String action, String payloadJson) {
        return super.act(id, action, payloadJson);
    }

    /** 核心不变量：保存期校验（含 AI 草稿边界）。 */
    @Override
    protected void guardSave(D3StudioAiGen row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_STUDIO_AI_KEY_REQUIRED", "生成标识不能为空");
        security.assertNoUnsafeHtml(support.parseJson(payloadJson), "D3_STUDIO_AI_INJECTION_BLOCKED");
        if (!aiOriginated) {
            throw new ServiceException("[D3_STUDIO_AI_ORIGIN_REQUIRED] 该能力仅接受 AI 生成草案");
        }
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3StudioAiGen row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"apply".equals(action)) {
            throw new ServiceException("[D3_STUDIO_AI_ACTION_INVALID] 不支持的动作: " + action);
        }
        if (!"AI_DRAFT".equals(row.getOrigin())) {
            throw new ServiceException("[D3_STUDIO_AI_APPLY_FORBIDDEN] 仅 AI 草案可人工应用");
        }
        row.setStatus("APPLIED");
        detail.put("applied", true);
        return detail;
    }
}
