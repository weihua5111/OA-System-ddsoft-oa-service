package org.flowengine.studio.application.ai.context;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 提示词侧 JSON 输出约束组装器：把版本化模板 {@code studio.generation.json-constraint}
 * 渲染后注入 system prompt，明确 {@code {"nodes":[...]}} 结构摘要、禁止 markdown 围栏与解释文本、
 * 节点字段白名单，并注明解析失败（INVALID_JSON 等）走修复轮兜底（配合 AI-07 responseFormat 缺位场景）。
 * <p>
 * 返回结果只含模板 id/version/sha 前缀用于可追溯，不返回模板全文到日志。
 * 20261227-chenweihua STUDIO-AI-13 WP2
 */
@Component
public class JsonOutputConstraintAssembler {

    public static final String JSON_CONSTRAINT_PROMPT_ID = "studio.generation.json-constraint";
    /** 与 {@code GenerationOutputParser.MAX_NODES} 对齐的默认节点数上限（集成方按实际解析器上限传入）。 */
    public static final int DEFAULT_MAX_NODES = 80;
    public static final String FALLBACK_NOTE =
            "输出解析失败（非法 JSON/缺 nodes）由 GenerationOutputParser 归一为 INVALID_JSON 校验问题并进入修复轮"
                    + "（repair 提示词回喂错误与上次输出），不静默丢弃；修复轮上限 2 次。";

    /** 注入结果：追加约束后的 system prompt + 可追溯模板标识 + 兜底说明。 */
    public record ConstraintInjection(
            String prompt,
            String templateId,
            String version,
            String shaPrefix,
            String fallbackNote
    ) {
    }

    private final PromptVersionRegistry registry;

    @Autowired
    public JsonOutputConstraintAssembler(PromptVersionRegistry registry) {
        this.registry = registry;
    }

    /** 使用默认节点上限注入 JSON 输出约束。 */
    public ConstraintInjection inject(String systemPrompt) {
        return inject(systemPrompt, DEFAULT_MAX_NODES);
    }

    public ConstraintInjection inject(String systemPrompt, int maxNodes) {
        PromptVersionRegistry.PromptVersion prompt = registry.require(JSON_CONSTRAINT_PROMPT_ID);
        String rendered = registry.render(JSON_CONSTRAINT_PROMPT_ID,
                Map.of("maxNodes", String.valueOf(Math.max(1, maxNodes))));
        String base = systemPrompt == null ? "" : systemPrompt.stripTrailing();
        String combined = base.isEmpty() ? rendered : base + "\n\n" + rendered;
        return new ConstraintInjection(combined, prompt.id(), prompt.version(), prompt.shortSha(), FALLBACK_NOTE);
    }

    /** 仅渲染约束文本（不含 system prompt 原文）。 */
    public String constraintText(int maxNodes) {
        return registry.render(JSON_CONSTRAINT_PROMPT_ID,
                Map.of("maxNodes", String.valueOf(Math.max(1, maxNodes))));
    }
}
