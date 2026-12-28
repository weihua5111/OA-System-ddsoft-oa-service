package org.flowengine.studio.application.ai.session;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.flowengine.studio.domain.ai.session.StudioAiSessionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-10 多轮会话应用服务验收：
 * 会话创建/复用/归属与页面绑定校验、成功轮次历史回写（最多 20 轮）、失败保留上下文与草稿、
 * 重置幂等、列表过滤与分页上限、详情权限、视图 JSON 安全降级。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioAiSessionApplicationServiceTest {

    private static final String TENANT = "t1";
    private static final Long USER_A = 1001L;
    private static final Long USER_B = 2002L;
    private static final Long PAGE_ID = 11L;
    private static final Long PROJECT_ID = 7L;

    @Test
    void createsSessionAndReturnsExistingOnRepeat() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);

        StudioAiSession created = service.getOrCreateForTurn(TENANT, USER_A, false, "s-turn-1",
                PAGE_ID, PROJECT_ID, "把标题改成订单管理", "{\"nodeIds\":[\"n_root\"]}", List.of("n_root"));
        assertNotNull(created.getId());
        assertEquals("s-turn-1", created.getSessionId());
        assertEquals(PAGE_ID, created.getPageId());
        assertEquals(PROJECT_ID, created.getProjectId());
        assertEquals("1001", created.getUserId());
        assertEquals("把标题改成订单管理", created.getTitle());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals(0, created.getTurnCount());
        assertEquals("[]", created.getHistoryJson());
        assertEquals("{\"nodeIds\":[\"n_root\"]}", created.getSelectionJson());
        assertEquals("[\"n_root\"]", created.getSelectedNodeIdsJson());
        assertEquals("1001", created.getCreatedBy());
        assertEquals(1, repository.rows.size());

        StudioAiSession again = service.getOrCreateForTurn(TENANT, USER_A, false, "s-turn-1",
                PAGE_ID, PROJECT_ID, "第二轮指令", "{}", List.of());
        assertEquals(created.getId(), again.getId(), "同一 sessionId 必须复用既有会话");
        assertEquals("把标题改成订单管理", again.getTitle(), "重复进入不得覆盖已保存的上下文");
        assertEquals(1, repository.rows.size());
    }

    @Test
    void rejectsInvalidSessionIdMissingPageAndCrossUserAccess() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);

        assertThrows(ServiceException.class, () -> service.getOrCreateForTurn(TENANT, USER_A, false,
                "bad id with space", PAGE_ID, PROJECT_ID, "指令", "{}", List.of()));
        assertThrows(ServiceException.class, () -> service.getOrCreateForTurn(TENANT, USER_A, false,
                "s-x", null, PROJECT_ID, "指令", "{}", List.of()));
        assertThrows(ServiceException.class, () -> service.getOrCreateForTurn(TENANT, null, false,
                "s-x", PAGE_ID, PROJECT_ID, "指令", "{}", List.of()));

        service.getOrCreateForTurn(TENANT, USER_A, false, "s-owned", PAGE_ID, PROJECT_ID, "指令", "{}", List.of());
        ServiceException denied = assertThrows(ServiceException.class, () -> service.getOrCreateForTurn(
                TENANT, USER_B, false, "s-owned", PAGE_ID, PROJECT_ID, "越权指令", "{}", List.of()));
        assertTrue(denied.getMessage().contains("无权访问"), denied.getMessage());
        ServiceException detailDenied = assertThrows(ServiceException.class,
                () -> service.getOwned(TENANT, USER_B, false, "s-owned"));
        assertTrue(detailDenied.getMessage().contains("无权访问"), detailDenied.getMessage());

        ServiceException pageMismatch = assertThrows(ServiceException.class, () -> service.getOrCreateForTurn(
                TENANT, USER_A, false, "s-owned", 99L, PROJECT_ID, "换页面", "{}", List.of()));
        assertTrue(pageMismatch.getMessage().contains("页面"), pageMismatch.getMessage());
    }

    @Test
    void adminCanAccessOtherUsersSession() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);
        service.getOrCreateForTurn(TENANT, USER_A, false, "s-owned", PAGE_ID, PROJECT_ID, "指令", "{}", List.of());

        StudioAiSession adminView = service.getOwned(TENANT, USER_B, true, "s-owned");
        assertEquals("s-owned", adminView.getSessionId());
        StudioAiSession adminTurn = service.getOrCreateForTurn(TENANT, USER_B, true, "s-owned",
                PAGE_ID, PROJECT_ID, "管理员接管", "{}", List.of());
        assertEquals(adminView.getId(), adminTurn.getId());
    }

    @Test
    void recordTurnUpdatesContextAndCapsHistoryAtTwentyTurns() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);
        StudioAiSession session = service.getOrCreateForTurn(TENANT, USER_A, false, "s-history",
                PAGE_ID, PROJECT_ID, "首轮", "{}", List.of());

        for (int i = 1; i <= 22; i++) {
            service.recordTurn(TENANT, USER_A, false, session, "第" + i + "轮指令",
                    List.of("style:n_root"), List.of(), List.of("n_root"), List.of(), 700L + i,
                    3 + i, "{\"nodeIds\":[\"n_root\"]}", List.of("n_root"),
                    "{\"added\":[],\"updated\":[\"n_root\"]}");
        }
        assertEquals(22, session.getTurnCount().intValue());
        assertEquals(722L, session.getLastDraftId().longValue());
        assertEquals(25, session.getBaseRevision().intValue());
        assertEquals("{\"nodeIds\":[\"n_root\"]}", session.getSelectionJson());
        assertEquals("[\"n_root\"]", session.getSelectedNodeIdsJson());
        assertEquals("{\"added\":[],\"updated\":[\"n_root\"]}", session.getLastPatchJson());
        assertNull(session.getLastErrorCode());
        assertEquals("ACTIVE", session.getStatus());

        List<Map<String, Object>> history = SessionContextAssembler.historyEntries(session.getHistoryJson());
        assertEquals(20, history.size(), "历史最多保留最近 20 轮");
        assertEquals(3, ((Number) history.get(0).get("turn")).intValue(), "最旧轮次应被裁剪");
        assertEquals(22, ((Number) history.get(19).get("turn")).intValue());
        assertEquals("第22轮指令", history.get(19).get("instruction"));
        assertEquals(22, repository.updateCount);
    }

    @Test
    void recordFailurePreservesHistoryDraftAndSelectionThenResetClearsIdempotently() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);
        StudioAiSession session = service.getOrCreateForTurn(TENANT, USER_A, false, "s-fail",
                PAGE_ID, PROJECT_ID, "首轮", "{\"nodeIds\":[\"n_root\"]}", List.of("n_root"));
        service.recordTurn(TENANT, USER_A, false, session, "改文案", List.of("props:n_root"),
                List.of(), List.of("n_root"), List.of(), 801L, 4,
                "{\"nodeIds\":[\"n_root\"]}", List.of("n_root"), "{\"ops\":[\"props:n_root\"]}");
        String historyBefore = session.getHistoryJson();

        service.recordFailure(TENANT, USER_A, false, session, "REVISION_CONFLICT");
        assertEquals("REVISION_CONFLICT", session.getLastErrorCode());
        assertEquals(historyBefore, session.getHistoryJson(), "失败不得清空历史轮次");
        assertEquals(801L, session.getLastDraftId().longValue(), "失败不得清空最近草稿");
        assertEquals(1, session.getTurnCount().intValue());
        assertEquals("{\"nodeIds\":[\"n_root\"]}", session.getSelectionJson(), "失败不得清空选区");
        assertEquals(4, session.getBaseRevision().intValue());

        assertThrows(ServiceException.class, () -> service.recordFailure(TENANT, USER_B, false, session, "X"));
        assertEquals("REVISION_CONFLICT", session.getLastErrorCode(), "越权失败记录不得改写错误码");

        StudioAiSession reset = service.resetOwned(TENANT, USER_A, false, "s-fail");
        assertEquals("[]", reset.getHistoryJson());
        assertEquals(0, reset.getTurnCount());
        assertNull(reset.getBaseRevision());
        assertNull(reset.getLastDraftId());
        assertNull(reset.getLastPatchJson());
        assertNull(reset.getLastErrorCode());
        assertEquals("{}", reset.getSelectionJson());
        assertEquals("[]", reset.getSelectedNodeIdsJson());
        assertEquals("ACTIVE", reset.getStatus());
        assertEquals("s-fail", reset.getSessionId(), "reset 保留会话身份");
        assertEquals(PAGE_ID, reset.getPageId(), "reset 保留页面绑定");
        assertEquals("1001", reset.getUserId());
        assertEquals("首轮", reset.getTitle());

        int updatesAfterFirstReset = repository.updateCount;
        StudioAiSession resetAgain = service.resetOwned(TENANT, USER_A, false, "s-fail");
        assertEquals(0, resetAgain.getTurnCount());
        assertEquals("[]", resetAgain.getHistoryJson());
        assertEquals(updatesAfterFirstReset + 1, repository.updateCount, "reset 幂等但不破坏数据");
    }

    @Test
    void listOwnedFiltersByOwnerAndClampsLimit() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);
        service.getOrCreateForTurn(TENANT, USER_A, false, "s-a1", PAGE_ID, PROJECT_ID, "a1", "{}", List.of());
        service.getOrCreateForTurn(TENANT, USER_A, false, "s-a2", 12L, PROJECT_ID, "a2", "{}", List.of());
        service.getOrCreateForTurn(TENANT, USER_B, false, "s-b1", PAGE_ID, PROJECT_ID, "b1", "{}", List.of());

        List<StudioAiSession> userAList = service.listOwned(TENANT, USER_A, false, null, null, null, 20);
        assertEquals(2, userAList.size());
        assertTrue(userAList.stream().allMatch(s -> "1001".equals(s.getUserId())));

        List<StudioAiSession> adminList = service.listOwned(TENANT, USER_B, true, null, null, null, 20);
        assertEquals(3, adminList.size(), "管理员可见租户内全部会话");

        List<StudioAiSession> pageFiltered = service.listOwned(TENANT, USER_A, false, PROJECT_ID, PAGE_ID, null, 20);
        assertEquals(1, pageFiltered.size());
        assertEquals("s-a1", pageFiltered.get(0).getSessionId());

        for (int i = 0; i < 55; i++) {
            service.getOrCreateForTurn(TENANT, USER_A, false, "s-bulk-" + i, 100L + i, PROJECT_ID,
                    "批量" + i, "{}", List.of());
        }
        assertEquals(50, service.listOwned(TENANT, USER_A, false, null, null, null, 500).size(),
                "list limit 必须夹紧到 50");
        assertEquals(20, service.listOwned(TENANT, USER_A, false, null, null, null, 0).size(),
                "limit<=0 使用默认 20");
    }

    @Test
    void getOwnedRejectsMissingOrInvalidSessionId() {
        InMemorySessionRepository repository = new InMemorySessionRepository();
        StudioAiSessionApplicationService service = new StudioAiSessionApplicationService(repository);
        assertThrows(ServiceException.class, () -> service.getOwned(TENANT, USER_A, false, " "));
        assertThrows(ServiceException.class, () -> service.getOwned(TENANT, USER_A, false, "bad id"));
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.getOwned(TENANT, USER_A, false, "s-not-exist"));
        assertTrue(missing.getMessage().contains("不存在"));
    }

    @Test
    void toViewParsesJsonFieldsAndDegradesMalformedWithoutLeakingRawText() {
        StudioAiSession session = new StudioAiSession()
                .setId(9L)
                .setSessionId("s-view")
                .setProjectId(PROJECT_ID)
                .setPageId(PAGE_ID)
                .setUserId("1001")
                .setTitle("视图")
                .setSelectedNodeIdsJson("[\"n_root\",\"n_child\"]")
                .setSelectionJson("{\"nodeIds\":[\"n_root\"]}")
                .setBaseRevision(3)
                .setLastDraftId(777L)
                .setLastPatchJson("{\"ops\":[\"style:n_root\"]}")
                .setHistoryJson("[{\"turn\":1,\"instruction\":\"改\"}]")
                .setTurnCount(1)
                .setStatus("ACTIVE")
                .setLastErrorCode(null)
                .setCreatedBy("1001")
                .setCreateTime(LocalDateTime.of(2026, 12, 27, 10, 0))
                .setUpdateTime(LocalDateTime.of(2026, 12, 27, 10, 5));
        Map<String, Object> view = StudioAiSessionApplicationService.toView(session);
        assertEquals("9", view.get("id"));
        assertEquals("s-view", view.get("sessionId"));
        assertEquals("7", view.get("projectId"));
        assertEquals("11", view.get("pageId"));
        assertEquals(List.of("n_root", "n_child"), view.get("selectedNodeIds"));
        assertEquals(Map.of("nodeIds", List.of("n_root")), view.get("selection"));
        assertEquals("777", view.get("lastDraftId"));
        assertEquals(Map.of("ops", List.of("style:n_root")), view.get("lastPatch"));
        assertEquals(1, ((List<?>) view.get("history")).size());
        assertEquals(3, view.get("baseRevision"));
        assertEquals(1, view.get("turnCount"));
        assertTrue(StudioAiSessionApplicationService.toView(null).isEmpty());

        StudioAiSession malformed = new StudioAiSession()
                .setSessionId("s-bad")
                .setSelectedNodeIdsJson("{broken-json")
                .setSelectionJson("not-json")
                .setLastPatchJson("[unclosed")
                .setHistoryJson("{invalid-history");
        Map<String, Object> fallback = StudioAiSessionApplicationService.toView(malformed);
        assertEquals(List.of(), fallback.get("selectedNodeIds"));
        assertEquals(Map.of(), fallback.get("selection"));
        assertEquals(Map.of(), fallback.get("lastPatch"));
        assertEquals(List.of(), fallback.get("history"));
        assertFalse(String.valueOf(fallback).contains("broken-json"), "畸形 JSON 不得原样回显: " + fallback);
        assertFalse(String.valueOf(fallback).contains("not-json"), "畸形 JSON 不得原样回显: " + fallback);
        assertFalse(String.valueOf(fallback).contains("invalid-history"), "畸形 JSON 不得原样回显: " + fallback);
        assertEquals(0, fallback.get("turnCount"));
    }

    @Test
    void sessionIdHelpersAndStringListParsing() {
        String generated = StudioAiSessionApplicationService.newSessionId();
        assertTrue(StudioAiSessionApplicationService.isValidSessionId(generated), generated);
        assertTrue(generated.startsWith("s-"));
        assertFalse(StudioAiSessionApplicationService.isValidSessionId(""));
        assertFalse(StudioAiSessionApplicationService.isValidSessionId("包含中文"));
        assertFalse(StudioAiSessionApplicationService.isValidSessionId("a".repeat(65)));
        assertEquals(List.of("n1", "n2"), StudioAiSessionApplicationService.parseStringList("[\"n1\", \"\", \" n2 \"]"));
        assertTrue(StudioAiSessionApplicationService.parseStringList("oops").isEmpty());
        assertTrue(StudioAiSessionApplicationService.parseStringList(null).isEmpty());
    }

    private static final class InMemorySessionRepository implements StudioAiSessionRepository {
        final List<StudioAiSession> rows = new ArrayList<>();
        private long sequence = 1L;
        int updateCount;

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
            updateCount++;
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
