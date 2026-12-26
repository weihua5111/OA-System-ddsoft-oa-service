package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.flowengine.system.service.D5ActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** D5 执行扩展：supports 24 码精确匹配、参数归一化与委派、缺端口快速失败、未知 action 拒绝。 */
@Tag("local")
class D5ActionExtensionTest {

    private static final String[] CODES = {
            "d50101.project.query", "d50101.project.plan.draft", "d50101.project.status.transit",
            "d50102.risk.query", "d50102.budget.analyze", "d50102.risk.mitigate",
            "d50201.task.query", "d50201.task.ai.breakdown", "d50201.task.accept",
            "d50301.okr.query", "d50301.okr.draft", "d50301.okr.align",
            "d50302.okr.review.query", "d50302.okr.score.suggest", "d50302.okr.score.finalize",
            "d50401.indicator.query", "d50401.indicator.lineage", "d50401.indicator.govern",
            "d50402.indicator.ask", "d50402.indicator.anomaly", "d50402.indicator.ops.retry",
            "d50501.report.query", "d50501.report.summary", "d50501.report.subscribe"
    };

    private static final String[] NEW_CODES = {
            "project.create", "project.detail", "project.form.template.list", "project.issue.create",
            "project.issue.list", "project.list", "project.member.add", "project.member.list",
            "project.milestone.list", "project.risk.list", "project.stage.list", "project.update",
            "okr.checkin.create", "okr.checkin.list", "okr.cycle.list", "okr.delete", "okr.detail",
            "okr.kr.create", "okr.kr.list", "okr.kr.update", "okr.objective.create", "okr.objective.list",
            "okr.plan.create", "okr.plan.list", "okr.review.list", "okr.update"
    };

    private final D5ActionPort port = mock(D5ActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private D5ActionExtension extension() {
        return new D5ActionExtension(provider(port));
    }

    @Test
    void supportsExactlyTheTwentyFourD5Codes() {
        D5ActionExtension ext = extension();
        assertEquals(24, CODES.length);
        for (String code : CODES) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("d50101.project.query.extra"));
        assertFalse(ext.supports("d50101.project"));
        assertFalse(ext.supports("d8.content.query"));
        assertFalse(ext.supports(null));
    }

    @Test
    void unknownActionAndMissingPortFailFast() {
        D5ActionExtension ext = extension();
        IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("unknown.action", Map.of(), "t1", 1L));
        assertTrue(unknown.getMessage().contains("[D5_UNSUPPORTED_ACTION]"));

