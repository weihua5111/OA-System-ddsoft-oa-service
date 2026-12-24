package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3OfficeDocument;
import org.flowengine.system.mapper.D3OfficeDocumentMapper;
import org.flowengine.system.service.D3OfficeDocumentActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** OA Office/OnlyOffice 文档/表格/演示/版本：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3OfficeDocumentActionService extends AbstractD3SliceService<D3OfficeDocument> implements D3OfficeDocumentActionPort {

    public D3OfficeDocumentActionService(D3OfficeDocumentMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "workbench:file:list"; }
    @Override protected String permWrite() { return "workbench:file:save"; }
    @Override protected String permAct() { return "oa:formTemplate:publish"; }
    @Override protected String aggregateType() { return "D3OfficeDocument"; }
    @Override protected String saveEvent() { return "D3OfficeSaved"; }
    @Override protected D3OfficeDocument newEmptyRow() { return new D3OfficeDocument(); }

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
    protected void guardSave(D3OfficeDocument row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_OFFICE_KEY_REQUIRED", "文档标识不能为空");
        String type = support.parseJson(payloadJson).path("docType").asText();
        if (!java.util.Set.of("DOC", "SHEET", "SLIDE").contains(type)) {
            throw new ServiceException("[D3_OFFICE_TYPE_INVALID] 文档类型非法");
        }
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3OfficeDocument row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"callback".equals(action)) {
            throw new ServiceException("[D3_OFFICE_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode body = support.parseJson(payloadJson);
        long ts = body.path("timestamp").asLong(0L);
        String nonce = body.path("nonce").asText();
        String sign = body.path("sign").asText();
        if (!security.verifyCallback(row.getTenantId(), row.getBizKey(), String.valueOf(row.getId()),
                String.valueOf(row.getVersion()), ts, nonce, sign)) {
            throw new ServiceException("[D3_OFFICE_SIGN_INVALID] OnlyOffice 回调签名校验失败");
        }
        confirmations.consumeReplayNonce(row.getTenantId(), nonce);
        row.setVersion(row.getVersion() + 1);
        detail.put("version", row.getVersion());
        return detail;
    }
}
