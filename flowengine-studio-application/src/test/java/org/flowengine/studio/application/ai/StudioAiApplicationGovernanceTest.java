package org.flowengine.studio.application.ai;

import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiNodeType;
import org.flowengine.studio.domain.ai.AiProvider;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiProviderException;
import org.flowengine.studio.domain.ai.AiProviderRegistry;
import org.flowengine.studio.domain.ai.AiProviderType;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiTextChunk;
import org.flowengine.studio.domain.ai.AiTextRequest;
import org.flowengine.studio.domain.ai.AiTextResult;
import org.flowengine.studio.domain.ai.AiTextStreamListener;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio AI 生成治理链接入验收：草稿落库、事件推送、失败与取消不产生草稿。 */
@Tag("local")
class StudioAiApplicationGovernanceTest {

    private static final String TENANT = "000000";
    private static final String USER = "1001";
    private static final String RAW = "{\"taskType\":\"UI_GENERATION\",\"uiMode\":\"PAGE\",\"nodes\":["
            + "{\"id\":\"n1\",\"type\":\"BUTTON\",\"parentId\":null,\"name\":\"按钮\",\"left\":0,\"top\":0,"
            + "\"width\":100,\"height\":32,\"rotate\":0,\"props\":{\"text\":\"提交\"}}]}";

    private AiProviderConfigRepository configRepository;
    private StudioAiDraftApplicationService draftService;
    private AiProvider provider;
    private StudioAiApplicationService service;

    @BeforeEach
    void setUp() {
        configRepository = mock(AiProviderConfigRepository.class);
        draftService = mock(StudioAiDraftApplicationService.class);
        when(configRepository.findById(TENANT, "p1")).thenReturn(Optional.of(
                new AiProviderConfig("p1", "mock", AiProviderType.OPENAI_COMPATIBLE, "http://localhost", "m",
                        "k", true, 30, 4096, 2)));
        provider = new AiProvider() {
            @Override
            public AiProviderType type() {
                return AiProviderType.OPENAI_COMPATIBLE;
            }

            @Override
            public AiTextResult generate(AiProviderConfig config, AiTextRequest request) {
                return new AiTextResult(RAW, null, null);
            }

            @Override
            public void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener) {
                listener.onChunk(new AiTextChunk(RAW, true));
            }
        };
        AiProviderRegistry registry = type -> provider;
        service = new StudioAiApplicationService(configRepository, registry, draftService);
    }

    @Test
    void uiGenerationWithPageIdStoresDraftAndEmitsDraftEvent() {
        StudioAiDraft draft = new StudioAiDraft().setId(9L).setPreviewJson("{\"added\":1}");
        when(draftService.createDraft(eq(TENANT), eq(1001L), eq(false), eq(10L), eq("p1"), any(), any()))
                .thenReturn(draft);
        List<StudioAiStreamEvent> events = new ArrayList<>();

        AiGenerationResult result = service.generateStreaming(TENANT, USER, false, "p1", 10L,
                request(), events::add);

        assertEquals(1, result.nodes().size());
        verify(draftService).createDraft(eq(TENANT), eq(1001L), eq(false), eq(10L), eq("p1"), any(), any());
        StudioAiStreamEvent resultEvent = events.stream().filter(e -> "result".equals(e.type())).findFirst().orElseThrow();
        assertEquals(AiTaskType.UI_GENERATION, resultEvent.result().taskType());
        StudioAiStreamEvent draftEvent = events.stream().filter(e -> "draft".equals(e.type())).findFirst().orElseThrow();
        assertEquals("9", draftEvent.draftId());
        assertEquals("{\"added\":1}", draftEvent.preview());
        assertEquals("draft", events.get(events.size() - 1).type());
    }

    @Test
    void generationWithoutPageIdNeverCreatesDraft() {
        List<StudioAiStreamEvent> events = new ArrayList<>();
        service.generateStreaming(TENANT, USER, false, "p1", null, request(), events::add);

        verify(draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertTrue(events.stream().noneMatch(e -> "draft".equals(e.type())));
    }

    @Test
    void invalidModelOutputFailsBeforeDraftCreation() {
        provider = new AiProvider() {
            @Override
            public AiProviderType type() {
                return AiProviderType.OPENAI_COMPATIBLE;
            }

            @Override
            public AiTextResult generate(AiProviderConfig config, AiTextRequest request) {
                return new AiTextResult("not-json", null, null);
            }

            @Override
            public void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener) {
                listener.onChunk(new AiTextChunk("not-json", true));
            }
        };
        service = new StudioAiApplicationService(configRepository, type -> provider, draftService);

        assertThrows(RuntimeException.class, () -> service.generateStreaming(TENANT, USER, false, "p1", 10L,
                request(), e -> { }));
        verify(draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    @Test
    void interruptedStreamingIsCancelledAndNeverCreatesDraft() {
        provider = new AiProvider() {
            @Override
            public AiProviderType type() {
                return AiProviderType.OPENAI_COMPATIBLE;
            }

            @Override
            public AiTextResult generate(AiProviderConfig config, AiTextRequest request) {
                return new AiTextResult(RAW, null, null);
            }

            @Override
            public void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener) {
                Thread.currentThread().interrupt();
                listener.onChunk(new AiTextChunk(RAW, true));
            }
        };
        service = new StudioAiApplicationService(configRepository, type -> provider, draftService);
        try {
            AiProviderException ex = assertThrows(AiProviderException.class,
                    () -> service.generateStreaming(TENANT, USER, false, "p1", 10L, request(), e -> { }));
            assertTrue(ex.getMessage().contains("取消"));
            verify(draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void providerFailurePropagatesWithoutDraft() {
        provider = new AiProvider() {
            @Override
            public AiProviderType type() {
                return AiProviderType.OPENAI_COMPATIBLE;
            }

            @Override
            public AiTextResult generate(AiProviderConfig config, AiTextRequest request) {
                throw new AiProviderException("上游超时");
            }

            @Override
            public void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener) {
                throw new AiProviderException("上游超时");
            }
        };
        service = new StudioAiApplicationService(configRepository, type -> provider, draftService);

        AiProviderException ex = assertThrows(AiProviderException.class,
                () -> service.generateStreaming(TENANT, USER, false, "p1", 10L, request(), e -> { }));
        assertEquals("上游超时", ex.getMessage());
        verify(draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    @Test
    void scriptInjectionInGeneratedNodeIsRejected() {
        String unsafe = RAW.replace("提交", "<script>alert(1)</script>");
        provider = new AiProvider() {
            @Override
            public AiProviderType type() {
                return AiProviderType.OPENAI_COMPATIBLE;
            }

            @Override
            public AiTextResult generate(AiProviderConfig config, AiTextRequest request) {
                return new AiTextResult(unsafe, null, null);
            }

            @Override
            public void stream(AiProviderConfig config, AiTextRequest request, AiTextStreamListener listener) {
                listener.onChunk(new AiTextChunk(unsafe, true));
            }
        };
        service = new StudioAiApplicationService(configRepository, type -> provider, draftService);

        assertThrows(RuntimeException.class, () -> service.generateStreaming(TENANT, USER, false, "p1", 10L,
                request(), e -> { }));
        verify(draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    private static AiGenerationRequest request() {
        return new AiGenerationRequest(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, "做一个提交按钮",
                "{}", "{}", 1024);
    }
}