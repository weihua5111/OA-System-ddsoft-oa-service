package org.flowengine.application.im.web;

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
        Map<String, Object> r = controller.listDevices();
        assertEquals(false, r.get("success"));
        verify(devicePresenceService, never()).listDevices(any());
    }

    @Test
    void listReturnsDevices() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        when(devicePresenceService.listDevices("100"))
                .thenReturn(List.of(Map.of("deviceId", "d1", "deviceType", "WEB")));
        Map<String, Object> r = controller.listDevices();
        assertEquals(true, r.get("success"));
        assertEquals(1, r.get("count"));
    }

    @Test
    void kickDelegatesToService() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        when(deviceKickService.kick("100", "d2", "d1")).thenReturn(Map.of("success", true));
        Map<String, Object> r = controller.kickDevice("d2", "d1");
        assertEquals(true, r.get("success"));
        verify(deviceKickService).kick("100", "d2", "d1");
    }

    @Test
    void kickRejectsWhenNotLogin() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(" ");
        Map<String, Object> r = controller.kickDevice("d2", "d1");
        assertEquals(false, r.get("success"));
        verify(deviceKickService, never()).kick(any(), any(), any());
    }
}
