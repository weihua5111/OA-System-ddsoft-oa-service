package org.flowengine.filemanager.application.filemanager.service.office;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.filemanager.domain.model.filemanager.repository.CollabRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261113-chenweihua：协同控制面安全回归线。
 * 授权（读闸门/读写角色）、票据（scope/失效）、relay 密钥、room 白名单、快照上限，
 * 任何一条放宽都等于越权，故逐条断言。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class OaOfficeCollabServiceTest {

    @Mock
    private MiniOfficeService miniOfficeService;
    @Mock
    private ConnectionTicketService connectionTicketService;
    @Mock
    private CollabRoomRepository collabRoomRepository;

    private OaOfficeCollabService service;

    @BeforeEach
    void setUp() {
        service = new OaOfficeCollabService(miniOfficeService, connectionTicketService,
                collabRoomRepository, "relay-secret", "ws://127.0.0.1:8790");
    }

    private static int codeOf(Throwable t) {
        return ((ServiceException) t).getCode();
    }

    @Test
    void enter无读权限拒绝() {
        when(miniOfficeService.hasViewPermission(7L, "42")).thenReturn(false);
        assertThatThrownBy(() -> service.enter(7L, "42", "token"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(403);
    }

    @Test
    void enter只读用户角色r且房间绑定fileId() {
        when(miniOfficeService.hasViewPermission(7L, "42")).thenReturn(true);
        when(miniOfficeService.hasEditPermission(7L, "42")).thenReturn(false);
        when(connectionTicketService.issue("token", "office-collab")).thenReturn("tkt");
        when(connectionTicketService.getTimeout()).thenReturn(30L);
        Map<String, Object> out = service.enter(7L, "42", "token");
        assertThat(out).containsEntry("role", "r").containsEntry("room", "office:7").containsEntry("ticket", "tkt");
    }

    @Test
    void enter可编辑用户角色w() {
        when(miniOfficeService.hasViewPermission(7L, "42")).thenReturn(true);
        when(miniOfficeService.hasEditPermission(7L, "42")).thenReturn(true);
        when(connectionTicketService.issue("token", "office-collab")).thenReturn("tkt");
        assertThat(service.enter(7L, "42", "token")).containsEntry("role", "w");
    }

    @Test
    void enter未配置密钥failClosed() {
        OaOfficeCollabService unconfigured = new OaOfficeCollabService(miniOfficeService,
                connectionTicketService, collabRoomRepository, "", "ws://x");
        assertThatThrownBy(() -> unconfigured.enter(7L, "42", "token"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(503);
    }

    @Test
    void handshake错密钥拒绝() {
        assertThatThrownBy(() -> service.handshake("tkt", "office:7", "wrong"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(403);
    }

    @Test
    void handshake非法room拒绝() {
        assertThatThrownBy(() -> service.handshake("tkt", "office:7;drop", "relay-secret"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(400);
        assertThatThrownBy(() -> service.handshake("tkt", "../etc", "relay-secret"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(400);
    }

    @Test
    void handshake票据失效拒绝() {
        when(connectionTicketService.resolve("tkt", "office-collab")).thenReturn(null);
        assertThatThrownBy(() -> service.handshake("tkt", "office:7", "relay-secret"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(401);
    }

    @Test
    void handshake复核授权且租户前缀剥离() {
        when(connectionTicketService.resolve("tkt", "office-collab")).thenReturn("token");
        when(miniOfficeService.hasViewPermission(7L, "42")).thenReturn(true);
        when(miniOfficeService.hasEditPermission(7L, "42")).thenReturn(false);
        try (MockedStatic<StpUtil> st = mockStatic(StpUtil.class)) {
            st.when(() -> StpUtil.getLoginIdByToken("token")).thenReturn("1:42");
            Map<String, Object> out = service.handshake("tkt", "office:7", "relay-secret");
            assertThat(out).containsEntry("userId", "42").containsEntry("role", "r");
        }
    }

    @Test
    void handshake无读权限拒绝() {
        when(connectionTicketService.resolve("tkt", "office-collab")).thenReturn("token");
        when(miniOfficeService.hasViewPermission(7L, "42")).thenReturn(false);
        try (MockedStatic<StpUtil> st = mockStatic(StpUtil.class)) {
            st.when(() -> StpUtil.getLoginIdByToken("token")).thenReturn("42");
            assertThatThrownBy(() -> service.handshake("tkt", "office:7", "relay-secret"))
                    .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(403);
        }
    }

    @Test
    void 快照往返且按fileId落库() {
        byte[] data = {1, 2, 3};
        service.saveSnapshot("office:7", data, "relay-secret");
        verify(collabRoomRepository).saveSnapshot("office:7", 7L, data);
        when(collabRoomRepository.loadSnapshot("office:7")).thenReturn(data);
        assertThat(service.snapshot("office:7", "relay-secret")).isEqualTo(data);
    }

    @Test
    void 快照错密钥与超上限拒绝() {
        assertThatThrownBy(() -> service.saveSnapshot("office:7", new byte[1], "wrong"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(403);
        assertThatThrownBy(() -> service.saveSnapshot("office:7", new byte[16 * 1024 * 1024 + 1], "relay-secret"))
                .isInstanceOf(ServiceException.class).extracting(OaOfficeCollabServiceTest::codeOf).isEqualTo(400);
    }
}