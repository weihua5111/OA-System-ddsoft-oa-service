package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.generation.GenerationIntent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 确定性 Plan 阶段：从用户需求与意图推导页面原型、分区、组件计划、数据需求、假设与待澄清问题。
 * 不调用模型（Plan 仅作编排蓝图与 SSE plan 事件载荷）；后续若引入 LLM 规划由编排器替换本步骤。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public final class GenerationPlanBuilder {

    private GenerationPlanBuilder() {
    }

    /** plan 事件载荷：固定六键 archetype / sections / components / dataNeeds / assumptions / questions。 */
    public static Map<String, Object> build(String prompt, GenerationIntent intent, boolean hasExistingPage) {
        String text = prompt == null ? "" : prompt.toLowerCase(Locale.ROOT);
        String archetype = archetype(text);
        List<String> sections = new ArrayList<>();
        List<String> components = new ArrayList<>();
        List<String> dataNeeds = new ArrayList<>();
        switch (archetype) {
            case "list" -> {
                sections.addAll(List.of("header", "filter", "content"));
                components.addAll(List.of("text", "input", "button", "table"));
                dataNeeds.addAll(List.of("rows", "columns"));
            }
            case "form" -> {
                sections.addAll(List.of("header", "form", "actions"));
                components.addAll(List.of("text", "input", "select", "button"));
                dataNeeds.add("formFields");
            }
            case "dashboard" -> {
                sections.addAll(List.of("header", "metrics", "charts"));
                components.addAll(List.of("text", "rect", "table", "card"));
                dataNeeds.addAll(List.of("metrics", "datasets"));
            }
            case "detail" -> {
                sections.addAll(List.of("header", "summary", "content"));
                components.addAll(List.of("text", "card", "table", "button"));
                dataNeeds.add("record");
            }
            default -> {
                sections.addAll(List.of("header", "content"));
                components.addAll(List.of("text", "button", "rect"));
                dataNeeds.add("content");
            }
        }
        List<String> assumptions = new ArrayList<>();
        assumptions.add("生成结果仅保存为草稿，应用仍需人工确认并经受治理 Action 写页面");
        assumptions.add("节点数上限 " + GenerationOutputParser.MAX_NODES + "，坐标与尺寸必须为正数");
        assumptions.add(hasExistingPage ? "按整页替换语义对比现有页面节点" : "无绑定页面，仅产出编译校验后的节点");
        List<String> questions = new ArrayList<>();
        if (intent == GenerationIntent.CLONE_IMAGE || intent == GenerationIntent.CLONE_URL) {
            assumptions.add("视觉复刻的 SIR/visual_diff 迭代不在文本流内执行");
        }
        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("archetype", archetype);
        plan.put("sections", sections);
        plan.put("components", components);
        plan.put("dataNeeds", dataNeeds);
        plan.put("assumptions", assumptions);
        plan.put("questions", questions);
        return plan;
    }

    private static String archetype(String text) {
        if (containsAny(text, "列表", "表格", "管理", "list", "table")) {
            return "list";
        }
        if (containsAny(text, "登录", "注册", "表单", "form", "login")) {
            return "form";
        }
        if (containsAny(text, "看板", "仪表盘", "统计", "dashboard", "chart", "报表")) {
            return "dashboard";
        }
        if (containsAny(text, "详情", "detail", "profile", "个人中心")) {
            return "detail";
        }
        return "page";
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
