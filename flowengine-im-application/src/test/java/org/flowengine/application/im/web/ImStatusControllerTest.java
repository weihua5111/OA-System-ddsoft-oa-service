package org.flowengine.application.im.web;

import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImUserStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImStatusControllerTest {

    @Mock
    private ImUserStatusService userStatusService;
    @Mock
    private ImSecurityUtil securityUtil;

    private ImStatusController controller;

    @BeforeEach
    void setUp() {
        controller = new ImStatusController(userStatusService, securityUtil);
    }

    @Test
    void updateRequiresLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        Map<String, Object> r = controller.updateStatus("busy").getData();
        assertEquals(false, r.get("success"));
        verify(userStatusService, never()).updateStatus(any(), any());
    }

    @Test
    void updateBusyStatus() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> r = controller.updateStatus("busy").getData();
        assertEquals(true, r.get("success"));
        assertEquals("busy", r.get("status"));
        verify(userStatusService).updateStatus("100", "busy");
    }

    @Test
    void queryUserStatus() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        Map<String, Object> data = new HashMap<>();
        data.put("userId", "200");
        data.put("status", "away");
        data.put("online", true);
        when(userStatusService.getUserStatus("200")).thenReturn(data);

        Map<String, Object> r = controller.getUserStatus("200").getData();
        assertEquals(true, r.get("success"));
        assertEquals("away", r.get("status"));
    }

    /**
     * 响应必须是统一 R 外壳：前端 axios 包装层靠 code 判定成败，
     * 缺了 code 会被判成后端失败并弹「the backend request error」。
     */
    @Test
    void responsesAreWrappedInUniformEnvelope() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        R<Map<String, Object>> envelope = controller.updateStatus("busy");
        assertEquals(R.SUCCESS_CODE, envelope.getCode());
        assertNotNull(envelope.getData());
        assertEquals(true, envelope.getData().get("success"));
    }

    @Test
    void queryRequiresLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        Map<String, Object> r = controller.getUserStatus("200").getData();
        assertEquals("未登录", r.get("error"));
        verify(userStatusService, never()).getUserStatus(any());
    }
}
