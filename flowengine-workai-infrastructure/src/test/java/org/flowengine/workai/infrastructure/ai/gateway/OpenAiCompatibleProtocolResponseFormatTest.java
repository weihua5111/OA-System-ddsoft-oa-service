package org.flowengine.workai.infrastructure.ai.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua（STUDIO-AI-07）：OpenAI 兼容协议 response_format 与多模态消息单测（本地 HttpServer 桩，不联网）。
 */
@Tag("local")
class OpenAiCompatibleProtocolResponseFormatTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SSE = String.join("\n",
            "data: {\"choices\":[{\"delta\":{\"content\":\"ok\"}}],\"usage\":{\"prompt_tokens\":2,\"completion_tokens\":3}}",
            "",
            "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}",
            "",
            "data: [DONE]",
            "");

    private static HttpServer start(AtomicReference<String> capturedBody) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = SSE.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        return server;
    }

    private static OpenAiCompatibleProtocol protocol() {
        return new OpenAiCompatibleProtocol(new WorkAiGatewayProperties());
    }

    @Test
    void legacyRequestWithoutResponseFormatKeepsRequestShapeUnchanged() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = start(body);
        try {
            ProtocolRequest request = new ProtocolRequest("OPENAI_COMPATIBLE",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "sk-stub", "stub-model", 5000);
            StreamResult result = protocol().stream(request,
                    List.of(ChatMessage.user("你好")), List.of(), 128, 0.2, null);

            assertEquals("ok", result.content());
            assertEquals("stop", result.finishReason());
            JsonNode json = MAPPER.readTree(body.get());
            assertFalse(json.has("response_format"), "未指定 responseFormat 时不得下发 response_format");
            assertEquals("stub-model", json.path("model").asText());
            assertTrue(json.path("stream").asBoolean());
            assertEquals("你好", json.path("messages").path(0).path("content").asText());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void jsonObjectResponseFormatIsSentWhenRequested() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = start(body);
        try {
            ProtocolRequest request = new ProtocolRequest("OPENAI_COMPATIBLE",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "sk-stub", "stub-model",
                    5000, "json_object", null);
            protocol().stream(request, List.of(ChatMessage.user("输出 JSON")), List.of(), 128, 0.0, null);

            JsonNode json = MAPPER.readTree(body.get());
            assertEquals("json_object", json.path("response_format").path("type").asText());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void jsonSchemaResponseFormatCarriesSchemaObject() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = start(body);
        try {
            String schema = "{\"type\":\"object\",\"properties\":{\"answer\":{\"type\":\"string\"}},\"required\":[\"answer\"]}";
            ProtocolRequest request = new ProtocolRequest("OPENAI_COMPATIBLE",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "sk-stub", "stub-model",
                    5000, "JSON_SCHEMA", schema);
            protocol().stream(request, List.of(ChatMessage.user("结构化输出")), List.of(), 128, 0.0, null);

            JsonNode rf = MAPPER.readTree(body.get()).path("response_format");
            assertEquals("json_schema", rf.path("type").asText());
            assertEquals("response", rf.path("json_schema").path("name").asText());
            assertEquals("object", rf.path("json_schema").path("schema").path("type").asText());
            assertTrue(rf.path("json_schema").path("schema").path("properties").has("answer"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void invalidResponseFormatOrMissingSchemaFailsFastWithInvalidRequest() {
        String base = "http://127.0.0.1:1/v1";
        ProtocolRequest badFormat = new ProtocolRequest("OPENAI_COMPATIBLE", base, "sk-stub", "stub-model",
                1000, "yaml", null);
        WaChatException e1 = assertThrows(WaChatException.class,
                () -> protocol().stream(badFormat, List.of(ChatMessage.user("hi")), List.of(), 32, 0.0, null));
        assertEquals(WaErrorCode.AI_INVALID_REQUEST, e1.code());

        ProtocolRequest missingSchema = new ProtocolRequest("OPENAI_COMPATIBLE", base, "sk-stub", "stub-model",
                1000, "json_schema", null);
        WaChatException e2 = assertThrows(WaChatException.class,
                () -> protocol().stream(missingSchema, List.of(ChatMessage.user("hi")), List.of(), 32, 0.0, null));
        assertEquals(WaErrorCode.AI_INVALID_REQUEST, e2.code());
    }

    @Test
    void multimodalUserMessageStillEmitsTextAndImageUrlParts() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = start(body);
        try {
            ProtocolRequest request = new ProtocolRequest("OPENAI_COMPATIBLE",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "sk-stub", "stub-model",
                    5000, "json_object", null);
            protocol().stream(request,
                    List.of(ChatMessage.user("描述这张图片", List.of("data:image/png;base64,AAAA"))),
                    List.of(), 128, 0.0, null);

            JsonNode content = MAPPER.readTree(body.get()).path("messages").path(0).path("content");
            assertTrue(content.isArray());
            assertEquals("text", content.path(0).path("type").asText());
            assertEquals("描述这张图片", content.path(0).path("text").asText());
            assertEquals("image_url", content.path(1).path("type").asText());
            assertEquals("data:image/png;base64,AAAA", content.path(1).path("image_url").path("url").asText());
        } finally {
            server.stop(0);
        }
    }
}
