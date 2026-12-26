package org.flowengine.workai.infrastructure.ai.gateway;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolCall;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Anthropic 原生协议适配器测试（本地 HttpServer 桩，不联网）。
 * 覆盖 URL 拼接、鉴权头、system 顶层化、流式事件聚合、工具调用与错误分类。
 */
@Tag("local")
class AnthropicProtocolTest {

    private static final ProtocolRequest REQUEST = new ProtocolRequest(
            "ANTHROPIC", "http://127.0.0.1:19123", "sk-ant-stub", "claude-sonnet-4", 5000);

    private static HttpServer start(String path, int status, String body, AtomicReference<String> capturedBody,
                                    AtomicReference<String> capturedApiKey) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();
        server.createContext(path, exchange -> {
            capturedApiKey.set(exchange.getRequestHeaders().getFirst("x-api-key"));
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        return server;
    }

    private static ProtocolRequest req(int port, String baseUrl) {
        return new ProtocolRequest("ANTHROPIC", baseUrl == null
                ? "http://127.0.0.1:" + port : baseUrl, "sk-ant-stub", "claude-sonnet-4", 5000);
    }

    @Test
    void messagesUrl兼容带与不带v1后缀() {
        assertEquals("https://api.anthropic.com/v1/messages", AnthropicProtocol.messagesUrl("https://api.anthropic.com"));
        assertEquals("https://api.anthropic.com/v1/messages", AnthropicProtocol.messagesUrl("https://api.anthropic.com/v1"));
        assertEquals("https://api.anthropic.com/v1/messages", AnthropicProtocol.messagesUrl("https://api.anthropic.com/v1/"));
    }

    @Test
    void 流式解析正文思维链工具调用与用量() throws IOException {
        String sse = String.join("\n",
                "event: message_start",
                "data: {\"type\":\"message_start\",\"message\":{\"usage\":{\"input_tokens\":12}}}",
                "",
                "event: content_block_delta",
                "data: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"thinking_delta\",\"thinking\":\"思考中\"}}",
                "",
                "event: content_block_delta",
                "data: {\"type\":\"content_block_delta\",\"index\":1,\"delta\":{\"type\":\"text_delta\",\"text\":\"你好\"}}",
                "",
                "event: content_block_start",
                "data: {\"type\":\"content_block_start\",\"index\":2,\"content_block\":{\"type\":\"tool_use\",\"id\":\"toolu_1\",\"name\":\"search\"}}",
                "",
                "event: content_block_delta",
                "data: {\"type\":\"content_block_delta\",\"index\":2,\"delta\":{\"type\":\"input_json_delta\",\"partial_json\":\"{\\\"q\\\":\\\"oa\\\"}\"}}",
                "",
                "event: message_delta",
                "data: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"tool_use\"},\"usage\":{\"output_tokens\":9}}",
                "",
                "event: message_stop",
                "data: {\"type\":\"message_stop\"}",
                "");
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> key = new AtomicReference<>();
        HttpServer server = start("/v1/messages", 200, sse, body, key);
        AnthropicProtocol protocol = new AnthropicProtocol(new WorkAiGatewayProperties());
        List<String> deltas = new ArrayList<>();
        List<String> reasonings = new ArrayList<>();
        AtomicReference<WaUsage> usage = new AtomicReference<>();
        AtomicReference<String> done = new AtomicReference<>();
        WaStreamListener listener = new WaStreamListener() {
            @Override public void onDelta(String text) { deltas.add(text); }
            @Override public void onReasoning(String text) { reasonings.add(text); }
            @Override public void onUsage(WaUsage u) { usage.set(u); }
            @Override public void onDone(String finishReason) { done.set(finishReason); }
            @Override public boolean cancelled() { return false; }
        };
        try {
            List<ChatMessage> messages = List.of(
                    ChatMessage.system("你是助手"),
                    ChatMessage.user("查询 OA"));
            List<ToolSpec> tools = List.of(new ToolSpec("search", "检索", "{\"type\":\"object\",\"properties\":{\"q\":{\"type\":\"string\"}}}"));
            StreamResult result = protocol.stream(req(server.getAddress().getPort(), null), messages, tools,
                    256, 0.5, listener);
            assertEquals("你好", result.content());
            assertEquals("思考中", result.reasoning());
            assertEquals(1, result.toolCalls().size());
            ToolCall call = result.toolCalls().get(0);
            assertEquals("toolu_1", call.id());
            assertEquals("search", call.name());
            assertEquals("{\"q\":\"oa\"}", call.arguments());
            assertEquals(12, result.usage().promptTokens());
            assertEquals(9, result.usage().completionTokens());
            assertEquals("tool_use", result.finishReason());
            assertEquals(List.of("你好"), deltas);
            assertEquals(List.of("思考中"), reasonings);
            assertEquals(12, usage.get().promptTokens());
            assertEquals("tool_use", done.get());

            assertEquals("sk-ant-stub", key.get());
            com.fasterxml.jackson.databind.JsonNode payload = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(body.get());
            assertEquals("claude-sonnet-4", payload.path("model").asText());
            assertEquals("你是助手", payload.path("system").asText());
            assertEquals(256, payload.path("max_tokens").asInt());
            assertEquals("user", payload.path("messages").path(0).path("role").asText());
            assertEquals("search", payload.path("tools").path(0).path("name").asText());
            assertEquals("object", payload.path("tools").path(0).path("input_schema").path("type").asText());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void 可重试与不可重试状态码分类正确() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> key = new AtomicReference<>();
        HttpServer server = start("/v1/messages", 429, "{\"error\":{\"message\":\"rate limit\"}}", body, key);
        AnthropicProtocol protocol = new AnthropicProtocol(new WorkAiGatewayProperties());
        try {
            GatewayRetryableException retryable = assertThrows(GatewayRetryableException.class,
                    () -> protocol.stream(req(server.getAddress().getPort(), null), List.of(ChatMessage.user("hi")),
                            List.of(), 64, 0.3, null));
            assertEquals(429, retryable.statusCode());
        } finally {
            server.stop(0);
        }
        HttpServer bad = start("/v1/messages", 400, "{\"error\":{\"message\":\"invalid\"}}", body, key);
        try {
            WaChatException ex = assertThrows(WaChatException.class,
                    () -> protocol.stream(req(bad.getAddress().getPort(), null), List.of(ChatMessage.user("hi")),
                            List.of(), 64, 0.3, null));
            assertSame(WaErrorCode.AI_UPSTREAM_ERROR, ex.code());
        } finally {
            bad.stop(0);
        }
    }

    @Test
    void 不支持向量化时明确拒绝() {
        AnthropicProtocol protocol = new AnthropicProtocol(new WorkAiGatewayProperties());
        WaChatException ex = assertThrows(WaChatException.class,
                () -> protocol.embed(REQUEST, List.of("ping")));
        assertSame(WaErrorCode.AI_UPSTREAM_ERROR, ex.code());
        assertTrue(ex.getMessage().contains("向量化"));
    }
}
