package org.flowengine.system.service.impl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Action 网关执行上下文（thread-local）：
 *
 * <p>网关执行器调用真实领域服务时，领域服务会通过 {@link D3ActionSupport#appendEvent} 申报其实际发生的
 * 领域事件（例如 d30102.decide 只会发出 APPROVED/REJECTED 中的一个）。若领域层直接写 Outbox、网关又按
 * manifest {@code events} 再发布一遍，就会产生同名重复事件或把其它分支事件误发出去（B-15 违反）。
 *
 * <p>因此网关在执行期间开启本上下文：{@code D3ActionSupport.appendEvent} 命中上下文时不再直写 Outbox，
 * 而是把领域事件暂存于此；网关在业务执行成功后通过 Event Backbone 逐条（且仅）发布这些真实事件，
 * 使事件信封、Schema 校验与 {@code eventIds} 审计统一由网关/EventBackbone 承担。
 * 非网关路径（经典 REST 直接调用领域服务、单测直接 new 支撑类）上下文未开启，行为保持不变。
 */
final class ActionGatewayExecutionScope {

    private static final ThreadLocal<Deque<List<CapturedEvent>>> STACK = new ThreadLocal<>();

    private ActionGatewayExecutionScope() {
    }

    /** 领域服务申报的事件快照。 */
    record CapturedEvent(String eventType, String aggregateType, String aggregateId, String tenantId,
                         Map<String, Object> body) {
    }

    /** 开启一次网关执行上下文（支持嵌套调用，按栈恢复外层上下文）。 */
    static Scope open() {
        List<CapturedEvent> events = new ArrayList<>();
        Deque<List<CapturedEvent>> stack = STACK.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            STACK.set(stack);
        }
        stack.push(events);
        return new Scope(events);
    }

    /** 若当前线程处于网关执行上下文，则捕获事件并返回 true；否则返回 false 由调用方直写 Outbox。 */
    static boolean capture(String eventType, String aggregateType, String aggregateId, String tenantId, Object body) {
        Deque<List<CapturedEvent>> stack = STACK.get();
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        stack.peek().add(new CapturedEvent(eventType, aggregateType, aggregateId, tenantId, toMap(body)));
        return true;
    }

    private static Map<String, Object> toMap(Object body) {
        if (body instanceof Map<?, ?> raw) {
            Map<String, Object> out = new LinkedHashMap<>();
            raw.forEach((k, v) -> out.put(String.valueOf(k), v));
            return out;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        if (body != null) {
            out.put("value", body);
        }
        return out;
    }

    /** 单次网关执行作用域；必须在 finally 中调用 {@link #close()}。 */
    static final class Scope {
        private final List<CapturedEvent> events;

        private Scope(List<CapturedEvent> events) {
            this.events = events;
        }

        List<CapturedEvent> events() {
            return events;
        }

        void close() {
            Deque<List<CapturedEvent>> stack = STACK.get();
            if (stack == null) {
                return;
            }
            if (!stack.isEmpty()) {
                stack.pop();
            }
            if (stack.isEmpty()) {
                STACK.remove();
            }
        }
    }
}
