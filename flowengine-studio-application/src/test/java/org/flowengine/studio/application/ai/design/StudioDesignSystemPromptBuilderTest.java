package org.flowengine.studio.application.ai.design;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 设计系统 prompt 确定性裁剪单测：预算、token/主题/规则覆盖与禁用硬编码。 */
@Tag("local")
class StudioDesignSystemPromptBuilderTest {

    private final StudioDesignSystem system = StudioDesignSystemLoader.shared();
    private final StudioDesignSystemPromptBuilder builder = new StudioDesignSystemPromptBuilder();

    @Test
    void defaultPromptIsDeterministicWithinBudgetAndContainsTokensThemesRulesAndPresets() {
        String first = builder.trim(system, StudioDesignSystemPromptBuilder.DEFAULT_BUDGET_CHARS);
        String second = builder.trim(system, StudioDesignSystemPromptBuilder.DEFAULT_BUDGET_CHARS);
        assertEquals(first, second, "同一输入两次裁剪结果必须完全一致");
        assertEquals(system.promptSummary(), first);
        assertEquals(builder.promptSummary(system), first);
        assertTrue(first.length() <= StudioDesignSystemPromptBuilder.DEFAULT_BUDGET_CHARS,
                "裁剪结果不应超过预算: " + first.length());

        // 表头 + token 摘要（颜色/圆角/间距/字体与文本样式）
        assertTrue(first.contains("studio.design-system/v1"));
        assertTrue(first.contains("tok_accent"));
        assertTrue(first.contains("color/bg/default"));
        assertTrue(first.contains("light=#ffffff"));
        assertTrue(first.contains("dark=#1e1e1e"));
        assertTrue(first.contains("tok_radius_md"));
        assertTrue(first.contains("radius/md"));
        assertTrue(first.contains("tok_spacing_base"));
        assertTrue(first.contains("默认字体=system-ui"));
        assertTrue(first.contains("默认字号=14"));
        assertTrue(first.contains("项目文本样式="));
        assertTrue(first.contains("语义别名："));
        assertTrue(first.contains("background→color/bg/default"));

        // light/dark 主题约束 + 生成规则
        assertTrue(first.contains("light/dark"));
        assertTrue(first.contains("WCAG AA"));
        assertTrue(first.contains("禁止随意写死颜色"));
        assertTrue(first.contains("tokenBindings.fillTokenId"));
        assertTrue(first.contains("仅当用户明确要求写死颜色"));
        assertTrue(first.contains("props.tokenException=true"));
        assertTrue(first.contains("props.tokenExceptionReason"));

        // UI Preset 可选项
        assertTrue(first.contains("UI Preset 可选项"));
        assertTrue(first.contains("btn-primary"));
        assertTrue(first.contains("主按钮"));
        assertTrue(first.contains("tabs-line"));

        // 排序稳定：color → radius → spacing；preset 按前端组顺序
        int firstColor = first.indexOf("- color |");
        int firstRadius = first.indexOf("- radius |");
        int firstSpacing = first.indexOf("- spacing |");
        assertTrue(firstColor >= 0 && firstRadius > firstColor && firstSpacing > firstRadius,
                "token 应按 color→radius→spacing 排序");
        assertTrue(first.indexOf("btn-primary") < first.indexOf("tabs-line"));
    }

    @Test
    void rulesProhibitHardcodedColorsWithExplicitExceptionOnly() {
        String prompt = builder.trim(system, StudioDesignSystemPromptBuilder.DEFAULT_BUDGET_CHARS);
        assertTrue(prompt.contains("不得绕过 token 硬编码颜色"));
        assertTrue(prompt.contains("禁止随意写死颜色"));
        assertTrue(prompt.contains("仅当用户明确要求写死颜色时可使用字面颜色"));
        assertTrue(prompt.contains("必须在对应节点 props.tokenException=true"));
        // 不包含鼓励硬编码颜色的措辞
        for (String banned : List.of("可以随意写死", "直接写死颜色即可", "无需使用 token", "忽略 token")) {
            assertFalse(prompt.contains(banned), "提示词不得鼓励硬编码颜色: " + banned);
        }
    }

    @Test
    void smallBudgetTruncatesStablyWithRemainingNote() {
        int budget = 1000;
        String small = builder.trim(system, budget);
        assertEquals(small, builder.trim(system, budget), "截断结果必须稳定");
        assertTrue(small.length() <= budget, "截断结果不得超预算: " + small.length());
        assertTrue(small.contains("已裁剪：仅列出"), "超预算时应注明已裁剪");
        int total = system.tokens().size();
        assertTrue(small.contains("/" + total + " 个 token"), "应注明 token 总数");
        assertTrue(small.contains("未列出"), "应注明仍有未列项");
        long listed = small.lines().filter(line -> line.startsWith("- ") && line.contains(" | tok_")).count();
        assertTrue(listed > 0 && listed < total, "应按预算列出部分 token: " + listed);
        assertTrue(small.contains("仅列出 " + listed + "/" + total + " 个 token"));
        assertTrue(small.contains("其余 " + (total - listed) + " 个未列出"));
        assertTrue(small.contains("禁止随意写死颜色"), "固定规则基座必须保留");
        assertFalse(small.contains("btn-primary"), "UI Preset 位于 token 之后，小预算不应出现");
    }

    @Test
    void budgetIsNeverExceededAcrossSizes() {
        for (int budget : new int[]{64, 128, 300, 600, 1000, 1500, 2400, 4000}) {
            String out = builder.trim(system, budget);
            assertEquals(out, builder.trim(system, budget), "预算 " + budget + " 结果必须确定");
            assertTrue(out.length() <= budget, "预算 " + budget + " 被超出: " + out.length());
        }
        String large = builder.trim(system, 4000);
        assertFalse(large.contains("已裁剪"), "充足预算不应裁剪");
        assertTrue(large.contains("btn-primary"));
    }

    @Test
    void rejectsNonPositiveBudget() {
        assertThrows(IllegalArgumentException.class, () -> builder.trim(system, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.trim(system, -10));
        assertThrows(NullPointerException.class, () -> builder.trim(null, 100));
    }
}
