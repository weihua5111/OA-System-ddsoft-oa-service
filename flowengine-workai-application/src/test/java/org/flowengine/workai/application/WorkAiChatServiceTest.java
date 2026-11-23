package org.flowengine.workai.application;

import org.flowengine.workai.application.cmd.WaChatCommand;
import org.flowengine.workai.application.service.WorkAiChatService;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaChatRole;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.WaChatProvider;
import org.flowengine.workai.domain.port.WaProviderCatalog;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 对话编排的合同测试（不联网，用假 provider 记录真实下发的消息数组）。
 *
 * <p>被证明的合同：
 * <ol>
 *   <li><b>多轮上下文不丢</b>：第二轮请求必须同时带上第一轮的用户话与助手回复 ——
 *       这正是 studio 那套「只拼 system+user」做不到的地方；</b>
 *   <li><b>顺序正确</b>：system 在最前、当前输入在最后，历史在中间按时间正序；</li>
 *   <li><b>超出预算时保留最近的上下文</b>（从头截断会让模型看不到上一轮约束）；</li>
 *   <li><b>未配置模型时明确报 AI_PROVIDER_UNCONFIGURED</b>，不静默回落；</li>
 *   <li><b>选了目录里没有的模型 → AI_INVALID_REQUEST</b>，避免「选了 A 用 B 回答」。</li>
 * </ol>
 */
@Tag("dev")
class WorkAiChatServiceTest {

    /** 记录实际下发的消息，模拟一次成功的流式回复 */
    private static final class RecordingProvider implements WaChatProvider {

        private final List<List<WaChatMessage>> calls = new ArrayList<>();

        @Override
        public void stream(WaProviderConfig config, List<WaChatMessage> messages, int maxOutputTokens,
                           WaStreamListener listener) {
            calls.add(List.copyOf(messages));
            listener.onDelta("收到");
            listener.onUsage(WaUsage.UNKNOWN);
            listener.onDone("stop");
        }
    }

    private static WaProviderConfig config(String modelKey) {
        return new WaProviderConfig("aliyun-dev", "阿里云百炼(兼容模式)", "OPENAI_COMPATIBLE",
                "https://example.invalid/compatible-mode/v1", "sk-test", modelKey, modelKey, 120, 4096);
    }

    private static WaProviderCatalog catalog(WaProviderConfig... configs) {
        List<WaProviderConfig> all = List.of(configs);
        return new WaProviderCatalog() {
            @Override
            public List<WaProviderConfig> listEnabled() {
                return all;
            }

            @Override
            public Optional<WaProviderConfig> findByProviderKey(String providerKey) {
                return all.stream().filter(c -> c.providerKey().equals(providerKey)).findFirst();
            }
        };
    }

    private static WorkAiChatService service(WaProviderCatalog catalog, WaChatProvider provider) {
        WorkAiChatService service = new WorkAiChatService(catalog, provider);
        ReflectionTestUtils.setField(service, "systemPrompt", "你是办公助手");
        ReflectionTestUtils.setField(service, "historyMaxMessages", 20);
        ReflectionTestUtils.setField(service, "inputMaxChars", 24000);
        return service;
    }

    @Test
    void 第二轮请求必须带上第一轮的用户话与助手回复() {
        RecordingProvider provider = new RecordingProvider();
        WorkAiChatService service = service(catalog(config("qwen3.8-flash")), provider);

        List<WaChatMessage> history = List.of(
                WaChatMessage.user("帮我梳理运维工具的功能模块"),
                WaChatMessage.assistant("建议先做服务器监控与告警通知两个模块")
        );
        service.chatStream(new WaChatCommand(null, "qwen3.8-flash", "那监控哪些指标？", history, null),
                new SilentListener());

        assertEquals(1, provider.calls.size());
        List<WaChatMessage> sent = provider.calls.get(0);
        assertEquals(4, sent.size(), "system + 两轮历史 + 当前输入");
        assertEquals(WaChatRole.SYSTEM, sent.get(0).role());
        assertTrue(sent.get(0).content().contains("办公助手"));
        assertEquals("帮我梳理运维工具的功能模块", sent.get(1).content());
        assertEquals(WaChatRole.ASSISTANT, sent.get(2).role());
        assertEquals("那监控哪些指标？", sent.get(3).content());
    }

    @Test
    void 历史超预算时保留最近的消息而不是最早的() {
        RecordingProvider provider = new RecordingProvider();
        WorkAiChatService service = service(catalog(config("qwen3.8-flash")), provider);
        // 总字符预算 20 = system(6) + 当前输入(2) + 历史(12)，只够留下最近那一句 8 字
        ReflectionTestUtils.setField(service, "inputMaxChars", 20);

        List<WaChatMessage> history = new ArrayList<>();
        history.add(WaChatMessage.user("很早以前的一句话"));
        history.add(WaChatMessage.assistant("很早以前的回复"));
        history.add(WaChatMessage.user("上一轮刚说的约束"));

        service.chatStream(new WaChatCommand(null, "qwen3.8-flash", "继续", history, null), new SilentListener());

        List<WaChatMessage> sent = provider.calls.get(0);
        assertTrue(sent.stream().anyMatch(m -> "上一轮刚说的约束".equals(m.content())),
                "最近的上下文必须保留：" + sent);
        assertTrue(sent.stream().noneMatch(m -> "很早以前的一句话".equals(m.content())),
                "超出字符预算的最早消息应被裁掉：" + sent);
    }

    @Test
    void 未配置任何模型时报明确错误码() {
        WorkAiChatService service = service(catalog(), new RecordingProvider());
        WaChatException error = assertThrows(WaChatException.class,
                () -> service.chatStream(new WaChatCommand(null, null, "你好", List.of(), null), new SilentListener()));
        assertSame(WaErrorCode.AI_PROVIDER_UNCONFIGURED, error.code());
    }

    @Test
    void 空输入被拒绝() {
        WorkAiChatService service = service(catalog(config("qwen3.8-flash")), new RecordingProvider());
        WaChatException error = assertThrows(WaChatException.class,
                () -> service.chatStream(new WaChatCommand(null, null, "   ", List.of(), null), new SilentListener()));
        assertSame(WaErrorCode.AI_INVALID_REQUEST, error.code());
    }

    @Test
    void 单条消息超过字符预算被拒绝而不是转给上游() {
        RecordingProvider provider = new RecordingProvider();
        WorkAiChatService service = service(catalog(config("qwen3.8-flash")), provider);
        ReflectionTestUtils.setField(service, "inputMaxChars", 10);

        WaChatException error = assertThrows(WaChatException.class,
                () -> service.chatStream(new WaChatCommand(null, null, "一二三四五六七八九十十一", List.of(), null),
                        new SilentListener()));

        assertSame(WaErrorCode.AI_INVALID_REQUEST, error.code());
        assertTrue(provider.calls.isEmpty(), "超长输入不应打到上游");
    }

    @Test
    void 目录里没有的模型名被拒绝而不是静默回落() {
        WorkAiChatService service = service(catalog(config("qwen3.8-flash")), new RecordingProvider());
        WaChatException error = assertThrows(WaChatException.class,
                () -> service.chatStream(new WaChatCommand(null, "gpt-not-exist", "你好", List.of(), null),
                        new SilentListener()));
        assertSame(WaErrorCode.AI_INVALID_REQUEST, error.code());
    }

    private static final class SilentListener implements WaStreamListener {
        @Override
        public void onDelta(String text) {
        }

        @Override
        public void onUsage(WaUsage usage) {
        }

        @Override
        public void onDone(String finishReason) {
        }

        @Override
        public boolean cancelled() {
            return false;
        }
    }
}
