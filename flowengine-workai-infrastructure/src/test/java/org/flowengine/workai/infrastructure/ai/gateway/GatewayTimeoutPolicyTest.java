package org.flowengine.workai.infrastructure.ai.gateway;

import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 超时分级单元测试：连接超时/读超时分别配置、慢模型走更长读超时、默认值均非 0。
 */
@Tag("local")
class GatewayTimeoutPolicyTest {

    @Test
    void 默认配置超时非零且连接与读超时分开配置() {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        assertTrue(props.getConnectTimeoutMs() > 0);
        assertTrue(props.getReadTimeoutMs() > 0);
        assertTrue(props.getSlowReadTimeoutMs() > 0);

        props.setConnectTimeoutMs(3000);
        props.setReadTimeoutMs(45_000);
        GatewayTimeoutPolicy.Timeouts timeouts = GatewayTimeoutPolicy.resolve(props, 0, "qwen3.8-flash");
        assertEquals(3000L, timeouts.connectTimeoutMs());
        assertEquals(45_000L, timeouts.readTimeoutMs());
    }

    @Test
    void 慢模型命中关键字时使用更长的读超时() {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setReadTimeoutMs(120_000);
        props.setSlowReadTimeoutMs(300_000);
        props.setSlowModelKeywords("reasoner,thinking,deepseek-r");

        GatewayTimeoutPolicy.Timeouts fast = GatewayTimeoutPolicy.resolve(props, 0, "qwen3.8-flash");
        GatewayTimeoutPolicy.Timeouts slow = GatewayTimeoutPolicy.resolve(props, 0, "qwen3.8-reasoner");
        GatewayTimeoutPolicy.Timeouts slowIgnoreCase = GatewayTimeoutPolicy.resolve(props, 0, "DeepSeek-R1");

        assertEquals(120_000L, fast.readTimeoutMs());
        assertEquals(300_000L, slow.readTimeoutMs());
        assertTrue(slow.readTimeoutMs() > fast.readTimeoutMs());
        assertEquals(300_000L, slowIgnoreCase.readTimeoutMs());
        assertEquals(fast.connectTimeoutMs(), slow.connectTimeoutMs(), "连接超时不受慢模型影响");
    }

    @Test
    void 供应商自定义读超时仍生效且慢模型不会更短() {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setSlowReadTimeoutMs(300_000);

        GatewayTimeoutPolicy.Timeouts fast = GatewayTimeoutPolicy.resolve(props, 30, "qwen3.8-flash");
        GatewayTimeoutPolicy.Timeouts slow = GatewayTimeoutPolicy.resolve(props, 30, "qwen3.8-reasoner");
        GatewayTimeoutPolicy.Timeouts longProvider = GatewayTimeoutPolicy.resolve(props, 600, "qwen3.8-reasoner");

        assertEquals(30_000L, fast.readTimeoutMs());
        assertEquals(300_000L, slow.readTimeoutMs(), "慢模型读超时取较大值");
        assertEquals(600_000L, longProvider.readTimeoutMs(), "供应商更长的超时不被压短");
    }

    @Test
    void 非法超时配置回落到非零安全默认值() {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setConnectTimeoutMs(0);
        props.setReadTimeoutMs(-1);
        props.setSlowReadTimeoutMs(0);

        GatewayTimeoutPolicy.Timeouts timeouts = GatewayTimeoutPolicy.resolve(props, 0, "qwen3.8-flash");
        assertEquals(WorkAiGatewayProperties.DEFAULT_CONNECT_TIMEOUT_MS, timeouts.connectTimeoutMs());
        assertEquals(WorkAiGatewayProperties.DEFAULT_READ_TIMEOUT_MS, timeouts.readTimeoutMs());
    }

    @Test
    void 默认弹性参数为有限且安全的取值() {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        assertEquals(2, props.getRetryMaxRetries());
        assertTrue(props.getRetryMaxBackoffMs() > 0 && props.getRetryMaxBackoffMs() <= 30_000);
        assertTrue(props.getRateLimitMaxConcurrent() > 0);
        assertTrue(props.getRateLimitPerTenantMaxConcurrent() > 0);
        assertTrue(props.getRateLimitMaxRequestsPerMinute() > 0);
    }
}
