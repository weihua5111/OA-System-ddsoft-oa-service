package org.flowengine.system.service;

import java.util.Map;

/** 开放接口凭据与 Webhook 签名治理端口。 */
public interface OpenApiGovernanceActionPort {
    Map<String, Object> issue(String name, Integer expireDays);
    Map<String, Object> rotate(Long keyId);
    Map<String, Object> revoke(Long keyId);
    Map<String, Object> authenticate(String rawKey);
    Map<String, Object> webhookSign(String webhookId, String payload, String secret, long timestamp);
    boolean webhookVerify(String payload, String secret, long timestamp, String signature);
    void recordDeadLetter(String webhookId, String eventType, String payload, String signature, String error);
}