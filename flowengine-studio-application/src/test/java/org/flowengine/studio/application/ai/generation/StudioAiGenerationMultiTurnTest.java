package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.application.ai.patch.PatchDraftPayload;
import org.flowengine.studio.application.ai.patch.RevisionConflictException;
import org.flowengine.studio.application.ai.session.StudioAiSessionApplicationService;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.flowengine.studio.domain.ai.session.StudioAiSessionRepository;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-10 多轮元素级编辑编排验收（全部 fake/内存端口，禁止真实 LLM）：
 * ① baseRevision + pageId 走 patch 流水线：模型只产出 ops（禁止整页重写），按元素 id 应用并落 patch 草稿，
 *   成功记录会话轮次（历史/选区/最近补丁/最近草稿）；
 * ② 第二轮装配第一轮历史（会话上下文）；
 * ③ baseRevision 冲突在调用模型前安全拒绝，会话记录错误码且保留历史与草稿引用；
 * ④ 模型整页重写 → 修复轮耗尽 → PATCH_REWRITE_REJECTED；
 * ⑤ 首次输出非法 op → 修复轮成功；
 * ⑥ 模型生成期间页面 revision 变化 → 创建草稿前拒绝（REVISION_CONFLICT）；
 * ⑦ 选区外 op → PATCH_OUT_OF_SELECTION；
 * ⑧ createPatchDraft 抛 RevisionConflictException → REVISION_CONFLICT；
 * ⑨ 非法 sessionId → SESSION_INVALID。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioAiGenerationMultiTurnTest {

    private static final String VALID_STYLE_OPS = """
            {"baseRevision":3,"ops":[{"op":"style","id":"n_old","style":{"fontSize":18,"color":"#ff0000"}}]}""";
    private static final String VALID_PROPS_OPS = """
            {"baseRevision":3,"ops":[{"op":"props","id":"n_old","props":{"text":"提交订单"}}]}""";
    private static final String REWRITE_OUTPUT = """
            {"nodes":[{"id":"n_old","type":"text","name":"旧节点","left":0,"top":0,"width":100,"height":30,
             "rotate":0,"style":{},"props":{"text":"整页重写"}}]}""";

    private GenerationTestSupport.Fixture fixture;
    private InMemorySessionRepository sessionRepository;
    private StudioAiSessionApplicationService sessionService;

    @BeforeEach
    void setUp() {
        fixture = new GenerationTestSupport.Fixture();
        sessionRepository = new InMemorySessionRepository();
        sessionService = new StudioAiSessionApplicationService(sessionRepository);
        fixture.service.bindSessionService(sessionService);
    }

    @Test
    void patchRunPersistsPatchDraftAndRecordsSessionTurn() {
        stubPatchDraft(777L);
        fixture.modelPort.then(VALID_STYLE_OPS);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-multi-1", 3, "{}", "把标题改成订单管理"),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertNull(result.errorCode());
        assertEquals(777L, result.draftId());
        assertEquals("s-multi-1", result.run().getSessionId());
        assertNotNull(result.previewJson());
        assertTrue(result.previewJson().contains("\"mode\":\"patch\""), result.previewJson());

        List<String> names = events.stream().map(GenerationEvent::name).toList();
        assertTrue(names.containsAll(List.of("run_started", "plan", "delta", "section", "validation", "diff",
                "draft", "done")), names.toString());
        assertFalse(names.contains("error"), names.toString());
        assertTrue(names.indexOf("diff") < names.indexOf("draft"), names.toString());
        assertTrue(names.indexOf("draft") < names.indexOf("done"), names.toString());

        // 补丁提示词：系统提示词为元素级补丁模式，用户提示词含页面摘要（摘要器）与指令
        assertEquals(1, fixture.modelPort.requests.size());
        StudioGenerationModelPort.GenerateRequest request = fixture.modelPort.requests.get(0);
        assertTrue(request.systemPrompt().contains("元素级补丁生成器"), request.systemPrompt());
        assertTrue(request.systemPrompt().contains("严禁输出 nodes/pages/components"), request.systemPrompt());
        assertTrue(request.userPrompt().contains("模式：多轮元素级编辑"), request.userPrompt());
        assertTrue(request.userPrompt().contains("页面 revision（baseRevision）：3"), request.userPrompt());
        assertTrue(request.userPrompt().contains("把标题改成订单管理"), request.userPrompt());
        assertTrue(request.userPrompt().contains("页面摘要（节点数=1"), request.userPrompt());
        assertTrue(request.userPrompt().contains("[n_old]"), request.userPrompt());
        assertFalse(request.userPrompt().contains("fontSize"), "页面摘要不得输出 style: " + request.userPrompt());

        // 草稿落库：按元素 id 的补丁载荷（只含变更节点 n_old，非整页重写）
        ArgumentCaptor<PatchDraftPayload> payloadCaptor = ArgumentCaptor.forClass(PatchDraftPayload.class);
        verify(fixture.draftService).createPatchDraft(eq(GenerationTestSupport.TENANT),
                eq(GenerationTestSupport.USER_ID), eq(false), eq(GenerationTestSupport.PAGE_ID), eq(3),
                eq("mock:model-a"), eq("把标题改成订单管理"), payloadCaptor.capture());
        PatchDraftPayload payload = payloadCaptor.getValue();
        assertEquals(1, payload.upserts().size(), "upserts 仅含发生变更的节点");
        assertEquals("n_old", payload.upserts().get(0).get("id"));
        assertTrue(payload.deletes().isEmpty());
        assertEquals(List.of("style:n_old"), payload.appliedOps());
        assertEquals(0, payload.added());
        assertEquals(1, payload.updated());
        assertEquals(0, payload.removed());
        assertEquals(1, payload.nodeCount());
        verify(fixture.draftService, never()).createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(),
                any());

        // 会话轮次回写：历史 + 选区 + 最近补丁 + 最近草稿 + baseRevision
        assertEquals(1, sessionRepository.rows.size());
        StudioAiSession session = sessionRepository.selectBySessionId("s-multi-1");
        assertNotNull(session);
        assertEquals(1, session.getTurnCount().intValue());
        assertEquals(777L, session.getLastDraftId().longValue());
        assertEquals(3, session.getBaseRevision().intValue());
        assertNull(session.getLastErrorCode());
        List<Map<String, Object>> history = sessionServiceHistory(session);
        assertEquals(1, history.size());
        assertEquals(1, ((Number) history.get(0).get("turn")).intValue());
        assertEquals("把标题改成订单管理", history.get(0).get("instruction"));
        assertEquals(List.of("style"), history.get(0).get("ops"));
        assertEquals(List.of("n_old"), history.get(0).get("updated"));
        assertEquals(777L, ((Number) history.get(0).get("draftId")).longValue());
        assertTrue(session.getLastPatchJson().contains("style:n_old"), session.getLastPatchJson());

        // run 记录：sessionId 与 patch 摘要
        StudioAiGeneration run = result.run();
        assertEquals(GenerationStatus.SUCCEEDED.name(), run.getStatus());
        assertEquals("s-multi-1", run.getSessionId());
        assertTrue(run.getResultSummaryJson().contains("\"mode\":\"patch\""), run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("\"sessionId\":\"s-multi-1\""),
                run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("\"draftId\":777"), run.getResultSummaryJson());
    }

    @Test
    void secondTurnAssemblesPreviousHistoryIntoPrompt() {
        stubPatchDraft(777L);
        fixture.modelPort.then(VALID_STYLE_OPS).then(VALID_PROPS_OPS);

        GenerationRunResult first = fixture.service.run(
                patchCommand("s-multi-2", 3, "{}", "把标题改成订单管理"),
                new GenerationCancelToken(), event -> { });
        assertEquals(GenerationStatus.SUCCEEDED, first.status());

        GenerationRunResult second = fixture.service.run(
                patchCommand("s-multi-2", 3, "{}", "把文字改成提交订单"),
                new GenerationCancelToken(), event -> { });
        assertEquals(GenerationStatus.SUCCEEDED, second.status());
        assertEquals(2, fixture.modelPort.requests.size());

        String secondPrompt = fixture.modelPort.requests.get(1).userPrompt();
        assertTrue(secondPrompt.contains("历史轮次（最近成功编辑）"), secondPrompt);
        assertTrue(secondPrompt.contains("- 第1轮：把标题改成订单管理"), secondPrompt);
        assertTrue(secondPrompt.contains("updated=[n_old]"), secondPrompt);
        assertTrue(secondPrompt.contains("draft=#777"), secondPrompt);
        assertTrue(secondPrompt.contains("把文字改成提交订单"), secondPrompt);

        StudioAiSession session = sessionRepository.selectBySessionId("s-multi-2");
        assertEquals(1, sessionRepository.rows.size(), "同一 sessionId 复用既有会话");
        assertEquals(2, session.getTurnCount().intValue());
        List<Map<String, Object>> history = sessionServiceHistory(session);
        assertEquals(2, history.size());
        assertEquals("把标题改成订单管理", history.get(0).get("instruction"));
        assertEquals("把文字改成提交订单", history.get(1).get("instruction"));
        assertEquals(List.of("props"), history.get(1).get("ops"));
    }

    @Test
    void baseRevisionConflictRejectsBeforeModelCallAndPreservesSessionHistory() {
        stubPatchDraft(777L);
        fixture.modelPort.then(VALID_STYLE_OPS);
        assertEquals(GenerationStatus.SUCCEEDED, fixture.service.run(
                patchCommand("s-conflict", 3, "{}", "首轮成功修改"),
                new GenerationCancelToken(), event -> { }).status());
        clearInvocations(fixture.draftService);
        int requestsAfterFirst = fixture.modelPort.requests.size();
        String historyBefore = sessionRepository.selectBySessionId("s-conflict").getHistoryJson();

        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunResult conflict = fixture.service.run(
                patchCommand("s-conflict", 2, "{}", "基于旧版本继续修改"),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, conflict.status());
        assertEquals("REVISION_CONFLICT", conflict.errorCode());
        assertNull(conflict.draftId());
        assertEquals(requestsAfterFirst, fixture.modelPort.requests.size(), "冲突必须在调用模型前拒绝");
        assertEquals(1, fixture.modelPort.requests.size());
        verify(fixture.draftService, never()).createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(),
                any(), any());

        StudioAiSession session = sessionRepository.selectBySessionId("s-conflict");
        assertEquals("REVISION_CONFLICT", session.getLastErrorCode());
        assertEquals(historyBefore, session.getHistoryJson(), "冲突不得清空历史轮次");
        assertEquals(1, session.getTurnCount().intValue(), "冲突不得推进轮次计数");
        assertEquals(777L, session.getLastDraftId().longValue(), "冲突不得清空最近草稿引用");
        assertEquals(3, session.getBaseRevision().intValue());

        StudioAiGeneration run = conflict.run();
        assertEquals(GenerationStatus.FAILED.name(), run.getStatus());
        assertEquals("REVISION_CONFLICT", run.getErrorCode());
        assertTrue(run.getResultSummaryJson().contains("\"baseRevision\":2"), run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("\"latestRevision\":3"), run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("\"hint\""), run.getResultSummaryJson());

        List<String> names = events.stream().map(GenerationEvent::name).toList();
        assertTrue(names.contains("error"), names.toString());
        assertTrue(names.contains("done"), names.toString());
        Map<String, Object> errorEvent = events.stream().filter(e -> "error".equals(e.name())).findFirst()
                .orElseThrow().data();
        assertEquals("REVISION_CONFLICT", errorEvent.get("code"));
        assertEquals(false, errorEvent.get("retryable"));
    }

    @Test
    void fullPageRewriteIsRejectedAfterRepairRoundsExhausted() {
        stubPatchDraft(777L);
        fixture.modelPort.then(REWRITE_OUTPUT).then(REWRITE_OUTPUT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-rewrite", 3, "{}", "整页重做"),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("PATCH_REWRITE_REJECTED", result.errorCode());
        assertNull(result.draftId());
        assertEquals(3, fixture.modelPort.requests.size(), "初始 1 次 + 修复 2 轮");
        assertTrue(fixture.modelPort.requests.get(1).userPrompt().contains("上一次补丁输出未通过校验"),
                fixture.modelPort.requests.get(1).userPrompt());
        assertTrue(fixture.modelPort.requests.get(1).userPrompt().contains("PATCH_REWRITE_REJECTED"),
                fixture.modelPort.requests.get(1).userPrompt());
        assertTrue(fixture.modelPort.requests.get(1).systemPrompt().contains("元素级补丁生成器"),
                fixture.modelPort.requests.get(1).systemPrompt());
        verify(fixture.draftService, never()).createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(),
                any(), any());

        StudioAiSession session = sessionRepository.selectBySessionId("s-rewrite");
        assertNotNull(session);
        assertEquals("PATCH_REWRITE_REJECTED", session.getLastErrorCode());
        assertEquals("[]", session.getHistoryJson());
        assertEquals(0, session.getTurnCount().intValue());
        assertNull(session.getLastDraftId());
        assertEquals(2, result.run().getRepairCount().intValue());
        assertTrue(result.run().getResultSummaryJson().contains("\"mode\":\"patch\""));
        assertTrue(result.run().getResultSummaryJson().contains("\"errorCode\":\"PATCH_REWRITE_REJECTED\""));

        List<String> names = events.stream().map(GenerationEvent::name).toList();
        assertEquals(2, names.stream().filter("repair"::equals).count(), names.toString());
        assertTrue(names.contains("error"));
    }

    @Test
    void repairRoundRecoversFromUnsupportedOp() {
        stubPatchDraft(888L);
        fixture.modelPort.then("{\"ops\":[{\"op\":\"replace\",\"id\":\"n_old\"}]}").then(VALID_STYLE_OPS);

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-repair", 3, "{}", "把字号调大"),
                new GenerationCancelToken(), event -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertNull(result.errorCode());
        assertEquals(888L, result.draftId());
        assertEquals(2, fixture.modelPort.requests.size());
        assertTrue(fixture.modelPort.requests.get(1).userPrompt().contains("PATCH_OP_UNSUPPORTED"),
                fixture.modelPort.requests.get(1).userPrompt());
        assertEquals(1, result.run().getRepairCount().intValue());

        StudioAiSession session = sessionRepository.selectBySessionId("s-repair");
        assertEquals(1, session.getTurnCount().intValue(), "仅成功轮次写入会话历史");
        assertEquals(888L, session.getLastDraftId().longValue());
        assertNull(session.getLastErrorCode());
        assertEquals(1, sessionServiceHistory(session).size());
    }

    @Test
    void revisionChangedDuringGenerationRejectsBeforeDraftCreation() {
        stubPatchDraft(777L);
        AtomicInteger pageLoads = new AtomicInteger();
        StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) -> {
            int call = pageLoads.incrementAndGet();
            int revision = call == 1 ? 3 : 4;
            return Optional.of(new StudioGenerationPagePort.PageSnapshot(pageId,
                    GenerationTestSupport.PROJECT_ID, revision, GenerationTestSupport.EXISTING_PAGE_CONTENT));
        };
        StudioAiGenerationApplicationService service = new StudioAiGenerationApplicationService(
                fixture.repository, fixture.modelPort, new DefaultGenerationValidatorAdapter(), pagePort,
                fixture.draftService, fixture.auditPort, fixture.registry);
        service.bindSessionService(sessionService);
        fixture.modelPort.then(VALID_STYLE_OPS);

        GenerationRunResult result = service.run(
                patchCommand("s-race", 3, "{}", "并发修改"),
                new GenerationCancelToken(), event -> { });

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("REVISION_CONFLICT", result.errorCode());
        assertNull(result.draftId());
        assertEquals(1, fixture.modelPort.requests.size(), "模型生成完成后才发现 revision 变化");
        assertEquals(2, pageLoads.get(), "调用前校验一次 + 落草稿前复核一次");
        verify(fixture.draftService, never()).createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(),
                any(), any());
        StudioAiSession session = sessionRepository.selectBySessionId("s-race");
        assertEquals("REVISION_CONFLICT", session.getLastErrorCode());
        assertEquals("[]", session.getHistoryJson());
        assertTrue(result.run().getResultSummaryJson().contains("\"latestRevision\":4"),
                result.run().getResultSummaryJson());
    }

    @Test
    void outOfSelectionOpFailsWithPatchOutOfSelectionAndKeepsSelectionInSession() {
        stubPatchDraft(777L);
        String selection = "{\"nodeIds\":[\"n_other_selected\"]}";
        fixture.modelPort.then(VALID_STYLE_OPS);

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-scope", 3, selection, "只改选中的节点"),
                new GenerationCancelToken(), event -> { });

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("PATCH_OUT_OF_SELECTION", result.errorCode());
        assertNull(result.draftId());
        assertEquals(3, fixture.modelPort.requests.size(), "选区越界不可修复时耗尽修复轮");
        assertTrue(fixture.modelPort.requests.get(0).userPrompt().contains("选中节点 [n_other_selected]"),
                fixture.modelPort.requests.get(0).userPrompt());
        verify(fixture.draftService, never()).createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(),
                any(), any());

        StudioAiSession session = sessionRepository.selectBySessionId("s-scope");
        assertEquals("PATCH_OUT_OF_SELECTION", session.getLastErrorCode());
        assertEquals(selection, session.getSelectionJson());
        assertEquals("[\"n_other_selected\"]", session.getSelectedNodeIdsJson());
        assertEquals("[]", session.getHistoryJson());
    }

    @Test
    void draftCreateRevisionConflictIsReportedAsRevisionConflict() {
        when(fixture.draftService.createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any(),
                any())).thenThrow(new RevisionConflictException("页面已被其他会话修改"));
        fixture.modelPort.then(VALID_STYLE_OPS);

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-draft-conflict", 3, "{}", "改样式"),
                new GenerationCancelToken(), event -> { });

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("REVISION_CONFLICT", result.errorCode());
        assertNull(result.draftId());
        StudioAiSession session = sessionRepository.selectBySessionId("s-draft-conflict");
        assertEquals("REVISION_CONFLICT", session.getLastErrorCode());
        assertEquals(0, session.getTurnCount().intValue(), "失败轮次不得推进会话历史");
        assertEquals("[]", session.getHistoryJson());
        assertNull(session.getLastDraftId());
        assertTrue(result.run().getResultSummaryJson().contains("\"errorCode\":\"REVISION_CONFLICT\""),
                result.run().getResultSummaryJson());
    }

    @Test
    void invalidSessionIdFailsBeforeModelCallWithoutCreatingSession() {
        fixture.modelPort.then(VALID_STYLE_OPS);

        GenerationRunResult result = fixture.service.run(
                patchCommand("bad id with space", 3, "{}", "改样式"),
                new GenerationCancelToken(), event -> { });

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("SESSION_INVALID", result.errorCode());
        assertTrue(fixture.modelPort.requests.isEmpty(), "非法会话不得调用模型");
        assertTrue(sessionRepository.rows.isEmpty());
        verify(fixture.draftService, never()).createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(),
                any(), any());
    }

    @Test
    void removeOnlyPatchSucceedsWithoutFabricatingResultNodes() {
        stubPatchDraft(901L);
        fixture.modelPort.then("{\"baseRevision\":3,\"ops\":[{\"op\":\"remove\",\"id\":\"n_old\"}]}");
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                patchCommand("s-remove-only", 3, "{}", "删除旧节点"),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertNull(result.errorCode());
        assertEquals(901L, result.draftId());
        assertNull(result.result(), "纯 remove 补丁无可报告的变更节点，不伪造 aiResult");
        assertNotNull(result.previewJson());
        assertTrue(result.previewJson().contains("\"mode\":\"patch\""), result.previewJson());

        ArgumentCaptor<PatchDraftPayload> payloadCaptor = ArgumentCaptor.forClass(PatchDraftPayload.class);
        verify(fixture.draftService).createPatchDraft(eq(GenerationTestSupport.TENANT),
                eq(GenerationTestSupport.USER_ID), eq(false), eq(GenerationTestSupport.PAGE_ID), eq(3),
                eq("mock:model-a"), eq("删除旧节点"), payloadCaptor.capture());
        PatchDraftPayload payload = payloadCaptor.getValue();
        assertTrue(payload.upserts().isEmpty(), "纯 remove 不产生 upserts");
        assertEquals(List.of("n_old"), payload.deletes());
        assertEquals(1, payload.removed());
        assertEquals(0, payload.nodeCount());

        List<String> names = events.stream().map(GenerationEvent::name).toList();
        assertTrue(names.contains("draft") && names.contains("done"), names.toString());
        assertFalse(names.contains("error"), names.toString());

        StudioAiSession session = sessionRepository.selectBySessionId("s-remove-only");
        assertNotNull(session);
        assertEquals(1, session.getTurnCount().intValue());
        assertEquals(901L, session.getLastDraftId().longValue());
        assertNull(session.getLastErrorCode());
        assertEquals(GenerationStatus.SUCCEEDED.name(), result.run().getStatus());
    }

    private void stubPatchDraft(long draftId) {
        when(fixture.draftService.createPatchDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any(),
                any())).thenAnswer(inv -> new StudioAiDraft()
                .setId(draftId)
                .setProjectId(GenerationTestSupport.PROJECT_ID)
                .setPageId(inv.getArgument(3))
                .setBaseRevision(inv.getArgument(4))
                .setStatus("DRAFT")
                .setPreviewJson("{\"mode\":\"patch\",\"pageId\":11,\"baseRevision\":3,\"added\":0,\"updated\":1,"
                        + "\"removed\":0,\"upserts\":[{\"id\":\"n_old\"}],\"deletes\":[],\"changes\":[]}")
                .setResultJson("{}")
                .setCreateTime(LocalDateTime.now()));
    }

    private static GenerationRunCommand patchCommand(String sessionId, Integer baseRevision,
                                                     String selectionContext, String prompt) {
        return new GenerationRunCommand(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID, false,
                GenerationIntent.EDIT_PAGE, GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID,
                sessionId, null, null, prompt, "{}", selectionContext, 1024, null, null, 30_000L,
                null, null, null, null, null, baseRevision);
    }

    private static List<Map<String, Object>> sessionServiceHistory(StudioAiSession session) {
        return org.flowengine.studio.application.ai.session.SessionContextAssembler.historyEntries(
                session.getHistoryJson());
    }

    private static final class InMemorySessionRepository implements StudioAiSessionRepository {
        final List<StudioAiSession> rows = new ArrayList<>();
        private long sequence = 1L;

        @Override
        public int insert(StudioAiSession session) {
            boolean duplicate = rows.stream().anyMatch(r -> Objects.equals(r.getSessionId(), session.getSessionId()));
            if (duplicate) {
                throw new IllegalStateException("duplicate session_id: " + session.getSessionId());
            }
            session.setId(sequence++);
            rows.add(session);
            return 1;
        }

        @Override
        public int updateContext(StudioAiSession session) {
            for (int i = 0; i < rows.size(); i++) {
                if (Objects.equals(rows.get(i).getId(), session.getId())) {
                    rows.set(i, session);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public StudioAiSession selectById(Long id) {
            return rows.stream().filter(r -> Objects.equals(r.getId(), id)).findFirst().orElse(null);
        }

        @Override
        public StudioAiSession selectBySessionId(String sessionId) {
            return rows.stream().filter(r -> Objects.equals(r.getSessionId(), sessionId)).findFirst().orElse(null);
        }

        @Override
        public List<StudioAiSession> selectListByCondition(Long projectId, Long pageId, String userId,
                                                          String status, int limit) {
            return rows.stream()
                    .filter(r -> projectId == null || Objects.equals(projectId, r.getProjectId()))
                    .filter(r -> pageId == null || Objects.equals(pageId, r.getPageId()))
                    .filter(r -> userId == null || Objects.equals(userId, r.getUserId()))
                    .filter(r -> status == null || Objects.equals(status, r.getStatus()))
                    .sorted(Comparator.comparing(StudioAiSession::getId).reversed())
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        }
    }
}
