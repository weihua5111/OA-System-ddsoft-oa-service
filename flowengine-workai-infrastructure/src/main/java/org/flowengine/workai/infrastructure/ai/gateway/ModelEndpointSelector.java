package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/**
 * 多端点负载均衡选择器：优先级分组 + 平滑加权轮询（SWRR）+ 健康度优先。
 *
 * <p>20261225-chenweihua：把「选谁先试」与「失败后试谁」合并为一个有序列表，
 * 使客户端一次排序即可同时获得负载均衡与故障转移顺序；熔断中的端点降到最后，
 * 仅当所有端点都被熔断时仍保留兜底尝试，避免整体不可用。
 */
@Component
public class ModelEndpointSelector {

    private final Map<String, AtomicInteger> currentWeights = new ConcurrentHashMap<>();

    /**
     * 返回候选端点的尝试顺序：高优先级优先，同优先级按权重平滑轮转，熔断端点置尾。
     */
    public List<ModelEndpoint> order(List<ModelEndpoint> endpoints, EndpointHealthRegistry health) {
        if (endpoints == null || endpoints.isEmpty()) {
            return List.of();
        }
        List<ModelEndpoint> ordered = new ArrayList<>(endpoints);
        // 与 sys_model_endpoint.priority 语义一致：数值越大优先级越高
        ordered.sort(Comparator.comparingInt(ModelEndpoint::priority).reversed());
        // 按优先级分组，组内做一次平滑加权轮询，把本轮应优先承接的端点提到组内首位
        Map<Integer, List<ModelEndpoint>> groups = new LinkedHashMap<>();
        for (ModelEndpoint e : ordered) {
            groups.computeIfAbsent(e.priority(), k -> new ArrayList<>()).add(e);
        }
        List<ModelEndpoint> balanced = new ArrayList<>(ordered.size());
        for (List<ModelEndpoint> group : groups.values()) {
            balanced.addAll(rotateByWeight(group));
        }
        if (health == null) {
            return balanced;
        }
        List<ModelEndpoint> healthy = new ArrayList<>();
        List<ModelEndpoint> degraded = new ArrayList<>();
        for (ModelEndpoint e : balanced) {
            if (health.isAvailable(e.endpointKey())) {
                healthy.add(e);
            } else {
                degraded.add(e);
            }
        }
        healthy.addAll(degraded);
        return healthy;
    }

    /** 平滑加权轮询：每次返回「本轮首选 + 其余按权重降序」，并发安全 */
    private List<ModelEndpoint> rotateByWeight(List<ModelEndpoint> group) {
        if (group.size() <= 1) {
            return group;
        }
        int totalWeight = 0;
        for (ModelEndpoint e : group) {
            totalWeight += e.weight();
        }
        synchronized (currentWeights) {
            ModelEndpoint best = null;
            int bestWeight = Integer.MIN_VALUE;
            for (ModelEndpoint e : group) {
                AtomicInteger current = currentWeights.computeIfAbsent(e.endpointKey(), k -> new AtomicInteger());
                int next = current.get() + e.weight();
                current.set(next);
                if (next > bestWeight) {
                    bestWeight = next;
                    best = e;
                }
            }
            final ModelEndpoint chosen = best;
            if (chosen != null) {
                currentWeights.get(chosen.endpointKey()).addAndGet(-totalWeight);
            }
            List<ModelEndpoint> out = new ArrayList<>(group.size());
            if (chosen != null) {
                out.add(chosen);
            }
            group.stream()
                    .filter(e -> !e.equals(chosen))
                    .sorted(Comparator.comparingInt(ModelEndpoint::weight).reversed())
                    .forEach(out::add);
            return out;
        }
    }

    public void reset() {
        currentWeights.clear();
    }
}
