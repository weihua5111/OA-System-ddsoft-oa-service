package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiTextRequest;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WP2 接入验收：UI 生成提示词来自 Catalog 裁剪；输出解析按 Catalog 校验类型/props；
 * 草稿服务拒绝未知与不可生成类型并丢弃未登记 props 键。
 */
@Tag("local")
class StudioAiCatalogIntegrationTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final StudioAiApplicationService service = new StudioAiApplicationService(
            mock(AiProviderConfigRepository.class),
            type -> {
                throw new UnsupportedOperationException();
            },
            mock(StudioAiDraftApplicationService.class));

    @Test
    void uiGenerationPromptUsesCatalogSummaryAndExcludesNonGeneratableTypes() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, "做一个登录页", "{}", "{}", 1024);
        AiTextRequest text = service.buildTextRequest(request, 4096);
        String system = text.systemPrompt();

        assertTrue(system.contains("- text|"), "提示词应包含 Catalog 可生成类型 text");
        assertTrue(system.contains("props=text:string="), "提示词应包含 Catalog props 字段与类型");
        // 20261227-chenweihua：组件补齐后 12000 预算优先列出低 tier/低复杂度类型，button(tier=3) 可能被裁剪
        assertTrue(system.contains("|GENERATABLE|"), "提示词应包含 Catalog 可生成类型清单（GENERATABLE 分级行）");
        assertTrue(system.contains("Catalog"), "提示词应声明类型来自 Catalog");
        assertFalse(system.contains("type 仅允许：RECT,ELLIPSE"), "不得再使用硬编码类型清单");
        for (String nonGeneratable : List.of("group", "vector", "sticky", "frameBoard", "shapeRect")) {
            assertFalse(system.contains("- " + nonGeneratable + "|"),
                    "不可生成类型不得出现在提示词: " + nonGeneratable);
        }
        assertTrue(text.userPrompt().contains("做一个登录页"));
    }

    @Test
    void copywritingPromptRemainsUnchanged() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.COPYWRITING, null, "改写按钮文案", "{}", "{}", 512);
        AiTextRequest text = service.buildTextRequest(request, 4096);
        assertTrue(text.systemPrompt().contains("Studio 文案助手"));
        assertFalse(text.systemPrompt().contains("可用组件类型"), "文案提示词不应注入组件清单");
        assertFalse(text.systemPrompt().contains("Catalog"), "文案提示词不应受 UI Catalog 影响");
    }

    @Test
    void acceptsGeneratableCatalogTypesAndDropsUnknownProps() {
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"n1","type":"BUTTON","parentId":null,"name":"提交","left":0,"top":0,"width":120,"height":32,"rotate":0,
                   "props":{"text":"提交","bogus":"x"}},
                  {"id":"n2","type":"biz-addressBook","parentId":null,"name":"通讯录","left":0,"top":50,"width":300,"height":300,"rotate":0,
                   "props":{"type":"addressBook","config":{"type":"addressBook"}}}
                ]}
                """;
        AiGenerationResult result = service.parseAndValidate(uiRequest(), raw);
        assertEquals(2, result.nodes().size());

        AiGeneratedNode button = result.nodes().get(0);
        assertEquals("button", button.type(), "type 应归一为 Catalog 规范名");
        assertEquals("提交", button.props().get("text"));
        assertFalse(button.props().containsKey("bogus"), "未登记 props 键应被丢弃");

        AiGeneratedNode biz = result.nodes().get(1);
        assertEquals("biz-addressBook", biz.type());
        assertTrue(biz.props().containsKey("config"));
        assertInstanceOf(Map.class, biz.props().get("config"), "嵌套 object props 应保持结构而非字符串化");
    }

    @Test
    void keepsCanvasGenericRadiusAndOpacityAndDropsUnknownPropsOnRect() {
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"r1","type":"RECT","parentId":null,"name":"卡片","left":0,"top":0,"width":120,"height":80,"rotate":0,
                   "props":{"radius":8,"opacity":0.5,"foo":"bar"}}
                ]}
                """;
        AiGenerationResult result = service.parseAndValidate(uiRequest(), raw);
        AiGeneratedNode node = result.nodes().get(0);
        assertEquals("rect", node.type());
        assertEquals(8, node.props().get("radius"));
        assertEquals(0.5d, node.props().get("opacity"));
        assertFalse(node.props().containsKey("foo"));
        assertEquals(2, node.props().size());
    }

    @Test
    void rejectsUnknownTypeWithAvailableHint() {
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"x","type":"VIRUS","parentId":null,"name":"x","left":0,"top":0,"width":10,"height":10,"rotate":0}
                ]}
                """;
        AiProviderException ex = assertThrows(AiProviderException.class,
                () -> service.parseAndValidate(uiRequest(), raw));
        assertTrue(ex.getMessage().contains("未知节点类型"), ex.getMessage());
        assertTrue(ex.getMessage().contains("VIRUS"), ex.getMessage());
        assertTrue(ex.getMessage().contains("可生成类型示例"), ex.getMessage());
    }

    @Test
    void rejectsDesignOnlyAndWhiteboardOnlyTypesInGeneration() {
        String designOnly = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"g1","type":"group","parentId":null,"name":"分组","left":0,"top":0,"width":10,"height":10,"rotate":0}
                ]}
                """;
        AiProviderException ex1 = assertThrows(AiProviderException.class,
                () -> service.parseAndValidate(uiRequest(), designOnly));
        assertTrue(ex1.getMessage().contains("不可由 AI 生成"), ex1.getMessage());
        assertTrue(ex1.getMessage().contains("group"), ex1.getMessage());
        assertTrue(ex1.getMessage().contains("DESIGN_ONLY"), ex1.getMessage());

        String whiteboardOnly = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"s1","type":"sticky","parentId":null,"name":"便签","left":0,"top":0,"width":10,"height":10,"rotate":0}
                ]}
                """;
        AiProviderException ex2 = assertThrows(AiProviderException.class,
                () -> service.parseAndValidate(uiRequest(), whiteboardOnly));
        assertTrue(ex2.getMessage().contains("不可由 AI 生成"), ex2.getMessage());
        assertTrue(ex2.getMessage().contains("sticky"), ex2.getMessage());
        assertTrue(ex2.getMessage().contains("WHITEBOARD_ONLY"), ex2.getMessage());
    }

    @Test
    void rejectsPropsSchemaTypeMismatch() {
        String wrongStringProp = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"b1","type":"BUTTON","parentId":null,"name":"按钮","left":0,"top":0,"width":120,"height":32,"rotate":0,
                   "props":{"text":123}}
                ]}
                """;
        AiProviderException ex1 = assertThrows(AiProviderException.class,
                () -> service.parseAndValidate(uiRequest(), wrongStringProp));
        assertTrue(ex1.getMessage().contains("props.text"), ex1.getMessage());
        assertTrue(ex1.getMessage().contains("类型不匹配"), ex1.getMessage());
        assertTrue(ex1.getMessage().contains("期望 string"), ex1.getMessage());

        String wrongNumberProp = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"i1","type":"INPUT","parentId":null,"name":"输入","left":0,"top":0,"width":200,"height":32,"rotate":0,
                   "props":{"maxLength":"abc"}}
                ]}
                """;
        AiProviderException ex2 = assertThrows(AiProviderException.class,
                () -> service.parseAndValidate(uiRequest(), wrongNumberProp));
        assertTrue(ex2.getMessage().contains("props.maxLength"), ex2.getMessage());
        assertTrue(ex2.getMessage().contains("期望 number"), ex2.getMessage());

        String wrongObjectProp = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"biz1","type":"biz-addressBook","parentId":null,"name":"通讯录","left":0,"top":0,"width":300,"height":300,"rotate":0,
                   "props":{"config":"not-object"}}
                ]}
                """;
        AiProviderException ex3 = assertThrows(AiProviderException.class,
                () -> service.parseAndValidate(uiRequest(), wrongObjectProp));
        assertTrue(ex3.getMessage().contains("props.config"), ex3.getMessage());
        assertTrue(ex3.getMessage().contains("期望 object"), ex3.getMessage());
    }

    @Test
    void draftPersistsNormalizedCatalogNodesAndDropsUnknownProps() throws Exception {
        StudioAiDraftRepository draftRepository = mock(StudioAiDraftRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard accessGuard = mock(StudioAccessGuard.class);
        StudioAiDraftApplicationService draftService =
                new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);
        when(pageService.selectOwned(TENANT, USER, false, 10L))
                .thenReturn(new StudioPage().setId(10L).setProjectId(5L).setRevision(1).setContent(null));
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        AiGeneratedNode node = new AiGeneratedNode("n1", "TEXT", null, "标题", 0, 0, 120, 32, 0,
                Map.of(), Map.of("text", "你好", "bogus", "x"));

        StudioAiDraft draft = draftService.createDraft(TENANT, USER, false, 10L, "p1", uiGenerationRequest(),
                new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, List.of(node), List.of()));

        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        JsonNode upsert = preview.get("upserts").get(0);
        assertEquals("text", upsert.get("type").asText());
        assertEquals("你好", upsert.get("props").get("text").asText());
        assertFalse(upsert.get("props").has("bogus"), "未登记 props 键不得进入草稿预览");
        JsonNode resultJson = JSON.readTree(draft.getResultJson());
        assertFalse(resultJson.get("nodes").get(0).get("props").has("bogus"), "未登记 props 键不得进入结果 JSON");
        assertEquals("text", resultJson.get("nodes").get(0).get("type").asText());
    }

    @Test
    void draftRejectsNonGeneratableAndUnknownTypesBeforePersisting() {
        StudioAiDraftRepository draftRepository = mock(StudioAiDraftRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard accessGuard = mock(StudioAccessGuard.class);
        StudioAiDraftApplicationService draftService =
                new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);

        AiGeneratedNode sticky = new AiGeneratedNode("s1", "sticky", null, "便签", 0, 0, 100, 100, 0, Map.of(), Map.of());
        ServiceException nonGeneratable = assertThrows(ServiceException.class,
                () -> draftService.createDraft(TENANT, USER, false, 10L, "p1", uiGenerationRequest(),
                        new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, List.of(sticky), List.of())));
        assertTrue(nonGeneratable.getMessage().contains("不可由 AI 生成"), nonGeneratable.getMessage());
        assertTrue(nonGeneratable.getMessage().contains("sticky"), nonGeneratable.getMessage());

        AiGeneratedNode unknown = new AiGeneratedNode("u1", "not-in-catalog", null, "未知", 0, 0, 100, 100, 0, Map.of(), Map.of());
        ServiceException unknownType = assertThrows(ServiceException.class,
                () -> draftService.createDraft(TENANT, USER, false, 10L, "p1", uiGenerationRequest(),
                        new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, List.of(unknown), List.of())));
        assertTrue(unknownType.getMessage().contains("未知节点类型"), unknownType.getMessage());
        assertTrue(unknownType.getMessage().contains("not-in-catalog"), unknownType.getMessage());

        AiGeneratedNode wrongProp = new AiGeneratedNode("t1", "text", null, "标题", 0, 0, 100, 32, 0,
                Map.of(), Map.of("text", 42));
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> draftService.createDraft(TENANT, USER, false, 10L, "p1", uiGenerationRequest(),
                        new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, List.of(wrongProp), List.of())));
        assertTrue(mismatch.getMessage().contains("props.text"), mismatch.getMessage());
        assertTrue(mismatch.getMessage().contains("类型不匹配"), mismatch.getMessage());

        verify(draftRepository, never()).insert(any());
        verify(pageService, never()).selectOwned(any(), any(), anyBoolean(), any());
    }

    private static AiGenerationRequest uiRequest() {
        return new AiGenerationRequest(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, "生成页面", "{}", "{}", 1024);
    }

    private static AiGenerationRequest uiGenerationRequest() {
        return new AiGenerationRequest(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, "生成页面", "{}", "{}", 1024);
    }
}
