package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * STUDIO-AI-11-WP2：修复轮错误回喂载体（可输出 JSON 结构化 driver 或提示词文本给上层编排器/模型驱动）。
 * <p>只包含校验问题与修复约束，不含密钥或敏感原文；候选文档通过 {@link #candidate()} 单独访问。
 * 20261227-chenweihua
 */
public record RepairFeedback(
        int round,
        int maxRounds,
        JsonNode candidate,
        List<StudioAiValidationIssue> errors,
        String instruction
) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 默认修复指令：只允许修正结构/属性/引用/安全违规，不得放宽白名单。 */
    public static final String DEFAULT_INSTRUCTION =
            "你正在修复 AI 生成的 Studio UI Document v2 草案。只返回修正后的完整 JSON 草案（与原输入同形），"
                    + "禁止输出解释文字/代码块/HTML/脚本；不得放宽 Catalog 与安全白名单："
                    + "type 必须是 Catalog 中 generatable 的类型，props 必须符合 Catalog propsSchema 类型/枚举/必填，"
                    + "禁止脚本与不安全 URL，ECharts option 仅允许白名单字段，"
                    + "autoLayout 子节点不要写绝对 left/top，节点坐标有限非负且宽高大于 0，文案与节点数在限制内。";

    public RepairFeedback {
        errors = errors == null ? List.of() : List.copyOf(errors);
        instruction = instruction == null || instruction.isBlank() ? DEFAULT_INSTRUCTION : instruction;
    }

    /** 结构化 driver（供上层编排器记录/传入模型驱动）：round/maxRounds/errors/instruction。 */
    public ObjectNode toDriverJson() {
        ObjectNode driver = MAPPER.createObjectNode();
        driver.put("round", round);
        driver.put("maxRounds", maxRounds);
        driver.put("instruction", instruction);
        ArrayNode errorArray = driver.putArray("errors");
        for (StudioAiValidationIssue issue : errors) {
            ObjectNode item = errorArray.addObject();
            item.put("path", issue.path());
            item.put("code", issue.code());
            item.put("message", issue.message());
            if (issue.hint() != null) {
                item.put("hint", issue.hint());
            }
            item.put("severity", issue.severity());
            if (issue.category() != null) {
                item.put("category", issue.category().name());
            }
        }
        return driver;
    }

    /** 纯文本错误回喂（压缩、确定性，便于直接拼入提示词）。 */
    public String toPromptText() {
        StringBuilder builder = new StringBuilder();
        builder.append(instruction).append('\n');
        builder.append("第 ").append(round).append('/').append(maxRounds).append(" 轮修复，需修正以下 ")
                .append(errors.size()).append(" 个错误：\n");
        for (StudioAiValidationIssue issue : errors) {
            builder.append("- [").append(issue.path()).append("] ").append(issue.code())
                    .append(": ").append(issue.message());
            if (issue.hint() != null && !issue.hint().isBlank()) {
                builder.append("（建议: ").append(issue.hint()).append("）");
            }
            builder.append('\n');
        }
        return builder.toString();
    }

    /** SSE v2 repair 事件 data：{ round, errors: [ ... ] }。 */
    public Map<String, Object> toRepairEventData() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("round", round);
        data.put("errors", errors.stream().map(StudioAiValidationIssue::toEventMap).toList());
        return data;
    }
}
