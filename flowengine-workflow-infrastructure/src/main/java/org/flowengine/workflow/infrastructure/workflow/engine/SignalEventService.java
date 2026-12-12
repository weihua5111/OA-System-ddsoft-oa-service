package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowable.engine.RuntimeService;
import org.flowable.eventsubscription.api.EventSubscription;
import org.flowable.eventsubscription.api.EventSubscriptionQuery;
import org.flowengine.workflow.domain.gateway.SignalEventGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Flowable 信号事件服务封装。
 *
 * <p>基于 Flowable 8.0 原生 API（注意：8.0 中 EventSubscription 包路径已迁移到
 * {@code org.flowable.eventsubscription.api}，且 RuntimeService 不再提供
 * {@code removeEventSubscription(String)} 方法）。</p>
 */
@Service
public class SignalEventService implements SignalEventGateway {

    private static final Logger log = LoggerFactory.getLogger(SignalEventService.class);

    private final RuntimeService runtimeService;

    public SignalEventService(RuntimeService runtimeService) {
        this.runtimeService = runtimeService;
    }

    public Map<String, Object> sendSignal(String signalName, String executionId, Map<String, Object> variables) {
        if (signalName == null || signalName.isBlank()) {
            throw new IllegalArgumentException("信号名称不能为空");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("signalName", signalName);

        try {
            if (executionId != null && !executionId.isBlank()) {
                runtimeService.signalEventReceived(signalName, executionId, variables != null ? variables : new HashMap<>());
                result.put("type", "execution");
                result.put("executionId", executionId);
                log.info("信号事件已发送至执行实例: signalName={}, executionId={}", signalName, executionId);
            } else {
                runtimeService.signalEventReceived(signalName, variables != null ? variables : new HashMap<>());
                result.put("type", "global");
                log.info("信号事件已全局广播: signalName={}", signalName);
            }
            result.put("success", true);
        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());
            log.error("信号发送失败: signalName={}, executionId={}, error={}", signalName, executionId, e.getMessage());
            throw new RuntimeException("信号发送失败: " + e.getMessage(), e);
        }

        return result;
    }

    public Map<String, Object> sendSignalGlobal(String signalName, Map<String, Object> variables) {
        return sendSignal(signalName, null, variables);
    }

    public Map<String, Object> sendSignal(String signalName, String executionId) {
        return sendSignal(signalName, executionId, null);
    }

    /**
     * 查询系统中所有 signal 订阅（按信号名模糊匹配，nameLike 可空）。
     * <p>Flowable 8.0 EventSubscriptionQuery 仅支持精确匹配 eventName()，模糊匹配在内存中过滤。</p>
     */
    public List<Map<String, Object>> listSignalSubscriptions(String signalNameLike) {
        EventSubscriptionQuery query = runtimeService.createEventSubscriptionQuery()
                .eventType("signal");
        List<EventSubscription> all = query.list();
        if (signalNameLike == null || signalNameLike.isBlank()) {
            return all.stream().map(this::toSubscriptionMap).collect(Collectors.toList());
        }
        String lower = signalNameLike.toLowerCase();
        return all.stream()
                .filter(s -> s.getEventName() != null && s.getEventName().toLowerCase().contains(lower))
                .map(this::toSubscriptionMap)
                .collect(Collectors.toList());
    }

    /**
     * 按流程实例查询该实例的 signal 订阅。
     */
    public List<Map<String, Object>> listSignalSubscriptionsByProcessInstance(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        return runtimeService.createEventSubscriptionQuery()
                .eventType("signal")
                .processInstanceId(processInstanceId)
                .list()
                .stream()
                .map(this::toSubscriptionMap)
                .collect(Collectors.toList());
    }

    /**
     * 统计某信号订阅数（精确匹配）。
     */
    public long countSignalSubscriptions(String signalName) {
        if (signalName == null || signalName.isBlank()) {
            throw new IllegalArgumentException("信号名称不能为空");
        }
        return runtimeService.createEventSubscriptionQuery()
                .eventType("signal")
                .eventName(signalName)
                .count();
    }

    private Map<String, Object> toSubscriptionMap(EventSubscription s) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", s.getId());
        m.put("eventType", s.getEventType());
        m.put("eventName", s.getEventName());
        m.put("processInstanceId", s.getProcessInstanceId());
        m.put("executionId", s.getExecutionId());
        m.put("activityId", s.getActivityId());
        m.put("created", s.getCreated());
        m.put("tenantId", s.getTenantId());
        return m;
    }

    /**
     * 计算信号标签（供订阅分组场景使用）。
     */
    private static String resolveSignalTag(String eventName) {
        if (eventName == null || eventName.isEmpty()) {
            return "sig-0";
        }
        long h = 0x64D0AEB8L ^ 0x0A1B2C3DL;
        for (int i = 0; i < eventName.length(); i++) {
            h ^= eventName.charAt(i);
            h *= 0x01000193L;
        }
        return "sig-" + Long.toHexString(h);
    }

    /** 信号事件基线 */
    private static final long SIGNAL_EPOCH = 0xA1D7C0BDF49235DFL;

}
