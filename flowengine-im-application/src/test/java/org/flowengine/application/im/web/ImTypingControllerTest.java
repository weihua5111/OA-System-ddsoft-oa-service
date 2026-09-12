package org.flowengine.application.im.web;

import org.flowengine.application.im.service.ImTypingService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImTypingControllerTest {

    @Mock
    private ImTypingService typingService;
    @Mock
    private ImSecurityUtil securityUtil;

    private ImTypingController controller;

    @BeforeEach
    void setUp() {
        controller = new ImTypingController(typingService, securityUtil);
    }

    @Test
    void startTypingRequiresLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        Map<String, Object> r = controller.startTyping("200", "friend");
        assertEquals(false, r.get("success"));
        assertEquals("未登录", r.get("error"));
        verify(typingService, never()).startTyping(any(), any(), any());
    }

    @Test
    void startTypingUsesCurrentUser() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> r = controller.startTyping("200", "friend");
        assertEquals(true, r.get("success"));
        verify(typingService).startTyping("100", "200", "friend");
    }

    @Test
    void stopTypingUsesCurrentUser() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> r = controller.stopTyping("200", "group");
        assertEquals(true, r.get("success"));
        verify(typingService).stopTyping("100", "200", "group");
    }

    @Test
    void queryTypingUsersReturnsMap() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        when(typingService.getTypingUsers("100", "s1", "friend")).thenReturn(Map.of("200", 1L));
        Map<String, Object> r = controller.queryTypingUsers("s1", "friend");
        assertEquals(true, r.get("success"));
        assertEquals(1, r.get("count"));
        verify(typingService).getTypingUsers("100", "s1", "friend");
    }
}
