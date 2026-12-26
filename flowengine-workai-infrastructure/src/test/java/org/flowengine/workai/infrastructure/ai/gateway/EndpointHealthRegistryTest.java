package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.concurrent.atomic.AtomicLong;

import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 端点健康度与熔断状态机测试（注入时钟，无真实等待）。 */
@Tag("local")
class EndpointHealthRegistryTest {

    @Test
    void 连续失败达阈值后熔断并在冷却结束后半开恢复() {
        AtomicLong clock = new AtomicLong(1000L);
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setEndpointFailureThreshold(3);
        props.setEndpointCooldownMs(5000L);
        EndpointHealthRegistry health = new EndpointHealthRegistry(props, clock::get);

        assertTrue(health.isAvailable("ep-a"));
        health.recordFailure("ep-a");
        health.recordFailure("ep-a");
        assertTrue(health.isAvailable("ep-a"), "未达阈值仍可用");
        health.recordFailure("ep-a");
        assertFalse(health.isAvailable("ep-a"), "达阈值进入熔断");
        assertEquals(3, health.snapshot().get("ep-a").get("consecutiveFailures"));
        assertTrue(Boolean.TRUE.equals(health.snapshot().get("ep-a").get("circuitOpen")));

        clock.addAndGet(6000L);
        assertTrue(health.isAvailable("ep-a"), "冷却结束进入半开探测");
        health.recordFailure("ep-a");
        assertFalse(health.isAvailable("ep-a"), "半开探测失败应重新熔断");

        clock.addAndGet(6000L);
        health.recordSuccess("ep-a");
        assertTrue(health.isAvailable("ep-a"));
        assertTrue(health.snapshot().isEmpty(), "成功后清零健康状态");
    }
}
