package org.flowengine.workai.application;

import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.flowengine.workai.infrastructure.ai.WaOpenAiCompatibleChatProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 真实上游联调测试（只在注入了开发凭证时运行）。
 *
 * <p><b>为什么用环境变量而不是写死</b>：Key 不进仓库是既定纪律。
 * 未设置 {@code WORKAI_AI_BASE_URL} / {@code WORKAI_AI_API_KEY} 时整条用例自动跳过，
 * CI 上不会因为缺少凭证而红。
 *
 * <p>证明的不是「HTTP 200」，而是「我们的适配器能把上游的 SSE 增量拼成完整回复」——
 * 用 curl 只能证明上游通，证明不了解析正确。
 */
@Tag("dev")
@EnabledIfEnvironmentVariable(named = "WORKAI_AI_BASE_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "WORKAI_AI_API_KEY", matches = ".+")
@EnabledIfEnvironmentVariable(named = "WORKAI_AI_MODEL", matches = ".+")
class WaOpenAiCompatibleChatProviderLiveTest {

    @Test
    void 真实模型能流式返回内容并给出结束与用量() {
        WaProviderConfig config = new WaProviderConfig(
                env("WORKAI_AI_PROVIDER_KEY", "aliyun-dev"),
                "live-test",
                "OPENAI_COMPATIBLE",
                env("WORKAI_AI_BASE_URL", ""),
                env("WORKAI_AI_API_KEY", ""),
                env("WORKAI_AI_MODEL", ""),
                "live-test",
                Integer.parseInt(env("WORKAI_AI_TIMEOUT_SECONDS", "120")),
                Integer.parseInt(env("WORKAI_AI_MAX_OUTPUT_TOKENS", "512")));

        List<String> deltas = new ArrayList<>();
        List<WaUsage> usages = new ArrayList<>();
        List<String> finishes = new ArrayList<>();

        new WaOpenAiCompatibleChatProvider().stream(config,
                List.of(WaChatMessage.system("只输出两个字，不要任何解释"),
                        WaChatMessage.user("请回复：可用")),
                64,
                new WaStreamListener() {
                    @Override
                    public void onDelta(String text) {
                        deltas.add(text);
                    }

                    @Override
                    public void onUsage(WaUsage usage) {
                        usages.add(usage);
                    }

                    @Override
                    public void onDone(String finishReason) {
                        finishes.add(finishReason);
                    }

                    @Override
                    public boolean cancelled() {
                        return false;
                    }
                });

        String assembled = String.join("", deltas);
        System.out.println("[live] 增量帧数=" + deltas.size() + "，拼接结果=" + assembled
                + "，usage=" + usages);
        assertFalse(deltas.isEmpty(), "上游应当返回至少一个增量帧");
        assertFalse(assembled.isBlank(), "拼接后的回复不应为空");
        assertTrue(usages.size() == 1, "结束时应回调一次用量");
        assertNotNull(usages.get(0));
        assertTrue(finishes.size() == 1, "结束时应回调一次 done");
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
