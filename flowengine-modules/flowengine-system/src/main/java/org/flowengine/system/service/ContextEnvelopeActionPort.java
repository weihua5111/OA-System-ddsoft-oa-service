package org.flowengine.system.service;

import java.util.Map;

/** 上下文组装端口：权限裁剪、脱敏、Token 预算、关系展开、快照回放。 */
public interface ContextEnvelopeActionPort {
    Map<String, Object> build(String objectType, Long objectId, String purpose, Integer tokenBudget,
                              String focus, String caller);
    Map<String, Object> replay(Long snapshotId);
    Map<String, Object> evict(String objectType, Long objectId);
    Map<String, Object> cacheStats();
}