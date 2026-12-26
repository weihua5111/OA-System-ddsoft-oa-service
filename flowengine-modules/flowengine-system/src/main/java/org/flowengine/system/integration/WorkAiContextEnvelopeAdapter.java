package org.flowengine.system.integration;

import lombok.RequiredArgsConstructor;
import org.flowengine.system.service.ContextEnvelopeActionPort;
import org.flowengine.workai.domain.port.WaContextEnvelopePort;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * WorkAi 领域端口 → D1 Context Envelope 内核适配器。
 * 逐字委托 {@link ContextEnvelopeActionPort}，不做任何降级或旁路，
 * 保证 AI 能力执行上下文与页面同源（权限裁剪 / PII 脱敏 / Token 预算 / 缓存快照）。
 */
@Component
@RequiredArgsConstructor
public class WorkAiContextEnvelopeAdapter implements WaContextEnvelopePort {

    private final ContextEnvelopeActionPort delegate;

    @Override
    public Map<String, Object> build(String objectType, Long objectId, String purpose, Integer tokenBudget,
                                     String focus, String caller) {
        return delegate.build(objectType, objectId, purpose, tokenBudget, focus, caller);
    }
}
