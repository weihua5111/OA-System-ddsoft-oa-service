package org.flowengine.system.integration;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.integration.ModelGatewayInvocationPort.ChatMessage;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationRequest;
import org.flowengine.system.integration.ModelGatewayInvocationPort.InvocationResult;
import org.flowengine.system.integration.ModelGatewayInvocationPort.StreamEvent;
import org.flowengine.system.integration.ModelGatewayInvocationPort.ToolCall;
import org.flowengine.system.integration.ModelGatewayInvocationPort.ToolDefinition;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.model.ai.AiModels.ModelConnection;
import org.flowengine.workai.domain.port.AiLlmGateway;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua（STUDIO-AI-07）：WorkAiModelGatewayAdapter 端口适配单测（假网关实现，不联网）。
 */
@Tag("local")
class WorkAiModelGatewayAdapterTest {

    /** 假网关：记录新口径入参并回放流式事件；同时实现旧抽象方法保持接口兼容。 */
    private static final class FakeGateway implements AiLlmGateway {
        List<AiLlmGateway.ChatMessage> capturedMessages;
        List<AiLlmGateway.ToolSpec> capturedTools;
        AiLlmGateway.StreamOptions capturedOptions;
        Integer capturedMaxTokens;
        Double capturedTemperature;
        boolean listenerPassed;
        String responseContent = "hello";
        String responseReasoning = "thinking";
        String responseFinish = "stop";
        List<AiLlmGateway.ToolCall> responseToolCalls = List.of();
        AiLlmGateway.Usage responseUsage = new AiLlmGateway.Usage(11, 7);

        @Override
        public StreamResult stream(ModelConnection connection, List<AiLlmGateway.ChatMessage> messages,
                                   List<AiLlmGateway.ToolSpec> tools, int maxTokens, double temperature,
                                   WaStreamListener listener) {
            return stream(connection, messages, tools, maxTokens, temperature, StreamOptions.DEFAULT, listener);
        }

        @Override
        public StreamResult stream(ModelConnection connection, List<AiLlmGateway.ChatMessage> messages,
                                   List<AiLlmGateway.ToolSpec> tools, int maxTokens, double temperature,
                                   StreamOptions options, WaStreamListener listener) {
            this.capturedMessages = messages;
            this.capturedTools = tools;
            this.capturedOptions = options;
            this.capturedMaxTokens = maxTokens;
            this.capturedTemperature = temperature;
            this.listenerPassed = listener != null;
            if (listener != null) {
                listener.onDelta("he");
                listener.onReasoning("think");
                listener.onUsage(new WaUsage(responseUsage.promptTokens(), responseUsage.completionTokens()));
                listener.onDone(responseFinish);
            }
            return new StreamResult(responseContent, responseReasoning, responseToolCalls, responseUsage, responseFinish);
        }

        @Override
        public List<List<Float>> embed(ModelConnection connection, List<String> inputs) {
            return List.of();
        }

        @Override
        public String testConnection(ModelConnection connection) {
            return "ok";
        }
    }

    @Test
    void legacyThirteenArgRequestStillMapsToSingleUserPromptAndSixArgResultConstructorWorks() {
        FakeGateway fake = new FakeGateway();
        WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter(fake);

        InvocationRequest legacy = new InvocationRequest(
                1L, "cn-1", "p", 100, 100, "http://x", "OPENAI_COMPATIBLE", "k", "deepseek", "chat",
                "hello legacy", 128, 0.2);
        InvocationResult result = adapter.invoke(legacy);

        assertEquals(List.of("user"), fake.capturedMessages.stream().map(AiLlmGateway.ChatMessage::role).toList());
        assertEquals("hello legacy", fake.capturedMessages.get(0).content());
        assertEquals("text", fake.capturedOptions.responseFormat());
        assertNull(fake.capturedOptions.timeoutMs());
        assertEquals(false, fake.listenerPassed);
        assertEquals("hello", result.content());
        assertEquals("thinking", result.reasoning());
        assertEquals(11, result.promptTokens());
        assertEquals(7, result.completionTokens());
        assertTrue(result.usageMeasured());
        assertEquals("stop", result.finishReason());
        assertTrue(result.toolCalls().isEmpty());

        // 旧 6 参结果构造保持兼容
        InvocationResult oldResult = new InvocationResult("ok", null, 1, 2, true, "stop");
        assertEquals("ok", oldResult.content());
        assertTrue(oldResult.toolCalls().isEmpty());
    }

