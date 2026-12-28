package org.flowengine.studio.application.ai;

import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiTextRequest;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * STUDIO-AI-06 接入验收：UI_GENERATION system prompt 在 Catalog 段之后注入设计系统段
 * （token / light-dark 主题 / 生成规则 / UI Preset），既有 Catalog 断言保持成立；COPYWRITING 不注入。
 */
@Tag("local")
class StudioAiDesignSystemIntegrationTest {

    private final StudioAiApplicationService service = new StudioAiApplicationService(
            mock(AiProviderConfigRepository.class),
            type -> {
                throw new UnsupportedOperationException();
            },
            mock(StudioAiDraftApplicationService.class));

    @Test
    void uiGenerationPromptInjectsDesignSystemAfterCatalogAndKeepsCatalogContract() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, "做一个登录页并支持暗色主题", "{}", "{}", 1024);
        AiTextRequest text = service.buildTextRequest(request, 4096);
        String system = text.systemPrompt();

        // 既有 Catalog 断言（与 StudioAiCatalogIntegrationTest 保持一致，不放水）
        assertTrue(system.contains("- text|"), "提示词应包含 Catalog 可生成类型 text");
        assertTrue(system.contains("props=text:string="), "提示词应包含 Catalog props 字段与类型");
        assertTrue(system.contains("|GENERATABLE|"), "提示词应包含 Catalog 可生成类型清单（GENERATABLE 分级行）");
        assertTrue(system.contains("Catalog"), "提示词应声明类型来自 Catalog");
        assertFalse(system.contains("type 仅允许：RECT,ELLIPSE"), "不得再使用硬编码类型清单");
        for (String nonGeneratable : List.of("group", "vector", "sticky", "frameBoard", "shapeRect")) {
            assertFalse(system.contains("- " + nonGeneratable + "|"),
                    "不可生成类型不得出现在提示词: " + nonGeneratable);
        }

        // 设计系统段：token 集合 + light/dark 主题约束 + 生成规则 + UI Preset 可选项
        assertTrue(system.contains("设计系统（Design System studio.design-system/v1"), "应注入设计系统段");
        assertTrue(system.contains("tok_accent"), "应包含颜色 token id");
        assertTrue(system.contains("color/bg/default"), "应包含 token 名称");
        assertTrue(system.contains("light=#ffffff"), "应包含 light 解析值");
        assertTrue(system.contains("dark=#1e1e1e"), "应包含 dark 解析值");
        assertTrue(system.contains("tok_radius_md"), "应包含圆角 token");
        assertTrue(system.contains("tok_spacing_base"), "应包含间距 token");
        assertTrue(system.contains("默认字体=system-ui"), "应包含字体默认值");
        assertTrue(system.contains("light/dark"), "应包含双主题约束");
        assertTrue(system.contains("WCAG AA"), "应包含对比度约束");
        assertTrue(system.contains("禁止随意写死颜色"), "应包含禁止随意写死颜色的规则");
        assertTrue(system.contains("tokenBindings.fillTokenId"), "应包含 token 绑定字段指引");
        assertTrue(system.contains("仅当用户明确要求写死颜色"), "应包含显式例外规则");
        assertTrue(system.contains("props.tokenException=true"), "应包含例外标记字段");
        assertTrue(system.contains("props.tokenExceptionReason"), "应包含例外原因字段");
        assertTrue(system.contains("UI Preset 可选项"), "应注入 UI Preset 可选项段");
        assertTrue(system.contains("btn-primary"), "应包含 UI Preset 示例 id");
        assertTrue(system.contains("主按钮"), "应包含 UI Preset 文案");

        // 段顺序：Catalog 段 → 设计系统段 → 使用规则
        int catalogIndex = system.indexOf("可用组件类型（Catalog");
        int designIndex = system.indexOf("设计系统（Design System");
        int usageIndex = system.indexOf("使用规则：type 必须取自");
        assertTrue(catalogIndex >= 0, "Catalog 段应存在");
        assertTrue(catalogIndex < designIndex, "设计系统段必须位于 Catalog 段之后");
        assertTrue(designIndex < usageIndex, "设计系统段必须位于使用规则之前");
        assertEquals(1, countOccurrences(system, "设计系统（Design System"), "设计系统段只应注入一次");

        // 确定性：同请求两次构建完全一致
        AiTextRequest again = service.buildTextRequest(request, 4096);
        assertEquals(system, again.systemPrompt(), "两次构建的 system prompt 必须一致");
        assertTrue(text.userPrompt().contains("做一个登录页并支持暗色主题"));
    }

    @Test
    void copywritingPromptDoesNotInjectCatalogOrDesignSystem() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.COPYWRITING, null, "改写按钮文案", "{}", "{}", 512);
        AiTextRequest text = service.buildTextRequest(request, 4096);
        String system = text.systemPrompt();
        assertTrue(system.contains("Studio 文案助手"));
        assertFalse(system.contains("可用组件类型"), "文案提示词不应注入组件清单");
        assertFalse(system.contains("Catalog"), "文案提示词不应受 UI Catalog 影响");
        assertFalse(system.contains("设计系统（Design System"), "文案提示词不应注入设计系统段");
        assertFalse(system.contains("tok_accent"), "文案提示词不应注入 token 列表");
        assertFalse(system.contains("UI Preset"), "文案提示词不应注入 UI Preset");
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int from = 0;
        while (true) {
            int index = text.indexOf(needle, from);
            if (index < 0) {
                return count;
            }
            count++;
            from = index + needle.length();
        }
    }
}
