package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3FormFieldPerm;
import org.flowengine.system.mapper.D3FormFieldPermMapper;
import org.flowengine.system.service.D3FormFieldPermActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 表单权限/生命周期/报表/导入导出：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3FormFieldPermActionService extends AbstractD3SliceService<D3FormFieldPerm> implements D3FormFieldPermActionPort {

    public D3FormFieldPermActionService(D3FormFieldPermMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "formdata:field:list"; }
    @Override protected String permWrite() { return "formdata:field:edit"; }
    @Override protected String permAct() { return "formdata:data:query"; }
    @Override protected String aggregateType() { return "D3FormFieldPerm"; }
    @Override protected String saveEvent() { return "D3FormPermSaved"; }
    @Override protected D3FormFieldPerm newEmptyRow() { return new D3FormFieldPerm(); }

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
    protected void guardSave(D3FormFieldPerm row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_FORM_PERM_KEY_REQUIRED", "表单标识不能为空");
        JsonNode allowed = support.parseJson(payloadJson).path("allowedFields");
        if (!allowed.isArray() || allowed.isEmpty()) {
            throw new ServiceException("[D3_FORM_PERM_FIELDS_REQUIRED] 必须声明字段白名单");
        }
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3FormFieldPerm row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"export".equals(action)) {
            throw new ServiceException("[D3_FORM_PERM_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode allowed = support.parseJson(row.getPayloadJson()).path("allowedFields");
        JsonNode requested = support.parseJson(payloadJson).path("columns");
        if (!requested.isArray()) {
            throw new ServiceException("[D3_FORM_FIELD_FORBIDDEN] 缺少导出列");
        }
        java.util.Set<String> white = new java.util.HashSet<>();
        allowed.forEach(n -> white.add(n.asText()));
        java.util.List<String> safe = new java.util.ArrayList<>();
        for (JsonNode col : requested) {
            if (!white.contains(col.asText())) {
                throw new ServiceException("[D3_FORM_FIELD_FORBIDDEN] 字段无权限: " + col.asText());
            }
            safe.add(col.asText());
        }
        detail.put("columns", safe);
        return detail;
    }
}
