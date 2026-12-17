package org.flowengine.admin.capacity;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 容量控制指标（Micrometer Gauge）：无 MeterRegistry 时自动跳过，不引额外依赖也不阻塞启动。
 * 抓取只读内存值，不触发 Redis 访问。
 */
@Component
@RequiredArgsConstructor
public class CapacityMetrics {

    private final ObjectProvider<MeterRegistry> registries;
    private final AdaptiveCapacityController controller;
    private final OnlinePresenceTracker presence;

    @PostConstruct
    void register() {
        MeterRegistry registry = registries.getIfAvailable();
        if (registry == null) {
            return;
        }
        Gauge.builder("oa.capacity.limit", controller, c -> c.currentLimit())
                .description("当前 AIMD 全局准入并发上限").register(registry);
        Gauge.builder("oa.capacity.in_flight", controller, c -> c.inFlight())
                .description("当前全局在途请求数").register(registry);
        Gauge.builder("oa.capacity.rejected_total", controller, c -> (double) c.rejectedTotal())
                .description("累计被准入拒绝（429）的请求数").register(registry);
        Gauge.builder("oa.capacity.tier_max_in_flight", controller, c -> c.currentTierMaxInFlight())
                .description("当前在线阶梯的单节点准入上限").register(registry);
        Gauge.builder("oa.capacity.online", presence, p -> (double) p.onlineCount())
                .description("全局在线人数（多节点汇总）").register(registry);
        Gauge.builder("oa.capacity.active", presence, p -> (double) p.activeCount())
                .description("全局活跃人数（60s 内）").register(registry);
    }
}