package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3FormDesign;
import org.flowengine.system.mapper.D3FormDesignMapper;
import org.flowengine.system.service.D3FormDesignActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 表单设计/应用/数据/字段生命周期：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3FormDesignActionService extends AbstractD3SliceService<D3FormDesign> implements D3FormDesignActionPort {

    public D3FormDesignActionService(D3FormDesignMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "oa:formTemplate:list"; }
    @Override protected String permWrite() { return "form:design:edit"; }
    @Override protected String permAct() { return "oa:formTemplate:publish"; }
    @Override protected String aggregateType() { return "D3FormDesign"; }
    @Override protected String saveEvent() { return "D3FormDrafted"; }
    @Override protected D3FormDesign newEmptyRow() { return new D3FormDesign(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("ACTIVE"));
            m.put("ACTIVE", java.util.Set.of("ACTIVE"));
        return m;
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
    protected void guardSave(D3FormDesign row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_FORM_KEY_REQUIRED", "表单标识不能为空");
        JsonNode fields = support.parseJson(payloadJson).path("fields");
        if (!fields.isArray() || fields.isEmpty()) {
            throw new ServiceException("[D3_FORM_SCHEMA_INVALID] 表单必须包含字段定义");
        }
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (JsonNode field : fields) {
            if (!field.hasNonNull("name") || !field.hasNonNull("type") || !keys.add(field.get("name").asText())) {
                throw new ServiceException("[D3_FORM_SCHEMA_INVALID] 字段名重复或缺少类型");
            }
        }
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3FormDesign row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"publish".equals(action)) {
            throw new ServiceException("[D3_FORM_ACTION_INVALID] 不支持的动作: " + action);
        }
        if ("AI_DRAFT".equals(row.getOrigin())) {
            throw new ServiceException("[D3_FORM_AI_PUBLISH_FORBIDDEN] AI 表单草案需人工校验试用后发布");
        }
        row.setStatus("ACTIVE");
        row.setVersion(row.getVersion() + 1);
        detail.put("published", true);
        return detail;
    }
}
