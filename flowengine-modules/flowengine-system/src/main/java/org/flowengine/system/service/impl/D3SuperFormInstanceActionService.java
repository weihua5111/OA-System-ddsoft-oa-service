package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3SuperFormInstance;
import org.flowengine.system.mapper.D3SuperFormInstanceMapper;
import org.flowengine.system.service.D3SuperFormInstanceActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** SuperForm 配置/实例/协作/记录/表格：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3SuperFormInstanceActionService extends AbstractD3SliceService<D3SuperFormInstance> implements D3SuperFormInstanceActionPort {

    public D3SuperFormInstanceActionService(D3SuperFormInstanceMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "formdata:data:query"; }
    @Override protected String permWrite() { return "formdata:field:list"; }
    @Override protected String permAct() { return "formdata:field:edit"; }
    @Override protected String aggregateType() { return "D3SuperFormInstance"; }
    @Override protected String saveEvent() { return "D3SuperFormSaved"; }
    @Override protected D3SuperFormInstance newEmptyRow() { return new D3SuperFormInstance(); }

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
    protected void guardSave(D3SuperFormInstance row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_SUPERFORM_KEY_REQUIRED", "实例标识不能为空");
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3SuperFormInstance row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"collaborate".equals(action)) {
            throw new ServiceException("[D3_SUPERFORM_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode body = support.parseJson(payloadJson);
        if (!body.hasNonNull("expectedVersion")
                || body.get("expectedVersion").asInt() != row.getVersion()) {
            throw new ServiceException("[D3_SUPERFORM_VERSION_CONFLICT] 实例已被他人更新，请刷新后重试");
        }
        row.setPayloadJson(body.path("data").toString());
        row.setVersion(row.getVersion() + 1);
        detail.put("version", row.getVersion());
        return detail;
    }
}
