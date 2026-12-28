package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.vision.sir.ModelGatewayVisionClient;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-21 WP2 模型网关适配验收：VLM 经 ModelGateway VISION 能力位调用（主选/备选路由由网关负责）、
 * 多模态消息携带图片 data URL、截断与能力位不可用错误码映射、错误消息脱敏不含 base64/Bearer。
 */
@Tag("local")
class ModelGatewayVisionClientTest {

    /** 可编程 Fake 网关端口：记录请求并按预设返回/抛错。 */
    private static class FakeGatewayPort implements ModelGatewayActionPort {
        final AtomicReference<Map<String, Object>> lastBody = new AtomicReference<>();
        Map<String, Object> response = new LinkedHashMap<>();
        RuntimeException failure;
        int invokeCount;

        @Override
        public Map<String, Object> registerEndpoint(Map<String, Object> body) {
            return Map.of();
        }

        @Override
        public List<Map<String, Object>> endpoints() {
            return List.of();
        }

        @Override
        public Map<String, Object> route(String capability, boolean sensitiveData, String requiredRegion) {
            return Map.of();
        }

        @Override
        public Map<String, Object> invoke(Map<String, Object> body) {
            return invokeConversationForAgent(body, null);
        }

        @Override
        public Map<String, Object> usageSummary(String agentCode, Long taskId) {
            return Map.of();
        }

        @Override
        public Map<String, Object> invokeConversationForAgent(Map<String, Object> body,
                                                              ModelGatewayInvocationPort.StreamListener listener) {
            invokeCount++;
            lastBody.set(body);
            if (failure != null) {
                throw failure;
            }
            return response;
        }

        @Override
        public Map<String, Object> replayDecision(String correlationId) {
            return Map.of();
        }
    }

    private static Map<String, Object> okResponse(String output) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("output", output);
        response.put("endpoint", "vision-primary-deepseek-v4.1-flash-1214");
        response.put("model", "deepseek-v4.1-flash-1214");
        response.put("finishReason", "stop");
        response.put("promptTokens", 321);
        response.put("completionTokens", 123);
        response.put("measured", true);
        return response;
    }

    @Test
    void visionCallCarriesCapabilityAndImageDataUrl() {
        FakeGatewayPort port = new FakeGatewayPort();
        port.response = okResponse("{\"sections\":[]}");
        ModelGatewayVisionClient client = new ModelGatewayVisionClient(port, new VisionSettings());
        VisionVlmPort.VlmRequest request = new VisionVlmPort.VlmRequest(
                "vision", "系统提示", "识别图片", List.of("data:image/png;base64,AAAA"), 4096, 0.1d, "corr-1");

        VisionVlmPort.VlmResult result = client.complete(request);

        assertEquals(1, port.invokeCount);
        Map<String, Object> body = port.lastBody.get();
        assertEquals("vision", body.get("capability"));
        assertEquals("studio-ai-vision", body.get("agentCode"));
        assertEquals("json_object", body.get("responseFormat"));
        assertEquals("corr-1", body.get("correlationId"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> messages = (List<Map<String, Object>>) body.get("messages");
        assertEquals(1, messages.size());
        assertEquals("user", messages.get(0).get("role"));
        @SuppressWarnings("unchecked")
        List<String> images = (List<String>) messages.get(0).get("images");
        assertEquals(List.of("data:image/png;base64,AAAA"), images);
        assertEquals("系统提示", body.get("system"));

        assertEquals("{\"sections\":[]}", result.content());
        assertEquals("stop", result.finishReason());
        assertEquals("vision-primary-deepseek-v4.1-flash-1214", result.endpoint());
        assertEquals("deepseek-v4.1-flash-1214", result.model());
        assertEquals(321, result.promptTokens());
        assertEquals(123, result.completionTokens());
        assertTrue(result.modelKey().contains("vision-primary-deepseek-v4.1-flash-1214"));
    }

    @Test
    void capabilityUnavailableMapsToStableCode() {
        FakeGatewayPort port = new FakeGatewayPort();
        port.failure = new RuntimeException("[MODEL_CAPABILITY_UNAVAILABLE] 当前没有支持 capability=vision 的可用端点");
        ModelGatewayVisionClient client = new ModelGatewayVisionClient(port, new VisionSettings());

        VisionException error = assertThrows(VisionException.class,
                () -> client.complete(new VisionVlmPort.VlmRequest("vision", "s", "p", List.of(), 100, 0.1d, "c")));
        assertEquals(VisionConstants.ERR_MODEL_UNAVAILABLE, error.code());
    }

    @Test
    void persistentTruncationMapsToTruncatedCodeAfterContinuations() {
        FakeGatewayPort port = new FakeGatewayPort();
        Map<String, Object> truncated = okResponse("{\"sections\":[");
        truncated.put("finishReason", "length");
        port.response = truncated;
        ModelGatewayVisionClient client = new ModelGatewayVisionClient(port, new VisionSettings());

        VisionException error = assertThrows(VisionException.class,
                () -> client.complete(new VisionVlmPort.VlmRequest("vision", "s", "p", List.of(), 100, 0.1d, "c")));
        assertEquals(VisionConstants.ERR_MODEL_TRUNCATED, error.code());
        assertEquals(3, port.invokeCount, "默认 1 次 + 2 次续写后仍截断才失败");
        assertTrue(error.retryable());
    }

    @Test
    void sanitizeRemovesImageDataUrlsAndBearerTokens() {
        String raw = "失败 data:image/png;base64,ABCDEF== Authorization: Bearer sk-secret-token-123";
        String cleaned = ModelGatewayVisionClient.sanitize(raw);
        assertTrue(!cleaned.contains("ABCDEF=="), "原图 base64 不得进入错误消息");
        assertTrue(!cleaned.contains("sk-secret-token-123"), "Bearer 令牌不得进入错误消息");
        assertTrue(cleaned.contains("data:image/***"));
    }

    @Test
    void missingPortFailsExplicitly() {
        ModelGatewayVisionClient client = new ModelGatewayVisionClient((ModelGatewayActionPort) null, new VisionSettings());
        VisionException error = assertThrows(VisionException.class,
                () -> client.complete(new VisionVlmPort.VlmRequest("vision", "s", "p", List.of(), 100, 0.1d, "c")));
        assertEquals(VisionConstants.ERR_MODEL_UNAVAILABLE, error.code());
        assertTrue(error.code() != null && !error.code().isEmpty());
    }
}
