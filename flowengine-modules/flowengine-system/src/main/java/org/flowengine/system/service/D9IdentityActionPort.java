package org.flowengine.system.service;

import java.util.Map;

/** 统一身份适配能力：挑战登记、校验、绑定、解绑与租户内解析。 */
public interface D9IdentityActionPort {

    Map<String, Object> createChallenge(String provider, String target, String secret);

    Map<String, Object> verifyChallenge(String challengeId, String code, String secret);

    Map<String, Object> link(String provider, String externalId, Long userId, String challengeId,
                             String code, String secret, String requestKey);

    Map<String, Object> unlink(String provider, String externalId, String requestKey);

    Map<String, Object> resolve(String provider, String externalId);
}
