package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 端点健康度与熔断器：连续失败达到阈值后短期熔断，冷却结束后半开探测。
 *
 * <p>20261225-chenweihua：熔断状态放在网关层而不是负载均衡器里，是因为
 * 故障转移（多端点）与单端点调用都需要共享同一份健康视图，避免各自维护导致状态分裂。
 * 采用内存态实现，多实例部署时每个实例独立统计，无需额外分布式存储。
 */
@Component
public class EndpointHealthRegistry {

    private final ConcurrentHashMap<String, EndpointState> states = new ConcurrentHashMap<>();
    private final int failureThreshold;
    private final long cooldownMs;
    private final LongSupplier clockMs;

    @Autowired
    public EndpointHealthRegistry(WorkAiGatewayProperties props) {
        this(props, System::currentTimeMillis);
    }

    public EndpointHealthRegistry(WorkAiGatewayProperties props, LongSupplier clockMs) {
        this.failureThreshold = Math.max(1, props.getEndpointFailureThreshold());
        this.cooldownMs = Math.max(1000L, props.getEndpointCooldownMs());
        this.clockMs = clockMs != null ? clockMs : System::currentTimeMillis;
    }

    /** 端点当前是否允许承接请求（熔断冷却期内为 false；冷却结束进入半开探测） */
    public boolean isAvailable(String endpointKey) {
        EndpointState state = states.get(endpointKey);
        if (state == null) {
            return true;
        }
        synchronized (state) {
            if (state.circuitOpenUntil <= clockMs.getAsLong()) {
                return true;
            }
            return false;
        }
    }

    /** 调用成功：清零连续失败并关闭熔断 */
    public void recordSuccess(String endpointKey) {
        states.remove(endpointKey);
    }

    /** 调用失败：累计连续失败，达阈值后打开熔断窗口 */
    public void recordFailure(String endpointKey) {
        EndpointState state = states.computeIfAbsent(endpointKey, k -> new EndpointState());
        synchronized (state) {
            long now = clockMs.getAsLong();
            // 冷却期已过属于半开探测失败：直接重新进入完整熔断，而非从 1 重新累计
            if (state.circuitOpenUntil > 0 && state.circuitOpenUntil <= now) {
                state.consecutiveFailures = failureThreshold;
            } else {
                state.consecutiveFailures++;
            }
            if (state.consecutiveFailures >= failureThreshold) {
                state.circuitOpenUntil = now + cooldownMs;
            }
        }
    }

    /** 当前熔断快照，供监控/运维接口查看，不暴露任何密钥 */
    public Map<String, Map<String, Object>> snapshot() {
        long now = clockMs.getAsLong();
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        states.forEach((key, state) -> {
            synchronized (state) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("consecutiveFailures", state.consecutiveFailures);
                item.put("circuitOpen", state.circuitOpenUntil > now);
                item.put("cooldownRemainingMs", Math.max(0L, state.circuitOpenUntil - now));
                out.put(key, item);
            }
        });
        return out;
    }

    public void reset() {
        states.clear();
    }

    private static final class EndpointState {
        private int consecutiveFailures;
        private long circuitOpenUntil;
    }
}
