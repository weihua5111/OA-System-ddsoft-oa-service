package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** 事件骨干端口：事务 Outbox、Schema 注册/兼容、投递、回放、死信、幂等消费。 */
public interface EventBackboneActionPort {
    Map<String, Object> publish(String eventType, String version, String aggregateType, String aggregateId,
                                Map<String, Object> payload, String correlationId);
    /** 运行时事件发布（任意已登录用户可调用，无需配置管理权限）；仍走 Schema 门禁与事务 Outbox。 */
    Map<String, Object> publishRuntime(String eventType, String version, String aggregateType, String aggregateId,
                                       Map<String, Object> payload, String correlationId);
    Map<String, Object> registerSchema(String eventType, String version, Map<String, Object> schema);
    Map<String, Object> checkCompatibility(String eventType, String fromVersion, String toVersion);
    Map<String, Object> dispatchPending(int limit);
    List<Map<String, Object>> listByCorrelation(String correlationId);
    List<Map<String, Object>> deadLetters();
    Map<String, Object> replay(String eventId);
    Map<String, Object> consumeOnce(String consumer, String eventId);
}