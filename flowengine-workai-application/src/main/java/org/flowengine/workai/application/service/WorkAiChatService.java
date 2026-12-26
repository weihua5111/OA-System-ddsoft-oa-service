package org.flowengine.workai.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workai.application.cmd.WaChatCommand;
import org.flowengine.workai.application.dto.WaModelView;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaProviderConfig;
import org.flowengine.workai.domain.port.PromptResolvePort;
import org.flowengine.workai.domain.port.WaChatProvider;
import org.flowengine.workai.domain.port.WaProviderCatalog;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 对话编排：选模型 → 拼上下文 → 交给供应商端口。
 *
 * <p>三件事刻意都留在这里而不是散进 Controller：
 * 上下文裁剪与系统提示词属于业务规则（换模型不该重写），
 * Controller 只负责把 HTTP/SSE 语义翻译成一次调用。
 *
 * <p>调优参数用 {@code @Value} 直接读，而不是注入 infrastructure 的配置类 ——
 * 应用层依赖基础设施类型会被分层门禁判违规（R4），这不是洁癖：
 * 一旦依赖了，配置类改名就会连带改应用层。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkAiChatService {

    /** D1-12-02：系统提示词注册编码；无已发布版本时回落到 flowengine.workai.system-prompt 配置。 */
    private static final String PROMPT_CODE_CHAT_SYSTEM = "workai.chat.system";

    private final WaProviderCatalog providerCatalog;
    private final WaChatProvider chatProvider;

    /** D1-12-02 Prompt/Skill 解析 SPI（非 final 以保持既有单测构造签名；缺失时安全回落配置提示词）。 */
    @Autowired(required = false)
    private ObjectProvider<PromptResolvePort> promptResolveProvider;

    @Value("${flowengine.workai.system-prompt:}")
    private String systemPrompt;

    @Value("${flowengine.workai.history-max-messages:20}")
    private int historyMaxMessages;

    @Value("${flowengine.workai.input-max-chars:24000}")
    private int inputMaxChars;

    /** 可用模型列表（未配置齐全时为空列表，前端据此提示去后台配置） */
    public List<WaModelView> listModels() {
        return providerCatalog.listEnabled().stream()
                .map(config -> new WaModelView(
                        config.modelId(),
                        config.modelLabel(),
                        config.providerKey(),
                        config.displayName(),
                        config.modelKey(),
                        true))
                .toList();
    }

    /**
     * 执行一次流式对话。
     *
     * <p>失败路径全部以 {@link WaChatException} 抛出（携带错误码），
     * 由接口层翻译成 SSE 的 error 事件；这里不打印用户输入内容，
     * 办公文本可能含敏感信息，日志只记长度与模型名。
     */
    public void chatStream(WaChatCommand command, WaStreamListener listener) {
        if (command == null || command.content() == null || command.content().isBlank()) {
            throw WaChatException.invalidRequest("消息内容不能为空");
        }
        // 超长单条消息在入口就拦：直接转给上游只会换来一个 400/413，
        // 用户看到的是「模型服务异常」，其实原因是自己粘了整份文档进来。
        // 预算配成 0 视为「不限制」，此时只受上游自身限制约束。
        if (inputMaxChars > 0 && command.content().length() > inputMaxChars) {
            throw WaChatException.invalidRequest("单条消息过长（" + command.content().length()
                    + " 字符，上限 " + inputMaxChars + "），请分段发送或改用附件");
        }
        WaProviderConfig config = resolveProvider(command);
        List<WaChatMessage> messages = buildMessages(command);
        log.debug("[WorkAi] 开始对话，模型={}，消息条数={}，输入字符={}",
                config.modelKey(), messages.size(), command.content().length());
        chatProvider.stream(config, messages, config.maxOutputTokens(), listener);
    }

    /**
     * 选连接：先按「供应商键:模型名」精确匹配，再退化到供应商默认模型，最后取目录第一个。
     *
     * <p>找不到就报错而不是静默回落 —— 用户选了 A 模型却用 B 模型回答，
     * 比直接报「该模型不可用」更难排查。
     */
    private WaProviderConfig resolveProvider(WaChatCommand command) {
        List<WaProviderConfig> available = providerCatalog.listEnabled();
        if (available.isEmpty()) {
            throw WaChatException.providerUnconfigured();
        }
        if (command.modelKey() != null && !command.modelKey().isBlank()) {
            String providerKey = command.providerKey() == null ? "" : command.providerKey().trim();
            return available.stream()
                    .filter(config -> command.modelKey().trim().equals(config.modelKey()))
                    .filter(config -> providerKey.isEmpty() || providerKey.equals(config.providerKey()))
                    .findFirst()
                    .orElseThrow(() -> WaChatException.invalidRequest("所选模型不可用：" + command.modelKey()
                            + "，请刷新模型列表后重试"));
        }
        if (command.providerKey() != null && !command.providerKey().isBlank()) {
            return providerCatalog.findByProviderKey(command.providerKey().trim())
                    .orElseThrow(WaChatException::providerUnconfigured);
        }
        return available.get(0);
    }

    /**
     * 组装消息数组：system（+ 技能提示） → 裁剪后的历史 → 当前输入。
     *
     * <p>裁剪从「最近的一条」往前取，保证连续性：按时间正序从头截断会让模型
     * 看到最早的寒暄却看不到上一轮刚说的约束，比超长更容易答错。
     */
    private List<WaChatMessage> buildMessages(WaChatCommand command) {
        List<WaChatMessage> result = new ArrayList<>();
        String system = resolveSystemPrompt(command);
        if (!system.isEmpty()) {
            StringBuilder withSkill = new StringBuilder(system);
            if (command.skillLabel() != null && !command.skillLabel().isBlank()) {
                withSkill.append("\n当前使用技能：").append(command.skillLabel().trim())
                        .append("（请围绕该技能的场景作答）");
            }
            result.add(WaChatMessage.system(withSkill.toString()));
        }

        WaChatMessage current = WaChatMessage.user(command.content());
        int budget = Math.max(0, inputMaxChars - (system.isEmpty() ? 0 : system.length()) - current.charLength());

        List<WaChatMessage> history = command.history() == null ? List.of() : command.history();
        List<WaChatMessage> kept = new ArrayList<>();
        int keptChars = 0;
        for (int i = history.size() - 1; i >= 0; i--) {
            WaChatMessage message = history.get(i);
            if (message == null || message.content().isBlank()) {
                continue;
            }
            if (kept.size() >= Math.max(1, historyMaxMessages)) {
                break;
            }
            if (keptChars + message.charLength() > budget) {
                break;
            }
            keptChars += message.charLength();
            kept.add(0, message);
        }
        result.addAll(kept);
        result.add(current);
        return result;
    }

    /**
     * D1-12-02：优先解析已发布（ACTIVE/GRAY）Prompt；无已发布版本/解析器缺失时
     * 安全回落到 {@code flowengine.workai.system-prompt} 配置，并在日志如实标注回落。
     * 解析成功时 system 侧已把 version/checksum 写入 sys_ops_action_event(prompt.resolve) 追踪。
     */
    private String resolveSystemPrompt(WaChatCommand command) {
        PromptResolvePort resolver = promptResolveProvider == null ? null : promptResolveProvider.getIfAvailable();
        String fallbackReason = resolver == null ? "prompt_resolver_unavailable" : "no_published_prompt";
        if (resolver != null) {
            String bucketKey = "wa:" + (command.providerKey() == null ? "" : command.providerKey())
                    + ":" + (command.modelKey() == null ? "" : command.modelKey());
            try {
                Map<String, Object> resolved = resolver.resolve(null, PROMPT_CODE_CHAT_SYSTEM, bucketKey);
                Object contentObj = resolved == null ? null : resolved.get("content");
                String content = contentObj == null ? null : String.valueOf(contentObj);
                if (content != null && !content.isBlank()) {
                    log.debug("[WorkAi] prompt 解析命中注册中心，code={} version={} checksum={} source={}",
                            PROMPT_CODE_CHAT_SYSTEM, resolved.get("version"), resolved.get("checksum"),
                            resolved.get("source"));
                    return content.trim();
                }
            } catch (RuntimeException e) {
                fallbackReason = "prompt_resolve_error";
            }
        }
        String configured = systemPrompt == null ? "" : systemPrompt.trim();
        log.info("[WorkAi] prompt 回落默认配置提示词：code={} fallback=true reason={}",
                PROMPT_CODE_CHAT_SYSTEM, fallbackReason);
        return configured;
    }
}
