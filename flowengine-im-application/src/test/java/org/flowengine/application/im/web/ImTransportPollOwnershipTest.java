package org.flowengine.application.im.web;

import org.flowengine.application.im.service.ImBrowserSupportDetector;
import org.flowengine.application.im.service.ImChannelTester;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.application.im.service.ImSmartChannelSelector;
import org.flowengine.application.im.service.ImWebTransportService;
import org.flowengine.infrastructure.im.config.ImClusterPushBridge;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImTransportService;
import org.flowengine.infrastructure.im.config.ImWebSocketSessionRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImTransportPollOwnershipTest {

    @Mock private ImSmartChannelSelector smartChannelSelector;
    @Mock private ImWebTransportService webTransportService;
    @Mock private ImChannelTester channelTester;
    @Mock private ImBrowserSupportDetector browserDetector;
    @Mock private ImMessageReliabilityService reliabilityService;
    @Mock private ImWebSocketSessionRegistry wsRegistry;
    @Mock private ImSseService sseService;
    @Mock private ImClusterPushBridge clusterPushBridge;
    @Mock private ImTransportService transportService;
    @Mock private ImSecurityUtil securityUtil;

    private ImTransportController controller;

    @BeforeEach
    void setUp() {
        controller = new ImTransportController(
                smartChannelSelector,
                webTransportService,
                channelTester,
                browserDetector,
                reliabilityService,
                wsRegistry,
                sseService,
                clusterPushBridge,
                transportService,
                securityUtil
        );
        ReflectionTestUtils.setField(controller, "mqttEnabled", false);
        ReflectionTestUtils.setField(controller, "webTransportEnabled", false);
    }

    @Test
    void pollUsesLoginUserQueueOnly() {
        when(securityUtil.getCurrentUserIdString()).thenReturn("100");
        when(transportService.poll(eq("100"), any())).thenReturn(List.of(Map.of("type", "chat")));

        List<Map<String, Object>> msgs = controller.poll("ignored");
        assertEquals(1, msgs.size());
        verify(transportService).poll("100", "ignored");
        verify(transportService, never()).poll(eq("999"), any());
    }

    @Test
    void pollRejectsWhenNotLoggedIn() {
        when(securityUtil.getCurrentUserIdString()).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> controller.poll(null));
        verify(transportService, never()).poll(any(), any());
    }
}