        D5ActionExtension noPort = new D5ActionExtension(provider(null));
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> noPort.execute("d50101.project.query", Map.of(), "t1", 1L));
        assertTrue(missing.getMessage().contains("[D5_PORT_UNAVAILABLE]"));
    }

    @Test
    void pmActionsNormalizeArgumentsAndPassRequestKey() {
        Map<String, Object> read = Map.of("items", List.of(), "count", 0);
        when(port.queryProjects(any(), any(), any(), any())).thenReturn(read);
        when(port.draftProjectPlan(any(), any(), any(), any())).thenReturn(Map.of("status", "DRAFT"));
        when(port.transitProjectStatus(any(), any(), any(), any())).thenReturn(Map.of("status", "active"));

        D5ActionExtension ext = extension();
        assertEquals(read, ext.execute("d50101.project.query",
                Map.of("keyword", " 平台 ", "status", "active", "pageNum", "2", "pageSize", "10"), "t1", 1L));
        verify(port).queryProjects("平台", "active", 2, 10);

        ext.execute("d50101.project.plan.draft", Map.of("projectName", " 中台 ", "description", "说明",
                "ownerId", "103", "requestKey", "rk-p1"), "t1", 1L);
        verify(port).draftProjectPlan("中台", "说明", 103L, "rk-p1");

        ext.execute("d50101.project.status.transit", Map.of("projectId", "8201",
                "toStatus", "pending_review", "note", "提交评审", "requestKey", "rk-p2"), "t1", 1L);
        verify(port).transitProjectStatus(8201L, "pending_review", "提交评审", "rk-p2");
    }

    @Test
    void riskAndBudgetActionsDelegate() {
        when(port.queryRisks(any(), any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.analyzeBudget(any())).thenReturn(Map.of("projectId", 5L));
        when(port.mitigateRisk(any(), any(), any(), any())).thenReturn(Map.of("status", "closed"));

        D5ActionExtension ext = extension();
        ext.execute("d50102.risk.query", Map.of("projectId", "5", "level", "red", "status", "open"), "t1", 1L);
        verify(port).queryRisks(5L, "red", "open");

        ext.execute("d50102.budget.analyze", Map.of("projectId", "5"), "t1", 1L);
        verify(port).analyzeBudget(5L);

        ext.execute("d50102.risk.mitigate", Map.of("riskId", "9", "strategy", "mitigate",
                "status", "closed", "requestKey", "rk-r1"), "t1", 1L);
        verify(port).mitigateRisk(9L, "mitigate", "closed", "rk-r1");
    }

    @Test
    void taskActionsDelegate() {
        when(port.queryTasks(any(), any(), any(), any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.draftTaskBreakdown(any(), any(), any(), any())).thenReturn(Map.of("status", "DRAFT"));
        when(port.acceptTask(any(), any(), any(), any())).thenReturn(Map.of("decision", "PASS"));

        D5ActionExtension ext = extension();
        ext.execute("d50201.task.query", Map.of("keyword", "联调", "status", "待验收",
                "projectId", "7", "pageNum", "1", "pageSize", "15"), "t1", 1L);
        verify(port).queryTasks("联调", "待验收", 7L, 1, 15);

        ext.execute("d50201.task.ai.breakdown", Map.of("parentTaskId", "3", "title", "接口联调",
                "description", "分解", "requestKey", "rk-t1"), "t1", 1L);
        verify(port).draftTaskBreakdown(3L, "接口联调", "分解", "rk-t1");

        ext.execute("d50201.task.accept", Map.of("taskId", "4", "decision", "PASS",
                "comment", "通过", "requestKey", "rk-t2"), "t1", 1L);
        verify(port).acceptTask(4L, "PASS", "通过", "rk-t2");
    }

    @Test
    void okrActionsNormalizeDecimalLongAndRequestKey() {
        when(port.queryOkrs(any(), any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.draftOkr(any(), any(), any(), any())).thenReturn(Map.of("status", "DRAFT"));
        when(port.alignOkr(any(), any(), any(), any())).thenReturn(Map.of("status", "ALIGNED"));
        when(port.queryOkrReviews(any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.suggestOkrScore(any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.finalizeOkrScore(any(), any(), any(), any())).thenReturn(Map.of("status", "FINALIZED"));

        D5ActionExtension ext = extension();
        ext.execute("d50301.okr.query", Map.of("cycleId", "1901", "status", "active"), "t1", 1L);
        verify(port).queryOkrs(1901L, "active", null);

        ext.execute("d50301.okr.draft", Map.of("cycleId", "1901", "title", "营收增长",
                "ownerId", "12", "requestKey", "rk-o1"), "t1", 1L);
        verify(port).draftOkr(1901L, "营收增长", 12L, "rk-o1");

        ext.execute("d50301.okr.align", Map.of("objectiveId", "101", "targetObjectiveId", "102",
                "relationType", "ALIGN", "requestKey", "rk-o2"), "t1", 1L);
        verify(port).alignOkr(101L, 102L, "ALIGN", "rk-o2");

        ext.execute("d50302.okr.review.query", Map.of("objectiveId", "101", "reviewType", "submitted"), "t1", 1L);
        verify(port).queryOkrReviews(101L, "submitted");

        ext.execute("d50302.okr.score.suggest", Map.of("objectiveId", "101"), "t1", 1L);
        verify(port).suggestOkrScore(101L);

        ext.execute("d50302.okr.score.finalize", Map.of("objectiveId", "101", "score", "88.5",
                "comment", "确认", "requestKey", "rk-o3"), "t1", 1L);
        verify(port).finalizeOkrScore(101L, new BigDecimal("88.5"), "确认", "rk-o3");
    }

    @Test
    void indicatorActionsDelegate() {
        when(port.queryIndicators(any(), any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.queryIndicatorLineage(any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.governIndicator(any(), any(), any(), any())).thenReturn(Map.of("status", "停用"));
        when(port.askIndicator(any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.detectIndicatorAnomaly(any(), any(), any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.retryIngest(any(), any())).thenReturn(Map.of("status", "重试中"));

        D5ActionExtension ext = extension();
        ext.execute("d50401.indicator.query", Map.of("keyword", "营业", "domain", "业务指标",
                "status", "启用"), "t1", 1L);
        verify(port).queryIndicators("营业", "业务指标", "启用");

        ext.execute("d50401.indicator.lineage", Map.of("indicatorId", "I01", "direction", "UPSTREAM"), "t1", 1L);
        verify(port).queryIndicatorLineage("I01", "UPSTREAM");

        ext.execute("d50401.indicator.govern", Map.of("indicatorId", "I01", "status", "停用",
                "caliber", "新口径", "requestKey", "rk-i1"), "t1", 1L);
        verify(port).governIndicator("I01", "停用", "新口径", "rk-i1");

        ext.execute("d50402.indicator.ask", Map.of("question", "营业收入口径是什么"), "t1", 1L);
        verify(port).askIndicator("营业收入口径是什么", null);

        ext.execute("d50402.indicator.anomaly", Map.of("indicatorId", "I01", "statYear", "2026",
                "monthNo", "6", "threshold", "0.15"), "t1", 1L);
        verify(port).detectIndicatorAnomaly("I01", 2026, 6, new BigDecimal("0.15"));

        ext.execute("d50402.indicator.ops.retry", Map.of("ingestId", "1497", "requestKey", "rk-i2"), "t1", 1L);
        verify(port).retryIngest(1497L, "rk-i2");
    }

    @Test
    void reportActionsDelegate() {
        when(port.queryDailyReports(any(), any(), any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.summarizeReport(any())).thenReturn(Map.of("items", List.of(), "count", 0));
        when(port.draftReportSubscription(any(), any(), any(), any())).thenReturn(Map.of("status", "DRAFT"));

        D5ActionExtension ext = extension();
        ext.execute("d50501.report.query", Map.of("statYear", "2026", "deptId", "103", "limit", "20"), "t1", 1L);
        verify(port).queryDailyReports(2026, 103L, 20);

        ext.execute("d50501.report.summary", Map.of("projectId", "820000000000000006"), "t1", 1L);
        verify(port).summarizeReport(820000000000000006L);

        ext.execute("d50501.report.subscribe", Map.of("indicatorId", "I01", "channel", "inbox",
                "cron", "每日 08:00", "requestKey", "rk-s1"), "t1", 1L);
        verify(port).draftReportSubscription("I01", "inbox", "每日 08:00", "rk-s1");
    }

    @Test
    void missingRequiredParamsAndRequestKeyPassthrough() {
        D5ActionExtension ext = extension();
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d50101.project.plan.draft", Map.of("requestKey", "rk"), "t1", 1L))
                .getMessage().contains("projectName"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d50102.budget.analyze", Map.of("projectId", "not-number"), "t1", 1L))
                .getMessage().contains("[D5_PARAM_INVALID]"));

        when(port.acceptTask(any(), any(), any(), any())).thenReturn(Map.of("status", "SUCCESS"));
        ext.execute("d50201.task.accept", Map.of("taskId", "4", "decision", "PASS"), "t1", 1L);
        verify(port).acceptTask(4L, "PASS", null, null);
    }

    @Test
    void supportsExactlyTheTwentySixLegacyCodes() {
        D5ActionExtension ext = extension();
        assertEquals(26, NEW_CODES.length);
        for (String code : NEW_CODES) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("project.create.extra"));
        assertFalse(ext.supports("project"));
        assertFalse(ext.supports("okr.delete.more"));
        assertFalse(ext.supports("okr"));
        assertFalse(ext.supports("d50101.project.query.extra"));
    }

    @Test
    void projectActionsNormalizeArgumentsAndDelegate() {
        Map<String, Object> read = Map.of("items", List.of(), "count", 0);
        when(port.createProject(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("projectId", "1", "code", "PRJ-1", "name", "中台", "created", true));
        when(port.getProjectDetail(any())).thenReturn(Map.of("projectId", "8201"));
        when(port.listProjectFormTemplates(any(), any())).thenReturn(read);
        when(port.createProjectIssue(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("issueId", "2", "issueCode", "ISS-2", "created", true));
        when(port.listProjectIssues(any(), any(), any())).thenReturn(read);
        when(port.listProjects(any(), any())).thenReturn(read);
        when(port.addProjectMember(any(), any(), any(), any()))
                .thenReturn(Map.of("projectId", "8201", "userId", "12", "added", true));
        when(port.listProjectMembers(any())).thenReturn(read);
        when(port.listProjectMilestones(any())).thenReturn(read);
        when(port.listProjectRisks(any())).thenReturn(read);
        when(port.listProjectStages(any())).thenReturn(read);
        when(port.updateProject(any(), any(), any(), any(), any()))
                .thenReturn(Map.of("projectId", "8201", "updated", true));

        D5ActionExtension ext = extension();
        assertEquals("PRJ-1", ext.execute("project.create", Map.of("name", " 中台 ", "typeId", "3",
                "description", "说明", "plannedStart", "2026-01-01", "plannedEnd", "2026-12-31",
                "visibility", "public"), "t1", 1L).get("code"));
        verify(port).createProject("中台", "说明", "2026-01-01", "2026-12-31", "public", 3L, null);

        ext.execute("project.detail", Map.of("id", "8201"), "t1", 1L);
        verify(port).getProjectDetail(8201L);

        ext.execute("project.form.template.list", Map.of("keyword", " 立项 ", "limit", "10"), "t1", 1L);
        verify(port).listProjectFormTemplates("立项", 10);

        ext.execute("project.issue.create", Map.of("projectId", "8201", "title", " 风险问题 ",
                "description", "说明", "issueType", "general", "priority", "P1", "targetDate", "2026-06-01"),
                "t1", 1L);
        verify(port).createProjectIssue(8201L, "风险问题", "说明", "general", "P1", "2026-06-01", null);

        ext.execute("project.issue.list", Map.of("projectId", "8201", "keyword", "接口", "limit", "5"), "t1", 1L);
        verify(port).listProjectIssues(8201L, "接口", 5);

        ext.execute("project.list", Map.of("keyword", " 平台 ", "limit", "20"), "t1", 1L);
        verify(port).listProjects("平台", 20);

        ext.execute("project.member.add", Map.of("projectId", "8201", "userId", "12", "roleCode", "member"),
                "t1", 1L);
        verify(port).addProjectMember(8201L, 12L, "member", null);

        ext.execute("project.member.list", Map.of("id", "8201"), "t1", 1L);
        verify(port).listProjectMembers(8201L);
        ext.execute("project.milestone.list", Map.of("id", "8201"), "t1", 1L);
        verify(port).listProjectMilestones(8201L);
        ext.execute("project.risk.list", Map.of("id", "8201"), "t1", 1L);
        verify(port).listProjectRisks(8201L);
        ext.execute("project.stage.list", Map.of("id", "8201"), "t1", 1L);
        verify(port).listProjectStages(8201L);

        ext.execute("project.update", Map.of("id", "8201", "name", "新名称", "description", "新描述",
                "version", "7"), "t1", 1L);
        verify(port).updateProject(8201L, "新名称", "新描述", 7, null);
    }

    @Test
    void okrActionsNormalizeArgumentsAndDelegate() {
        Map<String, Object> read = Map.of("items", List.of(), "count", 0);
        when(port.createOkrCheckin(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("checkinId", "1", "created", true));
        when(port.listOkrCheckins(any(), any(), any())).thenReturn(read);
        when(port.listOkrCycles()).thenReturn(read);
        when(port.deleteOkrObjective(any(), any())).thenReturn(Map.of("objectiveId", "101", "deleted", true));
        when(port.getOkrDetail(any())).thenReturn(Map.of("objectiveId", "101"));
        when(port.createOkrKeyResult(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("krId", "201", "krNo", "KR-1", "created", true));
        when(port.listOkrKeyResults(any())).thenReturn(read);
        when(port.updateOkrKeyResult(any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("krId", "201", "updated", true));
        when(port.createOkrObjective(any(), any(), any(), any(), any()))
                .thenReturn(Map.of("objectiveId", "101", "cycleId", "1901", "title", "增长", "created", true));
        when(port.listOkrObjectives(any())).thenReturn(read);
        when(port.createOkrPlan(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("planId", "301", "created", true));
        when(port.listOkrPlans(any())).thenReturn(read);
        when(port.listOkrReviews(any(), any())).thenReturn(read);
        when(port.updateOkrObjective(any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("objectiveId", "101", "updated", true));

        D5ActionExtension ext = extension();
        ext.execute("okr.checkin.create", Map.of("krId", "201", "currentValue", "68.5",
                "confidence", "on_track", "progressDesc", "按期", "planId", "301", "taskId", "401"), "t1", 1L);
        verify(port).createOkrCheckin(201L, new BigDecimal("68.5"), "on_track", "按期", 301L, 401L, null);

        ext.execute("okr.checkin.list", Map.of("objectiveId", "101", "krId", "201", "limit", "10"), "t1", 1L);
        verify(port).listOkrCheckins(101L, 201L, 10);
        ext.execute("okr.cycle.list", Map.of(), "t1", 1L);
        verify(port).listOkrCycles();
        ext.execute("okr.delete", Map.of("id", "101"), "t1", 1L);
        verify(port).deleteOkrObjective(101L, null);
        ext.execute("okr.detail", Map.of("id", "101"), "t1", 1L);
        verify(port).getOkrDetail(101L);

        ext.execute("okr.kr.create", Map.of("objectiveId", "101", "title", " 营收 ", "description", "描述",
                "unit", "万元", "startValue", "0", "targetValue", "100", "currentValue", "20"), "t1", 1L);
        verify(port).createOkrKeyResult(101L, "营收", "描述", "万元", BigDecimal.ZERO,
                new BigDecimal("100"), new BigDecimal("20"), null);

        ext.execute("okr.kr.list", Map.of("objectiveId", "101"), "t1", 1L);
        verify(port).listOkrKeyResults(101L);

        ext.execute("okr.kr.update", Map.of("krId", "201", "title", "新KR", "currentValue", "80",
                "status", "active", "confidence", "at_risk"), "t1", 1L);
        verify(port).updateOkrKeyResult(201L, "新KR", new BigDecimal("80"), "active", "at_risk", null);

        ext.execute("okr.objective.create", Map.of("title", " 增长 ", "description", "说明",
                "cycleId", "1901", "weight", "0.8"), "t1", 1L);
        verify(port).createOkrObjective("增长", "说明", 1901L, new BigDecimal("0.8"), null);

        ext.execute("okr.objective.list", Map.of("limit", "8"), "t1", 1L);
        verify(port).listOkrObjectives(8);

        List<Map<String, Object>> tasks = List.of(Map.of("title", "任务一", "ownerId", "12"));
        ext.execute("okr.plan.create", Map.of("objectiveId", "101", "krId", "201", "title", "行动计划",
                "description", "说明", "startDate", "2026-01-01", "endDate", "2026-03-01", "tasks", tasks), "t1", 1L);
        verify(port).createOkrPlan(101L, 201L, "行动计划", "说明", "2026-01-01", "2026-03-01", tasks, null);

        ext.execute("okr.plan.list", Map.of("objectiveId", "101"), "t1", 1L);
        verify(port).listOkrPlans(101L);

        ext.execute("okr.review.list", Map.of("keyword", " 季度 ", "limit", "12"), "t1", 1L);
        verify(port).listOkrReviews("季度", 12);

        ext.execute("okr.update", Map.of("id", "101", "title", "新目标", "description", "新描述",
                "status", "active", "progress", "65"), "t1", 1L);
        verify(port).updateOkrObjective(101L, "新目标", "新描述", "active", 65, null);
    }

    @Test
    void legacyActionsRejectMissingRequiredParameters() {
        D5ActionExtension ext = extension();
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ext.execute("project.create", Map.of("name", "中台"), "t1", 1L))
                .getMessage().contains("typeId"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ext.execute("project.update", Map.of("id", "8201", "version", "not-number"), "t1", 1L))
                .getMessage().contains("[D5_PARAM_INVALID]"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ext.execute("okr.plan.create", Map.of("objectiveId", "101", "krId", "201",
                        "title", "计划", "tasks", List.of()), "t1", 1L))
                .getMessage().contains("tasks"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ext.execute("okr.checkin.create", Map.of("krId", "201"), "t1", 1L))
                .getMessage().contains("currentValue"));
    }
}
