package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3WfAiOrchestration;
import org.flowengine.system.mapper.D3WfAiOrchestrationMapper;
import org.flowengine.system.service.D3WfAiOrchestrationActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 流程 AI 节点、自然语言编排与仿真：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3WfAiOrchestrationActionService extends AbstractD3SliceService<D3WfAiOrchestration> implements D3WfAiOrchestrationActionPort {

    public D3WfAiOrchestrationActionService(D3WfAiOrchestrationMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "ai:workflow:list"; }
    @Override protected String permWrite() { return "ai:workflow:add"; }
    @Override protected String permAct() { return "ai:workflow:publish"; }
    @Override protected String aggregateType() { return "D3WfAiOrchestration"; }
    @Override protected String saveEvent() { return "D3WfAiDrafted"; }
    @Override protected D3WfAiOrchestration newEmptyRow() { return new D3WfAiOrchestration(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("SIMULATED"));
            m.put("SIMULATED", java.util.Set.of("ACTIVE"));
        return m;
    }

    @Override
    protected String actEventName(String action) {
        if ("simulate".equals(action)) {
            return "D3WfAiSimulated";
        }
        if ("publish".equals(action)) {
            return "D3WfAiPublished";
        }
        return action;
    }

    @Override
    protected boolean requiresConfirmation(String action) {
        return java.util.Set.of("publish").contains(action);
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
    protected void guardSave(D3WfAiOrchestration row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_WF_AI_KEY_REQUIRED", "流程标识不能为空");
        JsonNode nodes = support.parseJson(payloadJson).path("nodes");
        if (!nodes.isArray() || nodes.isEmpty()) {
            throw new ServiceException("[D3_WF_AI_NODES_REQUIRED] 流程草案必须包含节点");
        }
        if (aiOriginated) {
            row.setOrigin("AI_DRAFT");
            row.setStatus("DRAFT");
        }
        // AI 草案与人工草案仅初始状态不同，发布门禁见 guardAct
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3WfAiOrchestration row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if ("simulate".equals(action)) {
            row.setStatus("SIMULATED");
            row.setSnapshotJson("{\"simulated\":true}");
            detail.put("simulated", true);
            return detail;
        }
        if ("publish".equals(action)) {
            if ("AI_DRAFT".equals(row.getOrigin())) {
                throw new ServiceException("[D3_AI_PUBLISH_FORBIDDEN] AI 草案需人工复核后发布");
            }
            if (!"SIMULATED".equals(row.getStatus())) {
                throw new ServiceException("[D3_AI_SIMULATION_REQUIRED] 发布前必须通过仿真");
            }
            row.setStatus("ACTIVE");
            detail.put("published", true);
            return detail;
        }
        throw new ServiceException("[D3_AI_ACTION_INVALID] 不支持的动作: " + action);
    }
}
