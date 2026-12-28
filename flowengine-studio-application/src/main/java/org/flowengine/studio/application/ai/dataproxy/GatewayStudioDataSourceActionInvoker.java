package org.flowengine.studio.application.ai.dataproxy;

import lombok.RequiredArgsConstructor;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 20261227-chenweihua STUDIO-AI-12：数据源代理内层 Action 调用适配器。
 * <p>
 * caller 固定为 studio-data-proxy、agent=false；不自动确认 HITL（受治理写操作未带确认码时如实返回
 * PENDING_CONFIRMATION 回执，由前端走确认流程后携 confirmCode 重放）。
 */
@Component
@RequiredArgsConstructor
public class GatewayStudioDataSourceActionInvoker implements StudioDataSourceActionInvoker {

    static final String CALLER = "studio-data-proxy";
    private static final int MAX_REQUEST_KEY_LENGTH = 128;

    private final ActionGatewayActionPort actionGateway;

    @Override
    public Map<String, Object> invoke(String actionCode, Map<String, Object> args,
                                      String requestKey, String confirmCode) {
        String key = normalizeRequestKey(requestKey);
        String confirm = confirmCode == null || confirmCode.isBlank() ? null : confirmCode.trim();
        Map<String, Object> payload = args == null ? Map.of() : new LinkedHashMap<>(args);
        return actionGateway.invoke(actionCode, null, payload, key, CALLER, false, confirm, false);
    }

    private static String normalizeRequestKey(String requestKey) {
        String key = requestKey == null || requestKey.isBlank()
                ? CALLER + ":" + UUID.randomUUID()
                : requestKey.trim();
        if (key.length() <= MAX_REQUEST_KEY_LENGTH) {
            return key;
        }
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8)));
            return CALLER + ":" + hash;
        } catch (Exception e) {
            return CALLER + ":" + UUID.randomUUID();
        }
    }
}
