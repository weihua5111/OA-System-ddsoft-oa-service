package org.flowengine.studio.application.ai.generation;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.ai.generation.DraftNavigationEvent;
import org.flowengine.studio.domain.ai.generation.DraftPagePlan;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-09 WP1 编排验收：
 * ① NEW_PROJECT 批量模块生成（pages + events）落目标草稿与 draft 事件；
 * ② NEW_PAGE 单页生成落目标草稿；
 * ③ 模块页校验失败不落草稿；④ 目标参数非法快速失败；⑤ run 归属查询/取消。
 * 20261227-chenweihua
 */
@Tag("local")
class StudioAiGenerationTargetTest {

    private static final String MODULE_CONTENT = """
            {"pages":[
              {"key":"list","name":"订单列表","role":"list","nodes":[
                {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
                 "rotate":0,"style":{"color":"#111827","fontSize":16},"props":{"text":"订单列表"}},
                {"id":"btn_new","type":"button","parentId":null,"name":"新建","left":40,"top":96,"width":120,"height":32,
                 "rotate":0,"style":{},"props":{"text":"新建"}}
              ]},
              {"key":"detail","name":"订单详情","role":"detail","nodes":[
                {"id":"n_detail","type":"text","parentId":null,"name":"详情","left":40,"top":32,"width":320,"height":40,
                 "rotate":0,"style":{},"props":{"text":"订单详情"}}
              ]}
            ],
            "events":[{"from":"list","nodeId":"btn_new","trigger":"click","to":"detail"}]}""";

    private static final String BAD_MODULE_CONTENT = """
            {"pages":[
              {"key":"list","name":"订单列表","role":"list","nodes":[
                {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
                 "rotate":0,"style":{},"props":{"text":"订单列表"}}
              ]},
              {"key":"detail","name":"订单详情","role":"detail","nodes":[
                {"id":"n_bad","type":"bogus-widget","parentId":null,"name":"坏节点","left":40,"top":32,"width":320,
                 "height":40,"rotate":0,"style":{},"props":{}}
              ]}
            ]}""";

