package org.flowengine.web.service;

import org.flowengine.system.service.impl.ImAiReplyRecommendService;
import org.flowengine.system.service.impl.ImAiWorkspaceService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * IM AI 工作台 Action 执行器扩展单测（IM-AI-NATIVE-4.0）：
 * 21 条 action 精确匹配、参数归一（数字/布尔字符串容错、body Map 字段名与冻结契约一致）、
 * 缺必填参数抛 IllegalArgumentException、未装配服务显式抛错。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImAiWorkspaceActionExtensionTest {

    @Mock ImAiWorkspaceService workspaceService;
    @Mock ImAiReplyRecommendService recommendService;

    private static final List<String> ALL_ACTIONS = List.of(
            "im.unread.aggregate",
            "im.todo.list",
            "im.digest.generate",
            "im.digest.sub.get",
            "im.digest.history",
            "im.takeover.rule.list",
            "im.ai.audit.list",
            "im.faq.list",
            "im.reply.recommend",
            "im.faq.draft",
            "im.faq.hit",
            "im.digest.check",
            "im.todo.persist",
            "im.todo.complete",
            "im.todo.remove",
            "im.todo.schedule",
            "im.digest.sub.save",
            "im.takeover.rule.save",
            "im.takeover.rule.delete",
            "im.faq.save",
            "im.faq.delete");

    private static final class Provider<T> implements ObjectProvider<T> {
        private final T target;
        Provider(T target) { this.target = target; }
        @Override public T getIfAvailable() { return target; }
    }

    private ImAiWorkspaceActionExtension extension() {
        return new ImAiWorkspaceActionExtension(new Provider<>(workspaceService), new Provider<>(recommendService));
    }

    @Test
    void shouldSupportAll21RegisteredActionsOnly() {
        ImAiWorkspaceActionExtension ext = extension();
        assertEquals(21, ALL_ACTIONS.size());
        for (String action : ALL_ACTIONS) {
            assertTrue(ext.supports(action), "应支持 " + action);
        }
        assertFalse(ext.supports("im.message.send"));
        assertFalse(ext.supports("im.reply.draft"));
        assertFalse(ext.supports(""));
        assertFalse(ext.supports(null));
    }

    @Test
    void shouldDelegateReadActionsWithNormalizedArgs() {
        ImAiWorkspaceActionExtension ext = extension();
        Map<String, Object> ok = Map.of("success", true);
        when(workspaceService.unreadAggregate(10)).thenReturn(ok);
        when(workspaceService.todoList("S1", "PENDING", 20)).thenReturn(ok);
        when(workspaceService.digest(anyMap())).thenReturn(ok);
        when(workspaceService.digestSubGet()).thenReturn(ok);
        when(workspaceService.digestHistory(5)).thenReturn(ok);
        when(workspaceService.ruleList()).thenReturn(ok);
        when(workspaceService.auditList(30)).thenReturn(ok);
        when(recommendService.faqList("报销")).thenReturn(ok);
        when(recommendService.recommendReply("S1", "group", "怎么报销", 4)).thenReturn(ok);

        assertEquals(ok, ext.execute("im.unread.aggregate", Map.of("limit", "10"), "000000", 1L));
        assertEquals(ok, ext.execute("im.todo.list",
                Map.of("sessionId", "S1", "status", "PENDING", "limit", 20), "000000", 1L));
        assertEquals(ok, ext.execute("im.digest.generate",
                Map.of("useModel", "true", "limit", "5"), "000000", 1L));
        assertEquals(ok, ext.execute("im.digest.sub.get", Map.of(), "000000", 1L));
        assertEquals(ok, ext.execute("im.digest.history", Map.of("limit", "5"), "000000", 1L));
        assertEquals(ok, ext.execute("im.takeover.rule.list", Map.of(), "000000", 1L));
        assertEquals(ok, ext.execute("im.ai.audit.list", Map.of("limit", "30"), "000000", 1L));
        assertEquals(ok, ext.execute("im.faq.list", Map.of("keyword", "报销"), "000000", 1L));
        assertEquals(ok, ext.execute("im.reply.recommend",
                Map.of("sessionId", "S1", "sessionType", "group", "query", "怎么报销", "limit", "4"), "000000", 1L));

        ArgumentCaptor<Map<String, Object>> captor = mapCaptor();
        verify(workspaceService).digest(captor.capture());
        assertEquals(Map.of("useModel", true, "limit", 5), captor.getValue());
        verify(workspaceService).unreadAggregate(10);
        verify(workspaceService).todoList("S1", "PENDING", 20);
        verify(recommendService).recommendReply("S1", "group", "怎么报销", 4);
    }

    @Test
    void shouldDelegateDraftAndHitActions() {
        ImAiWorkspaceActionExtension ext = extension();
        Map<String, Object> ok = Map.of("success", true);
        when(recommendService.faqAiDraft(anyMap())).thenReturn(ok);
        when(recommendService.faqHit(12L)).thenReturn(ok);

        assertEquals(ok, ext.execute("im.faq.draft",
                Map.of("question", "如何报销", "context", "差旅"), "000000", 1L));
        assertEquals(ok, ext.execute("im.faq.hit", Map.of("id", "12"), "000000", 1L));

        ArgumentCaptor<Map<String, Object>> captor = mapCaptor();
        verify(recommendService).faqAiDraft(captor.capture());
        assertEquals(Map.of("question", "如何报销", "context", "差旅"), captor.getValue());
        verify(recommendService).faqHit(12L);
    }

    @Test
    void shouldDelegateCommandActionsWithNormalizedBody() {
        ImAiWorkspaceActionExtension ext = extension();
        Map<String, Object> ok = Map.of("success", true);
        when(workspaceService.digestCheck()).thenReturn(ok);
        when(workspaceService.todoPersist(anyMap())).thenReturn(ok);
        when(workspaceService.todoComplete(3L)).thenReturn(ok);
        when(workspaceService.todoRemove(4L)).thenReturn(ok);
        when(workspaceService.todoToSchedule(anyMap())).thenReturn(ok);
        when(workspaceService.digestSubSave(anyMap())).thenReturn(ok);
        when(workspaceService.ruleSave(anyMap())).thenReturn(ok);
        when(workspaceService.ruleDelete(6L)).thenReturn(ok);
        when(recommendService.faqSave(anyMap())).thenReturn(ok);
        when(recommendService.faqDelete(8L)).thenReturn(ok);

        assertEquals(ok, ext.execute("im.digest.check", Map.of(), "000000", 1L));
        assertEquals(ok, ext.execute("im.todo.persist", Map.of(
                "sessionId", "S1", "sessionType", "group", "sessionName", "研发群", "content", "写周报"),
                "000000", 1L));
        assertEquals(ok, ext.execute("im.todo.complete", Map.of("id", 3), "000000", 1L));
        assertEquals(ok, ext.execute("im.todo.remove", Map.of("id", "4"), "000000", 1L));
        assertEquals(ok, ext.execute("im.todo.schedule", Map.of(
                "id", "5", "startAt", "2026-12-28 09:00", "endAt", "2026-12-28 10:00"), "000000", 1L));
        assertEquals(ok, ext.execute("im.digest.sub.save", Map.of("enabled", "true", "runHour", "8"),
                "000000", 1L));
        assertEquals(ok, ext.execute("im.takeover.rule.save", Map.of(
                "keyword", "急", "action", "REMIND", "enabled", "false"), "000000", 1L));
        assertEquals(ok, ext.execute("im.takeover.rule.delete", Map.of("id", 6), "000000", 1L));
        assertEquals(ok, ext.execute("im.faq.save", Map.of(
                "id", "7", "question", "怎么报销", "answer", "提交报销单", "keywords", "报销",
                "category", "财务", "enabled", true), "000000", 1L));
        assertEquals(ok, ext.execute("im.faq.delete", Map.of("id", "8"), "000000", 1L));

        ArgumentCaptor<Map<String, Object>> todoPersist = mapCaptor();
        ArgumentCaptor<Map<String, Object>> todoSchedule = mapCaptor();
        ArgumentCaptor<Map<String, Object>> digestSub = mapCaptor();
        ArgumentCaptor<Map<String, Object>> ruleSave = mapCaptor();
        ArgumentCaptor<Map<String, Object>> faqSave = mapCaptor();
        verify(workspaceService).todoPersist(todoPersist.capture());
        verify(workspaceService).todoToSchedule(todoSchedule.capture());
        verify(workspaceService).digestSubSave(digestSub.capture());
        verify(workspaceService).ruleSave(ruleSave.capture());
        verify(recommendService).faqSave(faqSave.capture());
        assertEquals(Map.of("sessionId", "S1", "sessionType", "group", "sessionName", "研发群", "content", "写周报"),
                todoPersist.getValue());
        assertEquals(5L, todoSchedule.getValue().get("id"));
        assertEquals("2026-12-28 09:00", todoSchedule.getValue().get("startAt"));
        assertEquals(Map.of("enabled", true, "runHour", 8), digestSub.getValue());
        assertEquals(Map.of("keyword", "急", "action", "REMIND", "enabled", false), ruleSave.getValue());
        Map<String, Object> faq = faqSave.getValue();
        assertEquals(7L, faq.get("id"));
        assertEquals("怎么报销", faq.get("question"));
        assertEquals("提交报销单", faq.get("answer"));
        assertEquals("报销", faq.get("keywords"));
        assertEquals("财务", faq.get("category"));
        assertEquals(true, faq.get("enabled"));
        verify(workspaceService).todoComplete(3L);
        verify(workspaceService).todoRemove(4L);
        verify(workspaceService).ruleDelete(6L);
        verify(recommendService).faqDelete(8L);
    }

    @Test
    void shouldRejectMissingRequiredParameters() {
        ImAiWorkspaceActionExtension ext = extension();
        IllegalArgumentException missingSession = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.todo.persist", Map.of("content", "写周报"), "000000", 1L));
        assertTrue(missingSession.getMessage().contains("缺少必填参数: sessionId"), missingSession.getMessage());
        IllegalArgumentException missingContent = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.todo.persist", Map.of("sessionId", "S1"), "000000", 1L));
        assertTrue(missingContent.getMessage().contains("缺少必填参数: content"), missingContent.getMessage());
        IllegalArgumentException missingId = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.faq.hit", Map.of(), "000000", 1L));
        assertTrue(missingId.getMessage().contains("缺少必填参数: id"), missingId.getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.todo.complete", Map.of(), "000000", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.todo.remove", Map.of(), "000000", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.todo.schedule", Map.of(), "000000", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.takeover.rule.delete", Map.of(), "000000", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.faq.delete", Map.of(), "000000", 1L));
        IllegalArgumentException missingQuestion = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.faq.draft", Map.of(), "000000", 1L));
        assertTrue(missingQuestion.getMessage().contains("缺少必填参数: question"), missingQuestion.getMessage());
        IllegalArgumentException missingEnabled = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.digest.sub.save", Map.of(), "000000", 1L));
        assertTrue(missingEnabled.getMessage().contains("缺少必填参数: enabled"), missingEnabled.getMessage());
        IllegalArgumentException missingKeyword = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.takeover.rule.save", Map.of(), "000000", 1L));
        assertTrue(missingKeyword.getMessage().contains("缺少必填参数: keyword"), missingKeyword.getMessage());
        IllegalArgumentException missingAnswer = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.faq.save", Map.of("question", "q"), "000000", 1L));
        assertTrue(missingAnswer.getMessage().contains("缺少必填参数: answer"), missingAnswer.getMessage());
        IllegalArgumentException badType = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.faq.hit", Map.of("id", "abc"), "000000", 1L));
        assertTrue(badType.getMessage().contains("参数类型错误"), badType.getMessage());
    }

    @Test
    void shouldRejectWhenDomainServiceNotWired() {
        ImAiWorkspaceActionExtension ext = new ImAiWorkspaceActionExtension(
                new Provider<>(null), new Provider<>(null));
        IllegalArgumentException ws = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.unread.aggregate", Map.of(), "000000", 1L));
        assertTrue(ws.getMessage().contains("ImAiWorkspaceService 未装配"), ws.getMessage());
        IllegalArgumentException rec = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("im.faq.list", Map.of(), "000000", 1L));
        assertTrue(rec.getMessage().contains("ImAiReplyRecommendService 未装配"), rec.getMessage());
    }

    @Test
    void shouldIgnoreUnknownOptionalFieldsInBody() {
        ImAiWorkspaceActionExtension ext = extension();
        when(workspaceService.digest(anyMap())).thenReturn(Map.of("success", true));
        LinkedHashMap<String, Object> args = new LinkedHashMap<>();
        args.put("limit", null);
        args.put("useModel", null);
        ext.execute("im.digest.generate", args, "000000", 1L);
        ArgumentCaptor<Map<String, Object>> captor = mapCaptor();
        verify(workspaceService).digest(captor.capture());
        assertTrue(captor.getValue().isEmpty(), "null 可选参数不应进入 body");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<Map<String, Object>> mapCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Map.class);
    }
}
