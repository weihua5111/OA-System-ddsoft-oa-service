package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.bo.SysNoticeBo;
import org.flowengine.system.mapper.SysNoticeEventMapper;
import org.flowengine.system.service.ISysNoticeService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** D0-04-01 公告统一事件与 AI 草稿边界测试。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class NoticeGovernanceActionServiceTest {
    @Mock ISysNoticeService noticeService;
    @Mock SysNoticeEventMapper eventMapper;

    private NoticeGovernanceActionService service() {
        return new NoticeGovernanceActionService(noticeService, eventMapper, new ObjectMapper());
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void aiPublishShouldBeRejectedBeforeInsert() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:notice:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysNoticeBo bo = new SysNoticeBo();
            bo.setNoticeTitle("t");
            bo.setNoticeContent("c");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().publish(bo, true));
            assertTrue(ex.getMessage().contains("NOTICE_AI_PUBLISH_FORBIDDEN"));
            verify(noticeService, never()).insertNotice(any());
        }
    }

    @Test
    void draftShouldNotPersistOrPublish() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:notice:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysNoticeBo draft = service().draft("标题", "内容", "1");
            assertEquals("标题", draft.getNoticeTitle());
            assertEquals("AI draft: requires human review before publish", draft.getRemark());
            verify(noticeService, never()).insertNotice(any());
            verify(eventMapper, never()).insert(any(org.flowengine.system.domain.SysNoticeEvent.class));
        }
    }
}