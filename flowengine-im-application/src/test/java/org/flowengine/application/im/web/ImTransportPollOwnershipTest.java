package org.flowengine.application.im.web;

import org.flowengine.application.im.service.ImBrowserSupportDetector;
import org.flowengine.application.im.service.ImChannelTester;
import org.flowengine.application.im.service.ImMessageReliabilityService;
import org.flowengine.application.im.service.ImSmartChannelSelector;
import org.flowengine.application.im.service.ImWebTransportService;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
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
    /** SSE 建连票据服务（控制器第 11 个依赖，20261005 新增） */
    @Mock private ConnectionTicketService connectionTicketService;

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
                securityUtil,
                connectionTicketService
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
        // 未登录 → 抛 NotLoginException（由 handler 映射为 401），
        // 不再抛 IllegalStateException（后者会变成 500，前端会继续无意义重试）。
        assertThrows(cn.dev33.satoken.exception.NotLoginException.class, () -> controller.poll(null));
        verify(transportService, never()).poll(any(), any());
    }
}
