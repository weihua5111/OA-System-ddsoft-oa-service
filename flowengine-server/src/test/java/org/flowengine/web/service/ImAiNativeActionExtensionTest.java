package org.flowengine.web.service;

import org.flowengine.system.service.ImAiNativeActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** IM AI 原生 Action 扩展分派单测：五条能力精确匹配并委派同一端口。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImAiNativeActionExtensionTest {

    @Mock ImAiNativeActionPort port;

    private static final class Provider implements ObjectProvider<ImAiNativeActionPort> {
        private final ImAiNativeActionPort target;
        Provider(ImAiNativeActionPort target) { this.target = target; }
        @Override public ImAiNativeActionPort getIfAvailable() { return target; }
    }

    private ImAiNativeActionExtension extension() {
        return new ImAiNativeActionExtension(new Provider(port));
    }

    @Test
    void shouldSupportOnlyRegisteredImActions() {
        ImAiNativeActionExtension ext = extension();
        assertTrue(ext.supports("im.conversation.context"));
        assertTrue(ext.supports("im.conversation.summary"));
        assertTrue(ext.supports("im.message.todo.extract"));
        assertTrue(ext.supports("im.message.sensitive.check"));
        assertTrue(ext.supports("im.reply.draft"));
        assertFalse(ext.supports("im.message.send"));
        assertFalse(ext.supports(null));
    }

    @Test
    void shouldDelegateReadAndDraftActions() {
        ImAiNativeActionExtension ext = extension();
        Map<String, Object> args = Map.of("sessionId", "S1", "sessionType", "friend", "limit", 10, "content", "你好");
        when(port.context("S1", "friend", 10)).thenReturn(Map.of("success", true));
        when(port.summary("S1", "friend", 10)).thenReturn(Map.of("success", true));
        when(port.todos("S1", "friend", 10)).thenReturn(Map.of("success", true));
        when(port.checkSensitive("你好")).thenReturn(Map.of("blocked", false));
        when(port.draft("S1", "你好", "rk")).thenReturn(Map.of("success", true));

        assertEquals(true, ext.execute("im.conversation.context", args, "000000", 1L).get("success"));
        assertEquals(true, ext.execute("im.conversation.summary", args, "000000", 1L).get("success"));
        assertEquals(true, ext.execute("im.message.todo.extract", args, "000000", 1L).get("success"));
        assertEquals(false, ext.execute("im.message.sensitive.check", args, "000000", 1L).get("blocked"));
        assertEquals(true, ext.execute("im.reply.draft", Map.of("sessionId", "S1", "content", "你好", "requestKey", "rk"),
                "000000", 1L).get("success"));
        verify(port).draft("S1", "你好", "rk");
    }

    @Test
    void shouldRejectMissingRequiredParameter() {
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("im.conversation.summary", Map.of(), "000000", 1L));
    }
}
