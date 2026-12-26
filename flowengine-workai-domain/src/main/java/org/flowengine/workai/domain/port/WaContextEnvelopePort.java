package org.flowengine.workai.domain.port;

import java.util.Map;

/**
 * AI 能力执行上下文信封端口：与 D1 Context Envelope 内核同源。
 *
 * <p>由 system 模块的适配器实现并委托给 {@code ContextEnvelopeActionService}，
 * 保证传统页面与 Agent 使用同一套权限裁剪、PII 脱敏、Token 预算与缓存快照。
 */
public interface WaContextEnvelopePort {

    Map<String, Object> build(String objectType, Long objectId, String purpose, Integer tokenBudget,
                              String focus, String caller);
}
