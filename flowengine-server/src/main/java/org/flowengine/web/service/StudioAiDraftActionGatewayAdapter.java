package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.studio.api.StudioAiDraftActionPort;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Studio AI 草稿 REST 兼容入口到 Action Gateway 的委派适配器。
 * 传统 REST 与 AI 原生 /action/invoke 因此共用同一执行器、事件与审计链。
 */
@Component
@RequiredArgsConstructor
public class StudioAiDraftActionGatewayAdapter implements StudioAiDraftActionPort {

    private final ActionGatewayActionPort actionGateway;

    @Override
    public Map<String, Object> apply(String draftId, Integer revision, String versionLabel, String requestKey,
                                     String confirmCode) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("draftId", draftId);
        if (revision != null) {
            args.put("revision", revision);
        }
        if (versionLabel != null && !versionLabel.isBlank()) {
            args.put("versionLabel", versionLabel);
        }
        return invoke("studio.ai.draft.apply", args, requestKey, confirmCode);
    }

    @Override
    public Map<String, Object> rollback(String draftId, String requestKey, String confirmCode) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("draftId", draftId);
        return invoke("studio.ai.draft.rollback", args, requestKey, confirmCode);
    }

    private Map<String, Object> invoke(String actionCode, Map<String, Object> args, String requestKey,
                                       String confirmCode) {
        // REST 调用方未传 requestKey 时由服务端生成，避免旧客户端复用固定键导致幂等冲突。
        String key = requestKey == null || requestKey.isBlank()
                ? "studio-rest:" + UUID.randomUUID() : requestKey;
        return actionGateway.invoke(actionCode, null, args, key, "studio-rest", false,
                confirmCode == null || confirmCode.isBlank() ? null : confirmCode, false);
    }
}
