package org.flowengine.system.service;

import java.util.Map;

/** 客户端发布治理端口：发布/灰度/回滚/解析新版本。 */
public interface ClientReleaseActionPort {
    Map<String, Object> publish(Map<String, Object> body);
    Map<String, Object> rollback(Long releaseId);
    Map<String, Object> resolve(String clientId, String currentVersion, String deviceId);
}
