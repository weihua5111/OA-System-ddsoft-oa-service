package org.flowengine.application.im.web;

import org.flowengine.application.im.service.ImMessageReliabilityService;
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
class ImMessageAckControllerTest {

    @Mock
    private ImMessageReliabilityService reliabilityService;
    @Mock
    private ImSecurityUtil securityUtil;

    private ImMessageAckController controller;

    @BeforeEach
    void setUp() {
        controller = new ImMessageAckController(reliabilityService, securityUtil);
    }

    @Test
    void acknowledgeMessageRejectsForgedUserId() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> r = controller.acknowledgeMessage("m1", "999");
        assertEquals(false, r.get("success"));
        verify(reliabilityService, never()).handleAck(any(), any());
    }

    @Test
    void acknowledgeMessageUsesLoginWhenUserIdOmitted() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> r = controller.acknowledgeMessage("m1", null);
        assertEquals(true, r.get("success"));
        verify(reliabilityService).handleAck("m1", "100");
    }

    @Test
    void getMessageStatusRequiresLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        Map<String, Object> r = controller.getMessageStatus("m1");
        assertEquals("未登录", r.get("error"));
        verify(reliabilityService, never()).getMessageStatus(anyString(), any());
    }
}
