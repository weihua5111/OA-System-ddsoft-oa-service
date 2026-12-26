package org.flowengine.studio.application.ai;

import org.flowengine.studio.domain.ai.AiCopyCandidate;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 结构化结果校验单测。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Tag("dev")
@Tag("local")
class StudioAiApplicationServiceTest {

    private final StudioAiApplicationService service = new StudioAiApplicationService(
            new AiProviderConfigRepository() {
                @Override
                public List<AiProviderConfig> findEnabled(String tenantId) {
                    return List.of();
                }

                @Override
                public List<AiProviderConfig> findAll(String tenantId) {
                    return List.of();
                }

                @Override
                public Optional<AiProviderConfig> findById(String tenantId, String id) {
                    return Optional.empty();
                }

                @Override
                public AiProviderConfig save(String tenantId, AiProviderConfig config, boolean replaceApiKey, String operator) {
                    return config;
                }

                @Override
                public void delete(String tenantId, String id) {
                }

                @Override
                public AiProviderConfig setEnabled(String tenantId, String id, boolean enabled, String operator) {
                    return null;
                }
            },
            type -> {
                throw new UnsupportedOperationException();
            },
            mock(StudioAiDraftApplicationService.class)
    );

    @Test
    void parsesUiResult() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.PAGE,
                "做一个登录页",
                "{}",
                "{}",
                1024
        );
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"f1","type":"FRAME","parentId":null,"name":"登录","left":0,"top":0,"width":375,"height":812,"rotate":0},
                  {"id":"t1","type":"TEXT","parentId":"f1","name":"标题","left":16,"top":24,"width":200,"height":32,"rotate":0,"props":{"text":"登录"}}
                ]}
                """;
        AiGenerationResult result = service.parseAndValidate(request, raw);
        assertEquals(2, result.nodes().size());
        assertEquals(AiUiGenerationMode.PAGE, result.uiMode());
    }

    @Test
    void rejectsUnknownNodeType() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.LAYOUT,
                "坏节点",
                "{}",
                "{}",
                1024
        );
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"LAYOUT","nodes":[
                  {"id":"x","type":"VIRUS","parentId":null,"name":"x","left":0,"top":0,"width":10,"height":10,"rotate":0}
                ]}
                """;
        assertThrows(RuntimeException.class, () -> service.parseAndValidate(request, raw));
    }

    @Test
    void parsesJsonWrappedInMarkdownFence() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.COPYWRITING,
                null,
                "标题",
                "{}",
                "{}",
                512
        );
        String raw = """
                ```json
                {"taskType":"COPYWRITING","copyCandidates":[{"text":"欢迎回来"}]}
                ```
                """;
        AiGenerationResult result = service.parseAndValidate(request, raw);
        assertEquals("欢迎回来", result.copyCandidates().get(0).text());
    }

    @Test
    void rejectsDuplicateNodeId() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.PAGE,
                "重复 id",
                "{}",
                "{}",
                1024
        );
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"dup","type":"RECT","parentId":null,"name":"A","left":0,"top":0,"width":10,"height":10,"rotate":0},
                  {"id":"dup","type":"TEXT","parentId":null,"name":"B","left":0,"top":0,"width":10,"height":10,"rotate":0}
                ]}
                """;
        assertThrows(RuntimeException.class, () -> service.parseAndValidate(request, raw));
    }

    @Test
    void rejectsNodeCycle() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.LAYOUT,
                "环",
                "{}",
                "{}",
                1024
        );
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"LAYOUT","nodes":[
                  {"id":"a","type":"GROUP","parentId":"b","name":"A","left":0,"top":0,"width":10,"height":10,"rotate":0},
                  {"id":"b","type":"GROUP","parentId":"a","name":"B","left":0,"top":0,"width":10,"height":10,"rotate":0}
                ]}
                """;
        assertThrows(RuntimeException.class, () -> service.parseAndValidate(request, raw));
    }

    @Test
    void parsesCopyResult() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.COPYWRITING,
                null,
                "改写按钮文案",
                "{}",
                "{}",
                512
        );
        String raw = """
                {"taskType":"COPYWRITING","copyCandidates":[{"text":"立即开始","rationale":"更行动导向"}]}
                """;
        AiGenerationResult result = service.parseAndValidate(request, raw);
        assertEquals(1, result.copyCandidates().size());
        AiCopyCandidate first = result.copyCandidates().get(0);
        assertEquals("立即开始", first.text());
    }

    @Test
    void rejectsUnsafeScriptInGeneratedNode() {
        AiGenerationRequest request = new AiGenerationRequest(
                AiTaskType.UI_GENERATION,
                AiUiGenerationMode.PAGE,
                "恶意内容",
                "{}",
                "{}",
                1024
        );
        String raw = """
                {"taskType":"UI_GENERATION","uiMode":"PAGE","nodes":[
                  {"id":"x1","type":"BUTTON","parentId":null,"name":"按钮","left":0,"top":0,"width":100,"height":32,"rotate":0,
                   "props":{"text":"<script>alert(1)</script>"}}
                ]}
                """;
        assertThrows(RuntimeException.class, () -> service.parseAndValidate(request, raw));
    }
}
