package org.flowengine.application.im.web;

import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.common.result.R;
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
        Map<String, Object> r = controller.acknowledgeMessage("m1", "999").getData();
        assertEquals(false, r.get("success"));
        verify(reliabilityService, never()).handleAck(any(), any());
    }

    @Test
    void acknowledgeMessageUsesLoginWhenUserIdOmitted() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> r = controller.acknowledgeMessage("m1", null).getData();
        assertEquals(true, r.get("success"));
        verify(reliabilityService).handleAck("m1", "100");
    }

    /**
     * 响应必须是统一 R 外壳：前端 axios 包装层靠 code 判定成败，
     * 缺了 code 会被判成后端失败并弹「the backend request error」。
     */
    @Test
    void responsesAreWrappedInUniformEnvelope() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        R<Map<String, Object>> envelope = controller.acknowledgeMessage("m1", null);
        assertEquals(R.SUCCESS_CODE, envelope.getCode());
        assertNotNull(envelope.getData());
        assertEquals(true, envelope.getData().get("success"));
    }

    @Test
    void getMessageStatusRequiresLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        Map<String, Object> r = controller.getMessageStatus("m1").getData();
        assertEquals("未登录", r.get("error"));
        verify(reliabilityService, never()).getMessageStatus(anyString(), any());
    }
}
