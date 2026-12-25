package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** 开放平台治理端口：插件签名与回滚、外部 Agent 白名单调度、Webhook 订阅。 */
public interface D9OpenPlatformActionPort {

    Map<String, Object> installPlugin(String pluginCode, String version, String manifest, String signature,
                                      String secret, List<String> scopes, String requestKey);

    Map<String, Object> upgradePlugin(String pluginCode, String version, String manifest, String signature,
                                      String secret, String requestKey);

    Map<String, Object> uninstallPlugin(String pluginCode, String requestKey);

    Map<String, Object> registerAgent(String protocol, String agentId, List<String> allowedActions,
                                      Integer quotaPerMin, String apiKey);

    Map<String, Object> invokeMcp(String apiKey, String agentId, String action, Map<String, Object> params);

    Map<String, Object> delegateA2a(String apiKey, String agentId, String action, Map<String, Object> params);

    Map<String, Object> subscribeWebhook(String webhookId, String eventTypes, String targetUrl, String secret);

    Map<String, Object> listPlugins();
}
