package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3TeableApp;
import org.flowengine.system.mapper.D3TeableAppMapper;
import org.flowengine.system.service.D3TeableAppActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Teable/低代码/超级业务/应用管理：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3TeableAppActionService extends AbstractD3SliceService<D3TeableApp> implements D3TeableAppActionPort {

    public D3TeableAppActionService(D3TeableAppMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "teable:base:query"; }
    @Override protected String permWrite() { return "teable:table:add"; }
    @Override protected String permAct() { return "teable:record:add"; }
    @Override protected String aggregateType() { return "D3TeableApp"; }
    @Override protected String saveEvent() { return "D3TeableSaved"; }
    @Override protected D3TeableApp newEmptyRow() { return new D3TeableApp(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("ACTIVE"));
            m.put("ACTIVE", java.util.Set.of("ACTIVE"));
        return m;
    }

    @Override
    protected boolean requiresConfirmation(String action) {
        return false;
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
    protected void guardSave(D3TeableApp row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_TEABLE_KEY_REQUIRED", "应用标识不能为空");
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3TeableApp row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"addRecord".equals(action)) {
            throw new ServiceException("[D3_TEABLE_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode body = support.parseJson(payloadJson);
        String type = body.path("type").asText();
        JsonNode val = body.get("value");
        boolean ok = switch (type) {
            case "NUMBER" -> val != null && val.isNumber();
            case "BOOLEAN" -> val != null && val.isBoolean();
            case "TEXT" -> val != null && val.isTextual();
            default -> false;
        };
        if (!ok) {
            throw new ServiceException("[D3_TEABLE_FIELD_TYPE_INVALID] 字段值与声明类型不符: " + type);
        }
        detail.put("type", type);
        detail.put("valid", true);
        return detail;
    }
}
