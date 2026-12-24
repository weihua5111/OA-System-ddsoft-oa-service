package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3QueryDefinition;
import org.flowengine.system.mapper.D3QueryDefinitionMapper;
import org.flowengine.system.service.D3QueryDefinitionActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 代码生成/数据查询/报表：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3QueryDefinitionActionService extends AbstractD3SliceService<D3QueryDefinition> implements D3QueryDefinitionActionPort {

    public D3QueryDefinitionActionService(D3QueryDefinitionMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "dataquery:manage:list"; }
    @Override protected String permWrite() { return "dataquery:manage:add"; }
    @Override protected String permAct() { return "database:sql:execute"; }
    @Override protected String aggregateType() { return "D3QueryDefinition"; }
    @Override protected String saveEvent() { return "D3QuerySaved"; }
    @Override protected D3QueryDefinition newEmptyRow() { return new D3QueryDefinition(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("ACTIVE"));
            m.put("ACTIVE", java.util.Set.of("ACTIVE"));
        return m;
    }

    @Override
    protected boolean requiresConfirmation(String action) {
        return java.util.Set.of("execute").contains(action);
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
    protected void guardSave(D3QueryDefinition row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_QUERY_KEY_REQUIRED", "查询标识不能为空");
        String sql = support.parseJson(payloadJson).path("sql").asText();
        security.assertReadOnlySelect(sql);
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3QueryDefinition row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"execute".equals(action)) {
            throw new ServiceException("[D3_QUERY_ACTION_INVALID] 不支持的动作: " + action);
        }
        row.setStatus("ACTIVE");
        detail.put("executed", true);
        return detail;
    }
}
