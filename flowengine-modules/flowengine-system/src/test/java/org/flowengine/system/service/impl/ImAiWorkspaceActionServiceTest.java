package org.flowengine.system.service.impl;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.mapper.ImAiAuditLogMapper;
import org.flowengine.system.mapper.ImAiDigestMapper;
import org.flowengine.system.mapper.ImAiDigestSubMapper;
import org.flowengine.system.mapper.ImAiTakeoverRuleMapper;
import org.flowengine.system.mapper.ImAiTodoMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * IM AI 工作台 Action 端口单测（IM-AI-NATIVE-4.0）：
 * 1) 读路径经网关成功后返回 result；
 * 2) 写路径 PENDING_CONFIRMATION → 当前用户确认 → 同 key + confirmCode 重放；
 * 3) 网关 FAILED / 无响应抛 [IM_ACTION_<status>]，不静默假成功；
 * 4) args 只含契约字段且不含 null 值、类型归一；
 * 5) 领域结果增强：unread.aggregate 返回 items/count/sourceRefs/dataReady/notice。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImAiWorkspaceActionServiceTest {

    @Mock ActionGatewayActionPort gateway;

    private ImAiWorkspaceActionService service() {
        return new ImAiWorkspaceActionService(gateway);
    }

    private static Map<String, Object> success(Map<String, Object> result) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "SUCCESS");
        out.put("result", result);
        return out;
    }

    @Test
    void shouldInvokeReadActionThroughGatewayAndReturnResult() {
        Map<String, Object> result = Map.of("success", true, "items", List.of(), "count", 0);
        when(gateway.invoke(eq("im.unread.aggregate"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(result));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1L);
            Map<String, Object> out = service().unreadAggregate(20);
            assertEquals(result, out);
        }
        ArgumentCaptor<Map<String, Object>> argsCaptor = mapCaptor();
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(gateway).invoke(eq("im.unread.aggregate"), isNull(), argsCaptor.capture(), keyCaptor.capture(),
                eq("studio-rest"), eq(false), isNull(), eq(false));
        assertEquals(Map.of("limit", 20), argsCaptor.getValue());
        String key = keyCaptor.getValue();
        assertTrue(key.startsWith("studio-rest:1:"), "归属键应含当前用户: " + key);
        assertTrue(key.length() <= 128, "归属键长度必须 <=128");
    }

    @Test
    void shouldOmitNullOrBlankOptionalArgs() {
        Map<String, Object> ok = Map.of("success", true);
        when(gateway.invoke(eq("im.todo.list"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        when(gateway.invoke(eq("im.faq.draft"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        when(gateway.invoke(eq("im.todo.persist"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            service().todoList(null, null, null);
            service().faqDraft("怎么报销差旅费", null);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("sessionId", "S1");
            body.put("content", "下班前提交周报");
            body.put("sessionName", null);
            body.put("sessionType", "   ");
            service().todoPersist(body);
        }
        ArgumentCaptor<Map<String, Object>> captor = mapCaptor();
        verify(gateway, times(3)).invoke(anyString(), isNull(), captor.capture(), anyString(), anyString(),
                eq(false), isNull(), eq(false));
        List<Map<String, Object>> all = captor.getAllValues();
        assertTrue(all.get(0).isEmpty(), "todoList 无参数时 args 应为空 Map");
        assertEquals(Map.of("question", "怎么报销差旅费"), all.get(1));
        assertEquals(Map.of("sessionId", "S1", "content", "下班前提交周报"), all.get(2));
        for (Map<String, Object> args : all) {
            assertFalse(args.values().stream().anyMatch(Objects::isNull), "args 不得包含 null 值: " + args);
        }
    }

    @Test
    void shouldSendTypedArgsForWriteBodies() {
        Map<String, Object> ok = Map.of("success", true);
        when(gateway.invoke(eq("im.faq.save"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        when(gateway.invoke(eq("im.digest.sub.save"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        when(gateway.invoke(eq("im.todo.schedule"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        when(gateway.invoke(eq("im.takeover.rule.save"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        Map<String, Object> faqBody = new LinkedHashMap<>();
        faqBody.put("id", "12");
        faqBody.put("question", "怎么报销");
        faqBody.put("answer", "进入财务系统提交报销单");
        faqBody.put("enabled", "true");
        faqBody.put("keywords", null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(2L);
            service().faqSave(faqBody);
            service().digestSubSave(Map.of("enabled", "true", "runHour", "8"));
            service().todoSchedule(Map.of("id", 5, "startAt", "2026-12-28 09:00"));
            service().ruleSave(Map.of("keyword", "急", "action", "REMIND", "enabled", "false"));
        }
        ArgumentCaptor<Map<String, Object>> captor = mapCaptor();
        verify(gateway, times(4)).invoke(anyString(), isNull(), captor.capture(), anyString(), anyString(),
                eq(false), isNull(), eq(false));
        List<Map<String, Object>> all = captor.getAllValues();
        Map<String, Object> faqArgs = all.get(0);
        assertEquals(12L, faqArgs.get("id"));
        assertTrue(faqArgs.get("id") instanceof Long);
        assertEquals(Boolean.TRUE, faqArgs.get("enabled"));
        assertFalse(faqArgs.containsKey("keywords"), "null 可选字段不应进入 args");
        Map<String, Object> subArgs = all.get(1);
        assertEquals(Boolean.TRUE, subArgs.get("enabled"));
        assertEquals(8, subArgs.get("runHour"));
        Map<String, Object> scheduleArgs = all.get(2);
        assertEquals(5L, scheduleArgs.get("id"));
        assertEquals("2026-12-28 09:00", scheduleArgs.get("startAt"));
        Map<String, Object> ruleArgs = all.get(3);
        assertEquals(Boolean.FALSE, ruleArgs.get("enabled"));
        assertEquals("REMIND", ruleArgs.get("action"));
    }

    @Test
    void shouldConfirmAsCurrentUserAndReplayWithSameKeyAndConfirmCode() {
        Map<String, Object> pending = new LinkedHashMap<>();
        pending.put("status", "PENDING_CONFIRMATION");
        pending.put("hitlId", 9L);
        pending.put("confirmCode", "cc-1");
        Map<String, Object> result = Map.of("success", true, "todo", Map.of("id", 5L, "status", "DONE"));
        when(gateway.invoke(eq("im.todo.complete"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(pending);
        when(gateway.invoke(eq("im.todo.complete"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), eq("cc-1"), eq(false))).thenReturn(success(result));
        when(gateway.confirm(9L, "APPROVE", 3L, false)).thenReturn(Map.of("status", "APPROVED"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(3L);
            Map<String, Object> out = service().todoComplete(5L);
            assertEquals(result, out);
        }
        verify(gateway).confirm(9L, "APPROVE", 3L, false);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> confirmCaptor = ArgumentCaptor.forClass(String.class);
        verify(gateway, times(2)).invoke(eq("im.todo.complete"), isNull(), anyMap(), keyCaptor.capture(),
                eq("studio-rest"), eq(false), confirmCaptor.capture(), eq(false));
        List<String> keys = keyCaptor.getAllValues();
        List<String> confirms = confirmCaptor.getAllValues();
        assertEquals(2, keys.size());
        assertEquals(keys.get(0), keys.get(1), "重放必须复用同一 requestKey");
        assertTrue(keys.get(0).startsWith("studio-rest:3:"));
        assertNull(confirms.get(0), "首次调用 confirmCode 应为 null");
        assertEquals("cc-1", confirms.get(1));
    }

    @Test
    void shouldThrowImActionFailedWhenGatewayReturnsFailed() {
        Map<String, Object> failed = new LinkedHashMap<>();
        failed.put("status", "FAILED");
        failed.put("message", "input schema validation failed");
        when(gateway.invoke(eq("im.todo.persist"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(failed);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1L);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().todoPersist(Map.of("sessionId", "S1", "content", "写周报")));
            assertTrue(ex.getMessage().contains("[IM_ACTION_FAILED]"), ex.getMessage());
            assertTrue(ex.getMessage().contains("im.todo.persist"), ex.getMessage());
            assertTrue(ex.getMessage().contains("input schema validation failed"), ex.getMessage());
        }
        verify(gateway, never()).confirm(anyLong(), anyString(), anyLong(), anyBoolean());
    }

    @Test
    void shouldThrowImActionNoResponseWhenGatewayReturnsNull() {
        when(gateway.invoke(eq("im.digest.check"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1L);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().digestCheck());
            assertTrue(ex.getMessage().contains("[IM_ACTION_NO_RESPONSE]"), ex.getMessage());
            assertTrue(ex.getMessage().contains("im.digest.check"), ex.getMessage());
        }
    }

    @Test
    void shouldGenerateFreshOwnedKeyPerCall() {
        Map<String, Object> ok = Map.of("success", true);
        when(gateway.invoke(eq("im.takeover.rule.list"), isNull(), anyMap(), anyString(), eq("studio-rest"),
                eq(false), isNull(), eq(false))).thenReturn(success(ok));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(5L);
            service().ruleList();
            service().ruleList();
        }
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(gateway, times(2)).invoke(eq("im.takeover.rule.list"), isNull(), anyMap(), keyCaptor.capture(),
                eq("studio-rest"), eq(false), isNull(), eq(false));
        List<String> keys = keyCaptor.getAllValues();
        assertEquals(2, keys.size());
        assertTrue(keys.get(0).startsWith("studio-rest:5:"));
        assertFalse(keys.get(0).equals(keys.get(1)), "每次调用必须生成新 UUID 幂等键");
    }

    // ============================ 领域结果增强（im.unread.aggregate） ============================

    @Test
    void shouldDecorateUnreadAggregateWithItemsCountAndMeta() {
        D2ActionSupport support = mock(D2ActionSupport.class);
        ImAiAuditGuard guard = mock(ImAiAuditGuard.class);
        ImAiTextGenerator textGenerator = mock(ImAiTextGenerator.class);
        ImAiTodoMapper todoMapper = mock(ImAiTodoMapper.class);
        ImAiTakeoverRuleMapper ruleMapper = mock(ImAiTakeoverRuleMapper.class);
        ImAiDigestSubMapper digestSubMapper = mock(ImAiDigestSubMapper.class);
        ImAiDigestMapper digestMapper = mock(ImAiDigestMapper.class);
        ImAiAuditLogMapper auditLogMapper = mock(ImAiAuditLogMapper.class);
        ImAiWorkspaceService service = new ImAiWorkspaceService(support, guard, textGenerator, todoMapper,
                ruleMapper, digestSubMapper, digestMapper, auditLogMapper);
        when(support.requirePermission("portal:layout:query")).thenReturn("000000");
        when(support.actorId()).thenReturn(1L);
        when(support.delegate(eq("im.unread.aggregate"), eq("000000"), eq(1L), anyMap())).thenReturn(Map.of(
                "sessions", List.of(Map.of("sessionId", "S1", "unread", 3)),
                "totals", Map.of("totalUnread", 3)));
        when(ruleMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> out = service.unreadAggregate(20);

        assertEquals(true, out.get("success"));
        assertTrue(out.containsKey("items"), "unreadAggregate 必须返回 items 别名");
        assertEquals(out.get("sessions"), out.get("items"));
        assertEquals(1, out.get("count"));
        assertTrue(out.get("sourceRefs") instanceof List<?> refs && !refs.isEmpty());
        assertEquals(true, out.get("dataReady"));
        assertTrue(out.containsKey("notice"));
        assertNull(out.get("notice"));
    }

    @Test
    void shouldMarkUnreadAggregateNotReadyWhenNoSessions() {
        D2ActionSupport support = mock(D2ActionSupport.class);
        ImAiAuditGuard guard = mock(ImAiAuditGuard.class);
        ImAiTextGenerator textGenerator = mock(ImAiTextGenerator.class);
        ImAiTodoMapper todoMapper = mock(ImAiTodoMapper.class);
        ImAiTakeoverRuleMapper ruleMapper = mock(ImAiTakeoverRuleMapper.class);
        ImAiDigestSubMapper digestSubMapper = mock(ImAiDigestSubMapper.class);
        ImAiDigestMapper digestMapper = mock(ImAiDigestMapper.class);
        ImAiAuditLogMapper auditLogMapper = mock(ImAiAuditLogMapper.class);
        ImAiWorkspaceService service = new ImAiWorkspaceService(support, guard, textGenerator, todoMapper,
                ruleMapper, digestSubMapper, digestMapper, auditLogMapper);
        when(support.requirePermission("portal:layout:query")).thenReturn("000000");
        when(support.actorId()).thenReturn(1L);
        when(support.delegate(eq("im.unread.aggregate"), eq("000000"), eq(1L), anyMap())).thenReturn(Map.of(
                "sessions", List.of(), "totals", Map.of()));
        when(ruleMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> out = service.unreadAggregate(20);

        assertEquals(out.get("sessions"), out.get("items"));
        assertEquals(0, out.get("count"));
        assertEquals(false, out.get("dataReady"));
        Object notice = out.get("notice");
        assertTrue(notice instanceof String s && !s.isBlank(), "dataReady=false 时 notice 必须非空");
        assertNotNull(out.get("sourceRefs"));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ArgumentCaptor<Map<String, Object>> mapCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Map.class);
    }
}
