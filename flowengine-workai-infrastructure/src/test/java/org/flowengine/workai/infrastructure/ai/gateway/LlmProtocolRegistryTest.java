package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.List;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.port.AiLlmGateway.ChatMessage;
import org.flowengine.workai.domain.port.AiLlmGateway.StreamResult;
import org.flowengine.workai.domain.port.AiLlmGateway.ToolSpec;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 协议注册表回归：页面/存量数据里的 provider.type = OPENAI 与协议实现的 OPENAI_COMPATIBLE
 * 必须解析到同一个实现（修复前连接测试报「暂不支持的模型协议：OPENAI」）。
 */
@Tag("dev")
@Tag("local")
class LlmProtocolRegistryTest {

    private static final class FakeProtocol implements LlmProtocol {
        @Override
        public String type() {
            return "OPENAI_COMPATIBLE";
        }

        @Override
        public StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                                   int maxTokens, Double temperature, WaStreamListener listener) {
            return null;
        }

        @Override
        public List<List<Float>> embed(ProtocolRequest request, List<String> inputs) {
            return List.of();
        }
    }

    @Test
    void openAiAliasResolvesToOpenAiCompatibleProtocol() {
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(new FakeProtocol()));
        LlmProtocol canonical = registry.resolve("OPENAI_COMPATIBLE");
        assertNotNull(canonical);
        assertSame(canonical, registry.resolve("OPENAI"));
        assertSame(canonical, registry.resolve("openai"));
        assertSame(canonical, registry.resolve("  OPENAI  "));
        assertSame(canonical, registry.resolve(null));
        assertSame(canonical, registry.resolve(""));
    }

    @Test
    void unknownProtocolIsStillRejectedExplicitly() {
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(new FakeProtocol()));
        WaChatException ex = assertThrows(WaChatException.class, () -> registry.resolve("FOO_BAR"));
        assertNotNull(ex.getMessage());
    }

    @Test
    void anthropicMessagesAliasResolvesToAnthropicProtocol() {
        LlmProtocol anthropic = new LlmProtocol() {
            @Override
            public String type() {
                return "ANTHROPIC";
            }

            @Override
            public StreamResult stream(ProtocolRequest request, List<ChatMessage> messages, List<ToolSpec> tools,
                                       int maxTokens, Double temperature, WaStreamListener listener) {
                return null;
            }

            @Override
            public List<List<Float>> embed(ProtocolRequest request, List<String> inputs) {
                return List.of();
            }
        };
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(new FakeProtocol(), anthropic));
        assertSame(anthropic, registry.resolve("ANTHROPIC"));
        assertSame(anthropic, registry.resolve("anthropic"));
        assertSame(anthropic, registry.resolve("ANTHROPIC_MESSAGES"));
        assertNotNull(registry.supportedTypes());
    }
}
