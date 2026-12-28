package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-08 应用层测试夹具：内存仓储 + 脚本化模型端口（禁止真实 LLM）+ 记录型审计端口。
 * 20261227-chenweihua
 */
final class GenerationTestSupport {

    static final String TENANT = "000000";
    static final Long USER_ID = 1001L;
    static final Long PAGE_ID = 11L;
    static final Long PROJECT_ID = 7L;
    static final String PREVIEW_JSON =
            "{\"pageId\":11,\"projectId\":7,\"baseRevision\":3,\"added\":2,\"updated\":0,\"removed\":1,"
                    + "\"upserts\":[],\"deletes\":[\"n_old\"],\"changes\":[]}";

    static final String VALID_CONTENT = """
            {"nodes":[
              {"id":"n_text","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
               "rotate":0,"style":{"color":"#111827","fontSize":16,"textAlign":"center"},"props":{"text":"订单管理"}},
              {"id":"n_btn","type":"button","parentId":null,"name":"新建订单","left":40,"top":96,"width":120,"height":32,
               "rotate":0,"style":{},"props":{"text":"新建"}}
            ]}""";

    static final String EXISTING_PAGE_CONTENT = """
            {"nodes":[
              {"id":"n_old","type":"text","name":"旧节点","left":0,"top":0,"width":100,"height":30,"rotate":0,
               "style":{},"props":{"text":"旧"}}
            ]}""";

    static final String UNSAFE_CONTENT = """
            {"nodes":[
              {"id":"n_x","type":"text","parentId":null,"name":"坏节点","left":0,"top":0,"width":100,"height":20,
               "rotate":0,"style":{},"props":{"text":"<script>alert(1)</script>"}}
            ]}""";

    private GenerationTestSupport() {
    }

    static final class InMemoryRepository implements StudioAiGenerationRepository {
        final List<StudioAiGeneration> rows = new ArrayList<>();
        private long sequence = 1L;

        @Override
        public int insert(StudioAiGeneration generation) {
            generation.setId(sequence++);
            rows.add(generation);
            return 1;
        }

        @Override
        public int updateRun(StudioAiGeneration generation) {
            for (int i = 0; i < rows.size(); i++) {
                if (Objects.equals(rows.get(i).getId(), generation.getId())) {
                    rows.set(i, generation);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public StudioAiGeneration selectById(Long id) {
            return rows.stream().filter(r -> Objects.equals(r.getId(), id)).findFirst().orElse(null);
        }

        @Override
        public StudioAiGeneration selectByRunId(String runId) {
            return rows.stream().filter(r -> Objects.equals(r.getRunId(), runId)).findFirst().orElse(null);
        }

        @Override
        public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
            return rows.stream()
                    .filter(r -> projectId == null || Objects.equals(projectId, r.getProjectId()))
                    .filter(r -> pageId == null || Objects.equals(pageId, r.getPageId()))
                    .filter(r -> status == null || Objects.equals(status, r.getStatus()))
                    .sorted(Comparator.comparing(StudioAiGeneration::getId).reversed())
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        }
    }

    /** 脚本化模型端口：按顺序消费预设响应（String / RuntimeException / Function），耗尽后重复最后一次 String。 */
    static final class ScriptedModelPort implements StudioGenerationModelPort {
        final Deque<Object> script = new ArrayDeque<>();
        final List<GenerateRequest> requests = new ArrayList<>();
        private Object last = "{}";

        ScriptedModelPort then(String content) {
            script.add(content);
            return this;
        }

        ScriptedModelPort thenThrow(RuntimeException error) {
            script.add(error);
            return this;
        }

        ScriptedModelPort thenAnswer(Function<GenerateRequest, GenerateResult> answer) {
            script.add(answer);
            return this;
        }

        @Override
        @SuppressWarnings("unchecked")
        public GenerateResult generate(GenerateRequest request) {
            requests.add(request);
            Object step = script.isEmpty() ? last : script.poll();
            last = step instanceof String text ? text : last;
            if (step instanceof RuntimeException error) {
                throw error;
            }
            if (step instanceof Function<?, ?> function) {
                return ((Function<GenerateRequest, GenerateResult>) function).apply(request);
            }
            String content = (String) step;
            if (request.onDelta() != null) {
                request.onDelta().accept("模型流片段");
            }
            if (request.onDelta() != null) {
                request.onDelta().accept("");
            }
            return new GenerateResult(content, "mock:model-a", 30, 40, 12L, "stop", null);
        }
    }

    static final class RecordingAuditPort implements GenerationAuditPort {
        final List<AuditRecord> records = new ArrayList<>();

        @Override
        public void record(AuditRecord record) {
            records.add(record);
        }
    }

    static final class Fixture {
        final InMemoryRepository repository = new InMemoryRepository();
        final ScriptedModelPort modelPort = new ScriptedModelPort();
        final RecordingAuditPort auditPort = new RecordingAuditPort();
        final GenerationRunRegistry registry = new GenerationRunRegistry();
        final StudioAiDraftApplicationService draftService = mock(StudioAiDraftApplicationService.class);
        boolean pageExists = true;
        String pageContent = EXISTING_PAGE_CONTENT;
        final List<Long> pagePortCalls = new ArrayList<>();
        StudioAiGenerationApplicationService service;

        Fixture() {
            when(draftService.createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any()))
                    .thenAnswer(inv -> new StudioAiDraft()
                            .setId(555L)
                            .setProjectId(PROJECT_ID)
                            .setPageId(inv.getArgument(3))
                            .setBaseRevision(3)
                            .setStatus("DRAFT")
                            .setPreviewJson(PREVIEW_JSON)
                            .setResultJson("{}")
                            .setCreateTime(LocalDateTime.now()));
            // 20261227-chenweihua STUDIO-AI-09：新建目标草稿默认桩（测试按需覆盖/校验入参）
            when(draftService.createTargetDraft(any(), anyLong(), anyBoolean(), any(), any(), any(), any(),
                    any(), any(), any(), any(), any(), any(), any()))
                    .thenAnswer(inv -> new StudioAiDraft()
                            .setId(666L)
                            .setTargetType(inv.getArgument(3))
                            .setProjectId(inv.getArgument(4))
                            .setBaseRevision(0)
                            .setStatus("DRAFT")
                            .setPreviewJson("{\"targetType\":\"" + inv.getArgument(3) + "\",\"nodeCount\":2}")
                            .setResultJson("{}")
                            .setCreateTime(LocalDateTime.now()));
            StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) -> {
                pagePortCalls.add(pageId);
                if (!pageExists) {
                    return Optional.empty();
                }
                return Optional.of(new StudioGenerationPagePort.PageSnapshot(pageId, PROJECT_ID, 3, pageContent));
            };
            service = new StudioAiGenerationApplicationService(
                    repository,
                    modelPort,
                    new DefaultGenerationValidatorAdapter(),
                    pagePort,
                    draftService,
                    auditPort,
                    registry);
        }
    }

    static GenerationRunCommand editCommand(Long pageId, long timeoutMs) {
        return new GenerationRunCommand(TENANT, USER_ID, false, GenerationIntent.EDIT_PAGE, PROJECT_ID, pageId,
                "session-1", null, null, "做一个订单列表页面", "{}", "{}", 1024, null, null, timeoutMs);
    }
}
