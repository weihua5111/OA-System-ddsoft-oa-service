package org.flowengine.system.service;

import java.util.Map;

/**
 * IM AI 原生能力端口（D2-06-02 / D2-06-03）。
 * 依赖：D2BusinessDelegate、D2ImActionPort、D2ActionSupport。
 * 被依赖：ImAiNativeGovernanceController、ImAiNativeActionExtension。
 * 约束：只读能力委派既有 IM 领域服务，草稿复用 D2ImActionPort，不自建业务状态。
 */
public interface ImAiNativeActionPort {

    Map<String, Object> context(String sessionId, String sessionType, Integer limit);

    Map<String, Object> summary(String sessionId, String sessionType, Integer limit);

    Map<String, Object> todos(String sessionId, String sessionType, Integer limit);

    Map<String, Object> checkSensitive(String content);

    Map<String, Object> draft(String sessionId, String content, String requestKey);
}
