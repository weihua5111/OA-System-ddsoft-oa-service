package org.flowengine.studio.application.ai.catalog;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Catalog prompt 确定性裁剪单测。 */
@Tag("local")
class StudioCatalogPromptTrimmerTest {

    private final StudioCatalog catalog = StudioCatalogLoader.shared();
    private final StudioCatalogPromptTrimmer trimmer = new StudioCatalogPromptTrimmer();

    @Test
    void defaultPromptIsDeterministicWithinBudgetAndOnlyGeneratable() {
        String first = trimmer.trim(catalog, StudioCatalogPromptTrimmer.DEFAULT_BUDGET_CHARS);
        String second = trimmer.trim(catalog, StudioCatalogPromptTrimmer.DEFAULT_BUDGET_CHARS);
        assertEquals(first, second, "同一输入两次裁剪结果必须完全一致");
        assertEquals(catalog.promptSummary(), first);
        assertTrue(first.length() <= StudioCatalogPromptTrimmer.DEFAULT_BUDGET_CHARS,
                "裁剪结果不应超过预算: " + first.length());
        assertTrue(first.contains("generatable=true"));
        assertTrue(first.contains("- text|"), "核心可生成类型 text 应在摘要中");
        assertTrue(first.contains("props=text:string="), "摘要应包含 props 字段名/类型/默认值");
        assertTrue(first.contains("|children=no|"), "摘要应包含 acceptsChildren 规则");
        assertTrue(first.contains("|size=fixed["), "摘要应包含 sizeMode 规则");
        assertTrue(first.contains("type=text；props 仅填 propsSchema 字段"), "摘要应包含 ai.promptHint");
        // 20261227-chenweihua：组件补齐后 12000 预算不再保证容纳 button 等全部核心类型，改为动态断言
        assertTrue(first.contains("|GENERATABLE|"), "摘要应包含 GENERATABLE 分级行");
        assertTrue(first.lines().anyMatch(line -> line.startsWith("- ") && line.contains("|GENERATABLE|")),
                "列表行应包含 GENERATABLE 类型");

        for (CatalogComponent component : catalog.byGrade().get("DESIGN_ONLY")) {
            assertFalse(hasLineFor(first, component.type()),
                    "DESIGN_ONLY 类型不得出现在可生成清单: " + component.type());
        }
        for (CatalogComponent component : catalog.byGrade().get("WHITEBOARD_ONLY")) {
            assertFalse(hasLineFor(first, component.type()),
                    "WHITEBOARD_ONLY 类型不得出现在可生成清单: " + component.type());
        }
        for (String line : first.lines().filter(l -> l.startsWith("- ")).toList()) {
            String listedType = line.substring(2, line.indexOf('|'));
            CatalogComponent component = catalog.find(listedType).orElseThrow();
            assertTrue(component.generatable(), "清单行必须可生成: " + listedType);
        }
        int firstBusiness = first.indexOf("|BUSINESS|");
        int lastGeneratable = first.lastIndexOf("|GENERATABLE|");
        if (firstBusiness >= 0) {
            assertTrue(lastGeneratable >= 0 && lastGeneratable < firstBusiness,
                    "GENERATABLE 类型必须先于 BUSINESS 类型列出");
        }
    }

    @Test
    void smallBudgetTruncatesStablyWithRemainingNote() {
        String small = trimmer.trim(catalog, 1200);
        assertEquals(small, trimmer.trim(catalog, 1200), "截断结果必须稳定");
        assertTrue(small.length() <= 1200, "截断结果不得超预算: " + small.length());
        assertTrue(small.contains("已裁剪：仅列出"), "超预算时应注明已裁剪");
        // 20261227-chenweihua：总可生成类型数随组件补齐变化，改为按 Catalog 动态计算
        int totalGeneratable = catalog.generatableComponents().size();
        assertTrue(small.contains("/" + totalGeneratable + " 种可生成类型"), "应注明总数");
        assertTrue(small.contains("未列出"), "应注明仍有未列类型");
        long listed = small.lines().filter(line -> line.startsWith("- ")).count();
        assertTrue(listed > 0 && listed < totalGeneratable, "应按预算列出部分类型: " + listed);
        assertTrue(small.contains("仅列出 " + listed + "/" + totalGeneratable + " 种可生成类型"));
        assertTrue(small.contains("其余 " + (totalGeneratable - listed) + " 种未列出"));
        assertFalse(hasLineFor(small, "text"), "小预算下 text 位于后序优先级不应出现");
        assertTrue(small.contains("- avatar|"), "首行应为优先级最高的 GENERATABLE 类型");
    }

    @Test
    void businessTypesFollowGeneratableTypesWhenBudgetAllows() {
        // 20261227-chenweihua：组件补齐后 GENERATABLE 行总长随 Catalog 增长（84 行约 2.15 万字符），
        // 原硬编码 20000 预算已不够容纳 BUSINESS 类型；预算改为按 Catalog 实际行长度动态计算。
        int fullBudget = 256;
        for (CatalogComponent component : catalog.generatableComponents()) {
            fullBudget += trimmer.summaryLine(component).length() + 1;
        }
        String large = trimmer.trim(catalog, fullBudget);
        assertTrue(large.length() <= fullBudget);
        assertFalse(large.contains("已裁剪"), "预算应覆盖全部可生成类型，不应触发裁剪");
        assertTrue(large.contains("|BUSINESS|"), "较大预算应包含 BUSINESS 类型");
        int firstBusiness = large.indexOf("|BUSINESS|");
        int lastGeneratable = large.lastIndexOf("|GENERATABLE|");
        assertTrue(lastGeneratable >= 0 && lastGeneratable < firstBusiness,
                "全部 GENERATABLE 必须排在 BUSINESS 之前");
        for (String nonGeneratable : List.of("group", "vector", "sticky", "pen", "connector", "frameBoard", "shapeRect")) {
            assertFalse(hasLineFor(large, nonGeneratable), "不可生成类型不得出现: " + nonGeneratable);
        }
    }

    @Test
    void budgetIsNeverExceededAcrossSizes() {
        for (int budget : new int[]{64, 128, 500, 1200, 3000, 6000, 12000, 20000}) {
            String out = trimmer.trim(catalog, budget);
            assertEquals(out, trimmer.trim(catalog, budget), "预算 " + budget + " 结果必须确定");
            assertTrue(out.length() <= budget, "预算 " + budget + " 被超出: " + out.length());
        }
    }

    @Test
    void rejectsNonPositiveBudget() {
        assertThrows(IllegalArgumentException.class, () -> trimmer.trim(catalog, 0));
        assertThrows(IllegalArgumentException.class, () -> trimmer.trim(catalog, -10));
        assertThrows(NullPointerException.class, () -> trimmer.trim(null, 100));
    }

    private static boolean hasLineFor(String prompt, String type) {
        return prompt.lines().anyMatch(line -> line.startsWith("- " + type + "|"));
    }
}
