package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD8QaGovernance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD8QaGovernanceMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D8-03-01 问答治理：AI 标识、重复度、悬赏单次结算与 XSS 拦截。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D8QaActionServiceTest {

    @Mock SysD8QaGovernanceMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D8QaActionService service() {
        return new D8QaActionService(mapper, new D8ActionSupport(outboxMapper, new ObjectMapper()));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void aiDraftShouldBeLabeledAndScored() {
        SysD8QaGovernance prior = new SysD8QaGovernance();
        prior.setId(2L);
        prior.setContent("报销标准见制度第三章");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("answer:answer:publish"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectList(any())).thenReturn(List.of(prior));
            Map<String, Object> out = service().draft(10L, "报销标准见制度第三章", "req-qa-1");
            assertEquals("DRAFT", out.get("status"));
            assertEquals(true, out.get("aiGenerated"));
            assertEquals("AI 草稿待人工确认", out.get("aiLabel"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8QaDraftCreated", ev.getValue().getEventType());
        }
    }

    @Test
    void xssDraftShouldBeBlocked() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("answer:answer:publish"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().draft(10L, "<script>evil()</script>", "req-x"));
            assertTrue(ex.getMessage().contains("D8_QA_XSS_BLOCKED"));
            verify(mapper, never()).insert(any(SysD8QaGovernance.class));
        }
    }

    @Test
    void settledQuestionShouldRejectSecondBounty() {
        SysD8QaGovernance settled = new SysD8QaGovernance();
        settled.setId(5L);
        settled.setStatus("SETTLED");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("answer:admin:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null, settled);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().adopt(10L, 20L, 100, "req-adopt-2"));
            assertTrue(ex.getMessage().contains("D8_QA_BOUNTY_ALREADY_SETTLED"));
            verify(mapper, never()).insert(any(SysD8QaGovernance.class));
        }
    }

    @Test
    void adoptShouldEmitAdoptAndBountyEvents() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("answer:admin:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().adopt(10L, 20L, 80, "req-adopt-1");
            assertEquals("SETTLED", out.get("status"));
            assertEquals(80, out.get("bountyPoints"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper, times(2)).insert(ev.capture());
            assertEquals("D8QaAnswerAdopted", ev.getAllValues().get(0).getEventType());
            assertEquals("D8QaBountySettled", ev.getAllValues().get(1).getEventType());
        }
    }
}
