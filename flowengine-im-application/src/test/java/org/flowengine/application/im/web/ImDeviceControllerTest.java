package org.flowengine.application.im.web;

import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImDeviceKickService;
import org.flowengine.infrastructure.im.config.ImDevicePresenceService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImDeviceControllerTest {

    @Mock
    private ImDevicePresenceService devicePresenceService;
    @Mock
    private ImDeviceKickService deviceKickService;
    @Mock
    private ImSecurityUtil securityUtil;

    private ImDeviceController controller;

    @BeforeEach
    void setUp() {
        controller = new ImDeviceController(devicePresenceService, deviceKickService, securityUtil);
    }

    @Test
    void listRequiresLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        R<Map<String, Object>> r = controller.listDevices();
        assertEquals(R.FAIL_CODE, r.getCode());
        assertEquals("未登录", r.getMsg());
        verify(devicePresenceService, never()).listDevices(any());
    }

    @Test
    void listReturnsDevices() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        when(devicePresenceService.listDevices("100"))
                .thenReturn(List.of(Map.of("deviceId", "d1", "deviceType", "WEB")));
        R<Map<String, Object>> r = controller.listDevices();
        assertEquals(R.SUCCESS_CODE, r.getCode());
        assertEquals(true, r.getData().get("success"));
        assertEquals(1, r.getData().get("count"));
    }

    @Test
    void kickDelegatesToService() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        when(deviceKickService.kick("100", "d2", "d1")).thenReturn(Map.of("success", true));
        R<Map<String, Object>> r = controller.kickDevice("d2", "d1");
        assertEquals(R.SUCCESS_CODE, r.getCode());
        assertEquals(true, r.getData().get("success"));
        verify(deviceKickService).kick("100", "d2", "d1");
    }

    @Test
    void kickRejectsWhenNotLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(" ");
        R<Map<String, Object>> r = controller.kickDevice("d2", "d1");
        assertEquals(R.FAIL_CODE, r.getCode());
        verify(deviceKickService, never()).kick(any(), any(), any());
    }
}
