package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD8CommunityGovernance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD8CommunityGovernanceMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D8-02-01 社区治理：敏感内容驳回、申诉闭环、积分幂等与范围。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D8CommunityActionServiceTest {

    @Mock SysD8CommunityGovernanceMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D8CommunityActionService service() {
        return new D8CommunityActionService(mapper, new D8ActionSupport(outboxMapper, new ObjectMapper()));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void sensitiveReasonShouldForceReject() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("community:group:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().moderate("POST", 11L, "PUBLISH", "含赌博推广", "req-1");
            assertEquals("REJECTED", out.get("status"));
            assertEquals(90, out.get("riskScore"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8CommunityModerated", ev.getValue().getEventType());
        }
    }

    @Test
    void appealShouldRequireRejectedRecord() {
        SysD8CommunityGovernance rejected = new SysD8CommunityGovernance();
        rejected.setId(3L);
        rejected.setTenantId("000000");
        rejected.setSubjectType("POST");
        rejected.setSubjectId(11L);
        rejected.setStatus("REJECTED");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("community:group:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null, rejected);
            Map<String, Object> out = service().appeal(11L, "误判申诉", "req-appeal");
            assertEquals("APPEALED", out.get("status"));
            verify(outboxMapper).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void pointsAdjustShouldBeBounded() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("community:vote:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().adjustPoints(1L, 2000, "超额", "req-big"));
            assertTrue(ex.getMessage().contains("D8_COMMUNITY_POINTS_INVALID"));
            verify(mapper, never()).insert(any(SysD8CommunityGovernance.class));
        }
    }

    @Test
    void duplicateRequestKeyShouldReturnExistingLedger() {
        SysD8CommunityGovernance existing = new SysD8CommunityGovernance();
        existing.setId(8L);
        existing.setTenantId("000000");
        existing.setSubjectType("ACTIVITY");
        existing.setStatus("CLOSED");
        existing.setPointsDelta(50);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("community:vote:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> out = service().adjustPoints(1L, 50, "活动奖励", "req-pts");
            assertEquals(8L, out.get("id"));
            assertEquals(true, out.get("idempotent"));
            verify(mapper, never()).insert(any(SysD8CommunityGovernance.class));
        }
    }
}
