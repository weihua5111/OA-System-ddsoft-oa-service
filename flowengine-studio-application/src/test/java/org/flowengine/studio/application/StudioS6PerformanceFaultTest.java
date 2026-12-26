package org.flowengine.studio.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiNodeType;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioRelease;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.flowengine.studio.domain.repository.StudioReleaseRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-S6：性能 SLO 冒烟、故障注入与事务边界门禁。
 * 使用确定性内存替身隔离数据库抖动，度量应用层核心编排的 p95/p99；
 * 性能阈值对齐 Action 契约 SLO（读 300ms / 写 1500ms，留足 CI 余量）。
 */
@Tag("local")
class StudioS6PerformanceFaultTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void aiDraftPreviewSloWithinReadBudget() throws Exception {
        StudioAiDraftRepository draftRepo = mock(StudioAiDraftRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioAiDraftApplicationService service =
                new StudioAiDraftApplicationService(draftRepo, pageService, versionService, guard);
        doNothing().when(guard).assertAccessibleOwned(5L, USER, false);

        int nodes = 150;
        StringBuilder content = new StringBuilder("{\"nodes\":[");
        List<AiGeneratedNode> generated = new ArrayList<>(nodes);
        for (int i = 0; i < nodes; i++) {
            if (i > 0) {
                content.append(',');
            }
            content.append("{\"id\":\"n").append(i).append("\",\"type\":\"TEXT\",\"parentId\":null,")
                    .append("\"name\":\"旧").append(i).append("\",\"left\":0,\"top\":0,\"width\":100,")
                    .append("\"height\":32,\"rotate\":0,\"props\":{\"text\":\"旧").append(i).append("\"}}");
            generated.add(new AiGeneratedNode("n" + i, AiNodeType.TEXT, null, "新" + i, i, 0, 120, 32, 0,
                    Map.of(), Map.of("text", "新" + i)));
        }
        content.append("]}");
        when(pageService.selectOwned(TENANT, USER, false, 10L))
                .thenReturn(new StudioPage().setId(10L).setProjectId(5L).setRevision(3).setContent(content.toString()));
        List<Long> latencies = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            long start = System.nanoTime();
            service.createDraft(TENANT, USER, false, 10L, "p1",
                    new AiGenerationRequest(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, "改版", "{}", "{}", 1024),
                    new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, generated, List.of()));
            latencies.add((System.nanoTime() - start) / 1_000_000);
        }
        long p95 = percentile(latencies, 95);
        long p99 = percentile(latencies, 99);
        System.out.println("[S6-PERF] aiDraftPreview nodes=150 p95=" + p95 + "ms p99=" + p99 + "ms");
        assertTrue(p95 < 300, "AI 草稿预览 p95 超过 300ms: " + p95);
        assertTrue(p99 < 1000, "AI 草稿预览 p99 超过 1000ms: " + p99);
    }

    @Test
    void releaseSnapshotSloWithinWriteBudget() throws Exception {
        StudioReleaseRepository releaseRepo = mock(StudioReleaseRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioReleaseApplicationService service =
                new StudioReleaseApplicationService(releaseRepo, pageService, versionService, guard);
        List<StudioPage> pages = new ArrayList<>();
        String payload = "{\"nodes\":[" + "{\"id\":\"n\",\"type\":\"TEXT\",\"props\":{\"text\":\"内容\"}},"
                .repeat(40) + "{}]}";
        for (int i = 1; i <= 100; i++) {
            StudioPage p = new StudioPage().setId((long) i).setProjectId(7L).setRevision(i).setContent(payload);
            p.setPageName("页面" + i);
            pages.add(p);
        }
        when(pageService.selectListWithContentByProject(7L)).thenReturn(pages);
        List<Long> latencies = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            long start = System.nanoTime();
            service.createOwned(TENANT, USER, false, 7L, "PUBLISH", "v" + i, null);
            latencies.add((System.nanoTime() - start) / 1_000_000);
        }
        long p95 = percentile(latencies, 95);
        long p99 = percentile(latencies, 99);
        System.out.println("[S6-PERF] releaseSnapshot pages=100 p95=" + p95 + "ms p99=" + p99 + "ms");
        assertTrue(p95 < 1500, "发布快照 p95 超过 1500ms: " + p95);
        assertTrue(p99 < 5000, "发布快照 p99 超过 5000ms: " + p99);
    }

    @Test
    void rollbackFaultOnSecondPageStopsBeforeAuditInsert() {
        StudioReleaseRepository releaseRepo = mock(StudioReleaseRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioReleaseApplicationService service =
                new StudioReleaseApplicationService(releaseRepo, pageService, versionService, guard);
        StudioRelease target = new StudioRelease().setId(51L).setProjectId(7L).setKind("PUBLISH")
                .setReleaseLabel("v1").setSnapshotJson(
                        "[{\"id\":11,\"content\":\"{}\"},{\"id\":12,\"content\":\"{}\"}]")
                .setPageCount(2).setContentDigest("digest");
        when(releaseRepo.selectById(51L)).thenReturn(target);
        when(pageService.selectOwned(TENANT, USER, false, 11L)).thenReturn(new StudioPage().setId(11L)
                .setProjectId(7L).setRevision(1));
        when(pageService.selectOwned(TENANT, USER, false, 12L))
                .thenThrow(new ServiceException("页面查询失败（故障注入）"));

        assertThrows(ServiceException.class, () -> service.rollbackOwned(TENANT, USER, false, 51L));

        verify(pageService).updateOwned(TENANT, USER, false, 11L, 1, null, null, null, null, "{}");
        verify(releaseRepo, never()).supersedeActive(anyLong(), any());
        verify(releaseRepo, never()).insert(any());
    }

    @Test
    void writeEntrypointsDeclareRollbackTransactionBoundary() throws Exception {
        assertRollbackTransactional(StudioReleaseApplicationService.class, "createOwned",
                String.class, Long.class, boolean.class, Long.class, String.class, String.class, Long.class);
        assertRollbackTransactional(StudioReleaseApplicationService.class, "rollbackOwned",
                String.class, Long.class, boolean.class, Long.class);
        assertRollbackTransactional(StudioCommentApplicationService.class, "addOwned",
                String.class, Long.class, boolean.class, Long.class, Long.class, Long.class, String.class,
                String.class, java.math.BigDecimal.class, java.math.BigDecimal.class, String.class);
        assertRollbackTransactional(StudioCommentApplicationService.class, "deleteOwned",
                String.class, Long.class, boolean.class, List.class);
        assertRollbackTransactional(StudioViewSessionApplicationService.class, "saveOwned",
                String.class, Long.class, boolean.class, Long.class, Long.class,
                java.math.BigDecimal.class, java.math.BigDecimal.class, java.math.BigDecimal.class);
        assertRollbackTransactional(StudioPreferenceApplicationService.class, "batchSaveUserPreferencesOwned",
                String.class, Long.class, Map.class);
        assertRollbackTransactional(StudioPreferenceApplicationService.class, "batchSaveProjectPreferencesOwned",
                String.class, Long.class, boolean.class, Long.class, Map.class);
    }

    @Test
    void draftApplyConflictRollsBackBeforeAnyPageWrite() {
        StudioAiDraftRepository draftRepo = mock(StudioAiDraftRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioAiDraftApplicationService service =
                new StudioAiDraftApplicationService(draftRepo, pageService, versionService, guard);
        StudioAiDraft draft = new StudioAiDraft().setId(9L).setProjectId(5L).setPageId(10L)
                .setBaseRevision(3).setStatus("DRAFT").setVersion(1).setPreviewJson("{\"upserts\":[]}");
        when(draftRepo.selectById(9L)).thenReturn(draft);
        doNothing().when(guard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(eq(TENANT), eq(USER), eq(false), eq(10L)))
                .thenReturn(new StudioPage().setId(10L).setProjectId(5L).setRevision(9).setContent("{}"));

        assertThrows(ServiceException.class, () -> service.applyOwned(TENANT, USER, false, 9L, null, null));
        verify(versionService, never()).createSnapshotOwned(any(), any(), anyBoolean(), anyLong(), anyLong(), any());
        verify(pageService, never()).patchOwned(any(), any(), anyBoolean(), anyLong(), any(), any(), any(), any());
        verify(draftRepo, never()).markApplied(any(), any(), any(), any(), any());
    }

    @Test
    void releaseSnapshotJsonIsParseableAndDigestStable() throws Exception {
        StudioReleaseRepository releaseRepo = mock(StudioReleaseRepository.class);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioReleaseApplicationService service =
                new StudioReleaseApplicationService(releaseRepo, pageService, versionService, guard);
        StudioPage p = new StudioPage().setId(11L).setProjectId(7L).setRevision(2).setContent("{\"nodes\":[]}");
        p.setPageName("首页");
        when(pageService.selectListWithContentByProject(7L)).thenReturn(List.of(p));
        List<String> digests = new ArrayList<>();
        org.mockito.ArgumentCaptor<StudioRelease> captor = org.mockito.ArgumentCaptor.forClass(StudioRelease.class);
        for (int i = 0; i < 3; i++) {
            service.createOwned(TENANT, USER, false, 7L, "EXPORT", "导出", null);
        }
        verify(releaseRepo, org.mockito.Mockito.times(3)).insert(captor.capture());
        for (StudioRelease saved : captor.getAllValues()) {
            JsonNode root = JSON.readTree(saved.getSnapshotJson());
            assertEquals(1, root.size());
            assertEquals("首页", root.get(0).get("pageName").asText());
            assertNotNull(saved.getContentDigest());
            digests.add(saved.getContentDigest());
        }
        assertEquals(digests.get(0), digests.get(1));
        assertEquals(digests.get(1), digests.get(2));
    }

    private static long percentile(List<Long> values, int p) {
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int idx = Math.min(sorted.size() - 1, (int) Math.ceil(p / 100.0 * sorted.size()) - 1);
        return sorted.get(Math.max(0, idx));
    }

    private static void assertRollbackTransactional(Class<?> type, String name, Class<?>... params)
            throws Exception {
        Method method = type.getMethod(name, params);
        org.springframework.transaction.annotation.Transactional tx =
                method.getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertNotNull(tx, type.getSimpleName() + "." + name + " 缺少 @Transactional");
        boolean rollback = false;
        for (Class<? extends Throwable> c : tx.rollbackFor()) {
            if (c.isAssignableFrom(ServiceException.class)) {
                rollback = true;
                break;
            }
        }
        assertTrue(rollback, type.getSimpleName() + "." + name + " 未声明运行时异常回滚");
    }
}