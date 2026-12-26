package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.flowengine.admin.application.home.dto.QuickAppDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.system.domain.bo.SysNoticeBo;
import org.flowengine.system.service.D2WorkbenchActionPort;
import org.flowengine.system.service.NoticeGovernanceActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

/** 工作台/公告执行扩展：supports 边界、参数归一化、委派与缺装配快速失败。 */
@Tag("local")
class WorkbenchNoticeActionExtensionTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;

    private final D2WorkbenchActionPort workbench = mock(D2WorkbenchActionPort.class);
    private final HomeDashboardAppService dashboard = mock(HomeDashboardAppService.class);
    private final NoticeGovernanceActionPort notices = mock(NoticeGovernanceActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private WorkbenchNoticeActionExtension extension() {
        return new WorkbenchNoticeActionExtension(provider(workbench), provider(dashboard), provider(notices),
                new ObjectMapper());
    }

    @Test
    void supportsExactlyWorkbenchLayoutAndNoticePublish() {
        WorkbenchNoticeActionExtension ext = extension();
        assertTrue(ext.supports("workbench.layout.cards"));
        assertTrue(ext.supports("workbench.layout.save"));
        assertTrue(ext.supports("workbench.layout.pin"));
        assertTrue(ext.supports("notice.publish"));
        assertFalse(ext.supports("workbench.layout.unknown"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalStateException.class, () -> ext.execute("unknown.action", Map.of(), TENANT, USER));
    }

    @Test
    void cardsDelegatesToHomeDashboardQuickApps() {
        List<QuickAppDTO> quickApps = List.of(new QuickAppDTO());
        when(dashboard.getQuickAppList()).thenReturn(quickApps);

        Map<String, Object> result = extension().execute("workbench.layout.cards", Map.of(), TENANT, USER);

        assertEquals(quickApps, result.get("cards"));
        verify(dashboard).getQuickAppList();
    }

    @Test
    void saveDefaultsToAiViewAndSerializesCardsArray() {
        when(workbench.applyAiView(any(), any(), any())).thenReturn(Map.of("bizId", "B1"));

        Map<String, Object> result = extension().execute("workbench.layout.save",
                Map.of("cards", List.of(Map.of("id", "a")), "requestKey", "rk-1"), TENANT, USER);

        assertEquals("B1", result.get("bizId"));
        verify(workbench).applyAiView("AI", "[{\"id\":\"a\"}]", "rk-1");
    }

    @Test
    void savePreservesExplicitViewModeAndJsonStringCards() {
        when(workbench.applyAiView(any(), any(), any())).thenReturn(Map.of("bizId", "B2"));

        extension().execute("workbench.layout.save",
                Map.of("viewMode", "CLASSIC", "cards", "[\"backlog\"]"), TENANT, USER);

        verify(workbench).applyAiView(eq("CLASSIC"), eq("[\"backlog\"]"), any());
    }

    @Test
    void pinDelegatesToWorkbenchPin() {
        when(workbench.pin(any(), any())).thenReturn(Map.of("bizId", "B3"));

        Map<String, Object> result = extension().execute("workbench.layout.pin",
                Map.of("cards", "[\"calendar\"]", "requestKey", "rk-pin"), TENANT, USER);

        assertEquals("B3", result.get("bizId"));
        verify(workbench).pin("[\"calendar\"]", "rk-pin");
    }

    @Test
    void noticePublishMapsBoAndRecordsPublishedEvent() {
        when(notices.publish(any(SysNoticeBo.class), eq(false))).thenReturn(1);

        Map<String, Object> result = extension().execute("notice.publish",
                Map.of("noticeTitle", "系统升级通知", "content", "今晚维护"), TENANT, USER);

        ArgumentCaptor<SysNoticeBo> captor = ArgumentCaptor.forClass(SysNoticeBo.class);
        verify(notices).publish(captor.capture(), eq(false));
        SysNoticeBo bo = captor.getValue();
        assertEquals("系统升级通知", bo.getNoticeTitle());
        assertEquals("2", bo.getNoticeType());
        assertEquals("今晚维护", bo.getNoticeContent());
        assertEquals("0", bo.getStatus());
        assertEquals(1, result.get("rows"));
        assertEquals("系统升级通知", result.get("noticeTitle"));
        assertEquals("NoticePublished", result.get("event"));
    }

    @Test
    void noticePublishRequiresTitle() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> extension().execute("notice.publish", Map.of("content", "无标题"), TENANT, USER));
        assertTrue(ex.getMessage().contains("noticeTitle"));
    }

    @Test
    void missingPortsFailFast() {
        WorkbenchNoticeActionExtension noWorkbench = new WorkbenchNoticeActionExtension(
                provider(null), provider(null), provider(null), new ObjectMapper());
        assertThrows(IllegalStateException.class,
                () -> noWorkbench.execute("workbench.layout.cards", Map.of(), TENANT, USER));
        assertThrows(IllegalStateException.class,
                () -> noWorkbench.execute("workbench.layout.pin", Map.of(), TENANT, USER));
        assertThrows(IllegalStateException.class,
                () -> noWorkbench.execute("notice.publish", Map.of("noticeTitle", "t"), TENANT, USER));
    }
}
