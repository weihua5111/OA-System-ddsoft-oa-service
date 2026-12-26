package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 多端点负载均衡选择器测试：优先级、平滑加权轮询与熔断后置。 */
@Tag("local")
class ModelEndpointSelectorTest {

    private static final ModelEndpoint A =
            new ModelEndpoint("a", "http://a.invalid", "k", "m1", "OPENAI_COMPATIBLE", 5000, 3, 100);
    private static final ModelEndpoint B =
            new ModelEndpoint("b", "http://b.invalid", "k", "m1", "OPENAI_COMPATIBLE", 5000, 1, 100);
    private static final ModelEndpoint C =
            new ModelEndpoint("c", "http://c.invalid", "k", "m1", "OPENAI_COMPATIBLE", 5000, 1, 200);

    @Test
    void 高优先级端点始终排在前面() {
        ModelEndpointSelector selector = new ModelEndpointSelector();
        EndpointHealthRegistry health = new EndpointHealthRegistry(new WorkAiGatewayProperties());
        assertEquals("c", selector.order(List.of(A, B, C), health).get(0).endpointKey());
        assertEquals("c", selector.order(List.of(B, A, C), health).get(0).endpointKey());
    }

    @Test
    void 同优先级按权重平滑轮转而非固定命中单一端点() {
        ModelEndpointSelector selector = new ModelEndpointSelector();
        EndpointHealthRegistry health = new EndpointHealthRegistry(new WorkAiGatewayProperties());
        int aFirst = 0;
        int bFirst = 0;
        // 权重 a:b = 3:1，连续 8 轮应出现 a 6 次、b 2 次，且不会连续单调倾斜
        for (int i = 0; i < 8; i++) {
            List<ModelEndpoint> ordered = selector.order(List.of(A, B), health);
            String first = ordered.get(0).endpointKey();
            if ("a".equals(first)) aFirst++;
            else bFirst++;
        }
        assertEquals(6, aFirst);
        assertEquals(2, bFirst);
    }

    @Test
    void 熔断端点降到最后且全部熔断时仍保留兜底() {
        AtomicLong clock = new AtomicLong(1000L);
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setEndpointFailureThreshold(1);
        props.setEndpointCooldownMs(10_000L);
        EndpointHealthRegistry health = new EndpointHealthRegistry(props, clock::get);
        ModelEndpointSelector selector = new ModelEndpointSelector();

        health.recordFailure("c");
        health.recordFailure("a");
        List<ModelEndpoint> ordered = selector.order(List.of(A, B, C), health);
        assertEquals(List.of("b", "c", "a"), ordered.stream().map(ModelEndpoint::endpointKey).toList());

        health.recordFailure("b");
        List<ModelEndpoint> allDown = selector.order(List.of(A, B, C), health);
        assertEquals(3, allDown.size(), "全部熔断仍保留端点供最后兜底尝试");
        assertTrue(allDown.stream().anyMatch(e -> "c".equals(e.endpointKey())));
    }
}