    private GenerationTestSupport.Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new GenerationTestSupport.Fixture();
    }

    @Test
    void newProjectRunProducesModuleDraftWithPagesAndEvents() {
        fixture.modelPort.then(MODULE_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PROJECT, null, null,
                "session-1", null, null, "做一个订单管理模块：列表和详情", "{}", "{}", 2048, null, null, 5000L,
                "NEW_PROJECT", "订单管理", "design", "tpl-1", null);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertTrue(fixture.pagePortCalls.isEmpty(), "新建项目不加载既有页面快照");
        List<String> names = events.stream().map(GenerationEvent::name).toList();
        assertTrue(names.contains("draft"), names.toString());
        GenerationEvent draftEvent = events.stream().filter(e -> "draft".equals(e.name())).findFirst().orElseThrow();
        assertEquals("NEW_PROJECT", draftEvent.data().get("targetType"));
        assertEquals(666L, draftEvent.data().get("draftId"));
        assertEquals(0, draftEvent.data().get("baseRevision"));

        ArgumentCaptor<String> targetTypeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> projectIdCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<String> projectNameCaptor = ArgumentCaptor.forClass(String.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DraftPagePlan>> pagesCaptor = ArgumentCaptor.forClass((Class) List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DraftNavigationEvent>> eventsCaptor = ArgumentCaptor.forClass((Class) List.class);
        verify(fixture.draftService).createTargetDraft(eq(GenerationTestSupport.TENANT),
                eq(GenerationTestSupport.USER_ID), eq(false), targetTypeCaptor.capture(), projectIdCaptor.capture(),
                projectNameCaptor.capture(), eq("design"), any(), eq("mock:model-a"), eq("做一个订单管理模块：列表和详情"),
                pagesCaptor.capture(), eventsCaptor.capture(), eq("tpl-1"), isNull());

        assertEquals("NEW_PROJECT", targetTypeCaptor.getValue());
        assertEquals(null, projectIdCaptor.getValue());
        assertEquals("订单管理", projectNameCaptor.getValue());
        List<DraftPagePlan> pages = pagesCaptor.getValue();
        assertEquals(2, pages.size());
        assertEquals("list", pages.get(0).key());
        assertEquals("订单列表", pages.get(0).name());
        assertEquals(2, pages.get(0).nodes().size());
        assertEquals("detail", pages.get(1).key());
        assertEquals(1, pages.get(1).nodes().size());
        List<DraftNavigationEvent> navEvents = eventsCaptor.getValue();
        assertEquals(1, navEvents.size());
        assertEquals("list", navEvents.get(0).from());
        assertEquals("btn_new", navEvents.get(0).nodeId());
        assertEquals("click", navEvents.get(0).trigger());
        assertEquals("detail", navEvents.get(0).to());

        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.SUCCEEDED.name(), run.getStatus());
        assertEquals(666L, run.getDraftId());
        assertTrue(run.getRequestSummaryJson().contains("\"targetType\":\"NEW_PROJECT\""));
        assertTrue(run.getRequestSummaryJson().contains("\"projectName\":\"订单管理\""));
        assertTrue(run.getRequestSummaryJson().contains("\"templateId\":\"tpl-1\""));
        assertTrue(run.getResultSummaryJson().contains("\"targetType\":\"NEW_PROJECT\""));
        assertTrue(fixture.modelPort.requests.get(0).userPrompt().contains("tpl-1"));
        assertTrue(fixture.modelPort.requests.get(0).userPrompt().contains("项目名称：订单管理"));
        verify(fixture.draftService, never()).createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any());
    }

    @Test
    void newPageRunFromProjectIdUsesSinglePageOutputAndCreatesTargetDraft() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE, GenerationTestSupport.PROJECT_ID,
                null, "session-1", null, null, "新建一个订单列表页", "{}", "{}", 1024, null, null, 5000L);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        GenerationEvent draftEvent = events.stream().filter(e -> "draft".equals(e.name())).findFirst().orElseThrow();
        assertEquals("NEW_PAGE", draftEvent.data().get("targetType"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DraftPagePlan>> pagesCaptor = ArgumentCaptor.forClass((Class) List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DraftNavigationEvent>> eventsCaptor = ArgumentCaptor.forClass((Class) List.class);
        verify(fixture.draftService).createTargetDraft(eq(GenerationTestSupport.TENANT),
                eq(GenerationTestSupport.USER_ID), eq(false), eq("NEW_PAGE"),
                eq(GenerationTestSupport.PROJECT_ID), isNull(), isNull(), isNull(), eq("mock:model-a"),
                eq("新建一个订单列表页"), pagesCaptor.capture(), eventsCaptor.capture(), isNull(), isNull());
        List<DraftPagePlan> pages = pagesCaptor.getValue();
        assertEquals(1, pages.size());
        assertEquals("main", pages.get(0).key());
        assertEquals(2, pages.get(0).nodes().size());
        assertTrue(eventsCaptor.getValue().isEmpty());
        assertEquals(GenerationTestSupport.PROJECT_ID, fixture.repository.rows.get(0).getProjectId());
    }

    @Test
    void invalidModulePageFailsValidationWithoutCreatingDraft() {
        fixture.modelPort.then(BAD_MODULE_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PROJECT, null, null,
                "session-1", null, null, "做一个订单管理模块", "{}", "{}", 2048, null, null, 5000L,
                "NEW_PROJECT", "订单管理", "design", null, null);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("VALIDATION_FAILED", result.errorCode());
        assertTrue(events.stream().noneMatch(e -> "draft".equals(e.name())));
        verify(fixture.draftService, never()).createTargetDraft(any(), anyLong(), anyBoolean(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any());
        assertEquals(3, fixture.modelPort.requests.size(), "初始 1 次 + 修复 2 轮");
        boolean prefixed = events.stream()
                .filter(e -> "validation".equals(e.name()))
                .anyMatch(e -> String.valueOf(e.data().get("errors")).contains("pages[1]"));
        assertTrue(prefixed, "多页校验错误必须带 pages[1] 前缀: " + events);
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals("FAILED", run.getStatus());
        assertEquals(null, run.getDraftId());
    }

    @Test
    void invalidTargetArgumentsFailBeforeModelCallAndNeverCreateDraft() {
        // NEW_PAGE 缺少 projectId
        GenerationRunCommand missingProject = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE, null, null,
                "session-1", null, null, "新建页面", "{}", "{}", 1024, null, null, 5000L,
                "NEW_PAGE", null, null, null, null);
        GenerationRunResult r1 = fixture.service.run(missingProject, new GenerationCancelToken(), e -> { });
        assertEquals(GenerationStatus.FAILED, r1.status());
        assertEquals("GENERATION_FAILED", r1.errorCode());
        assertTrue(fixture.modelPort.requests.isEmpty());

        // NEW_PROJECT 不应指定 pageId
        GenerationRunCommand projectWithPage = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PROJECT, null,
                GenerationTestSupport.PAGE_ID, "session-1", null, null, "新建项目", "{}", "{}", 1024, null, null,
                5000L, "NEW_PROJECT", "订单管理", "design", null, null);
        GenerationRunResult r2 = fixture.service.run(projectWithPage, new GenerationCancelToken(), e -> { });
        assertEquals(GenerationStatus.FAILED, r2.status());
        assertEquals("GENERATION_FAILED", r2.errorCode());
        assertTrue(fixture.pagePortCalls.isEmpty(), "非法目标参数不应加载页面快照");
        assertTrue(fixture.modelPort.requests.isEmpty());

        // 不支持的 targetType
        GenerationRunCommand badType = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE, 7L, null,
                "session-1", null, null, "x", "{}", "{}", 1024, null, null, 5000L,
                "WHATEVER", null, null, null, null);
        GenerationRunResult r3 = fixture.service.run(badType, new GenerationCancelToken(), e -> { });
        assertEquals(GenerationStatus.FAILED, r3.status());
        assertEquals("GENERATION_FAILED", r3.errorCode());
        assertTrue(fixture.modelPort.requests.isEmpty());
        verify(fixture.draftService, never()).createTargetDraft(any(), anyLong(), anyBoolean(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void ownedRunQueriesEnforceOwnershipAndOwnedCancelChecksOwnership() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), e -> { });
        String runId = result.runId();
        assertNotNull(fixture.service.getRunOwned(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID,
                false, runId));
        List<StudioAiGeneration> own = fixture.service.listRunsOwned(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, null, null, null, 20);
        assertEquals(1, own.size());
        assertEquals(runId, own.get(0).getRunId());

        assertTrue(fixture.service.listRunsOwned(GenerationTestSupport.TENANT, 2002L, false, null, null, null, 20)
                .isEmpty());
        ServiceException denied = assertThrows(ServiceException.class,
                () -> fixture.service.getRunOwned(GenerationTestSupport.TENANT, 2002L, false, runId));
        assertTrue(denied.getMessage().contains("无权访问"));
        assertThrows(ServiceException.class,
                () -> fixture.service.cancelOwned(GenerationTestSupport.TENANT, 2002L, false, runId));
        assertFalse(fixture.service.cancelOwned(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID,
                false, runId), "已结束的 run 取消应幂等返回 false");
        assertEquals(1, fixture.service.listRunsOwned(GenerationTestSupport.TENANT, 2002L, true, null, null, null, 20)
                .size(), "管理员可见全部 run");
    }
}