    @Test
    void conversationRequestPassesSystemMessagesImagesToolsResponseFormatTimeoutAndEmitsStreamEvents() {
        FakeGateway fake = new FakeGateway();
        fake.responseToolCalls = List.of(new AiLlmGateway.ToolCall("call_1", "lookup", "{\"q\":\"oa\"}"));
        WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter(fake);

        List<ChatMessage> messages = List.of(
                ChatMessage.user("describe image", List.of("https://example.com/a.png", "data:image/png;base64,AAAA")),
                ChatMessage.assistant("previous", "prev-reason", List.of(new ToolCall("c1", "fn", "{}"))),
                ChatMessage.tool("c1", "{\"ok\":true}"));
        List<ToolDefinition> tools = List.of(new ToolDefinition("lookup", "查询", "{\"type\":\"object\"}"));
        InvocationRequest request = new InvocationRequest(
                2L, "vision-1", "aliyun", 200, 100, "http://x", "OPENAI_COMPATIBLE", "k", "deepseek",
                "vision", "", 512, 0.1, "system prompt", messages,
                "json_object", null, tools, true, 5000L);
        List<StreamEvent> events = new ArrayList<>();

        InvocationResult result = adapter.invoke(request, events::add);

        assertEquals(4, fake.capturedMessages.size());
        assertEquals("system", fake.capturedMessages.get(0).role());
        assertEquals("system prompt", fake.capturedMessages.get(0).content());
        assertEquals("user", fake.capturedMessages.get(1).role());
        assertEquals(List.of("https://example.com/a.png", "data:image/png;base64,AAAA"),
                fake.capturedMessages.get(1).images());
        assertEquals("assistant", fake.capturedMessages.get(2).role());
        assertEquals(1, fake.capturedMessages.get(2).toolCalls().size());
        assertEquals("tool", fake.capturedMessages.get(3).role());
        assertEquals("c1", fake.capturedMessages.get(3).toolCallId());
        assertEquals(1, fake.capturedTools.size());
        assertEquals("lookup", fake.capturedTools.get(0).name());
        assertEquals("json_object", fake.capturedOptions.responseFormat());
        assertEquals(5000L, fake.capturedOptions.timeoutMs());
        assertEquals(512, fake.capturedMaxTokens);
        assertEquals(0.1, fake.capturedTemperature);
        assertTrue(fake.listenerPassed);

        assertEquals("hello", result.content());
        assertEquals(1, result.toolCalls().size());
        assertEquals("lookup", result.toolCalls().get(0).name());
        assertNotNull(events.stream().filter(e -> "delta".equals(e.type())).findFirst().orElse(null));
        assertNotNull(events.stream().filter(e -> "reasoning".equals(e.type())).findFirst().orElse(null));
        StreamEvent done = events.stream().filter(e -> "done".equals(e.type())).reduce((a, b) -> b).orElse(null);
        assertNotNull(done);
        assertEquals("stop", done.finishReason());
        assertEquals(11, done.promptTokens());
        assertEquals(7, done.completionTokens());
    }

    @Test
    void missingGatewayFailsExplicitlyInsteadOfFakeSuccess() {
        WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter((AiLlmGateway) null);
        InvocationRequest request = new InvocationRequest(
                1L, "c", "p", 100, 100, "http://x", "OPENAI_COMPATIBLE", "k", "m", "chat", "hi", 16, 0.0);
        ServiceException ex = assertThrows(ServiceException.class, () -> adapter.invoke(request));
        assertTrue(ex.getMessage().contains("MODEL_GATEWAY_UNAVAILABLE"));
    }
}
