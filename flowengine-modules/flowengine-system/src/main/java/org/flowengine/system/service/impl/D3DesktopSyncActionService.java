package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3DesktopSync;
import org.flowengine.system.mapper.D3DesktopSyncMapper;
import org.flowengine.system.service.D3DesktopSyncActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 桌面端与 Web 核心一致：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class D3DesktopSyncActionService extends AbstractD3SliceService<D3DesktopSync> implements D3DesktopSyncActionPort {

    public D3DesktopSyncActionService(D3DesktopSyncMapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {
        super(mapper, support, security, confirmations);
    }

    @Override protected String permQuery() { return "system:desktop:query"; }
    @Override protected String permWrite() { return "system:desktop:edit"; }
    @Override protected String permAct() { return "system:desktop:list"; }
    @Override protected String aggregateType() { return "D3DesktopSync"; }
    @Override protected String saveEvent() { return "D3DesktopSynced"; }
    @Override protected D3DesktopSync newEmptyRow() { return new D3DesktopSync(); }

    @Override
    protected Map<String, Set<String>> stateTransitions() {
        Map<String, Set<String>> m = new java.util.HashMap<>();
            m.put("DRAFT", java.util.Set.of("ACTIVE"));
            m.put("ACTIVE", java.util.Set.of("ACTIVE", "DEGRADED"));
            m.put("DEGRADED", java.util.Set.of("ACTIVE", "DEGRADED"));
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
    protected void guardSave(D3DesktopSync row, String bizKey, String payloadJson, boolean aiOriginated) {
        support.requireNonBlank(bizKey, "D3_DESKTOP_KEY_REQUIRED", "设备标识不能为空");
        if (security.containsPlaintextCredential(payloadJson)) {
            throw new ServiceException("[D3_DESKTOP_CREDENTIAL_FORBIDDEN] 禁止存储明文凭据");
        }
        row.setStatus("ACTIVE");
    }

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct(D3DesktopSync row, String action, String payloadJson) {
        Map<String, Object> detail = new LinkedHashMap<>();
        JsonNode body = support.parseJson(payloadJson);
        if ("degrade".equals(action)) {
            row.setStatus("DEGRADED");
            row.setSnapshotJson("{\"pendingSync\":true}");
            detail.put("degraded", true);
            return detail;
        }
        if (!"sync".equals(action)) {
            throw new ServiceException("[D3_DESKTOP_ACTION_INVALID] 不支持的动作: " + action);
        }
        if (!body.hasNonNull("stateDigest") || body.get("stateDigest").asText().isBlank()) {
            throw new ServiceException("[D3_DESKTOP_STATE_MISMATCH] 缺少与 Web 一致的状态摘要");
        }
        row.setStatus("ACTIVE");
        row.setSnapshotJson("{}");
        detail.put("stateDigest", body.get("stateDigest").asText());
        return detail;
    }
}
