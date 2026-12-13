package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRecycleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P2b 纯化后端口行为锁定（Activity/Baseline/Notification/Recycle 路径）：
 * IPage 重建口径（rows/total 透传、分页归一）、回收站可见范围短路、异常文案逐字。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P2b 端口行为锁定")
class PmM4P2bPortBehaviorTest extends PmApplicationTestSupport {

    @Mock
    private PmActivityRepository activityRepository;
    @Mock
    private PmBaselineRepository baselineRepository;
    @Mock
    private PmNotificationRepository notificationRepository;
    @Mock
    private PmRecycleRepository recycleRepository;
    @Mock
    private PmProjectRepository projectRepository;
    @Mock
    private PmMemberRepository memberRepository;

    @InjectMocks
    private PmActivityApplicationService activityService;
    @InjectMocks
    private PmBaselineApplicationService baselineService;
    @InjectMocks
    private PmNotificationApplicationService notificationService;
    @InjectMocks
    private PmRecycleApplicationService recycleService;

    @Test
    @DisplayName("activity page：分页归一 + PageResult 按原口径重建 IPage")
    void activity_分页重建() {
        PmActivity row = new PmActivity();
        when(activityRepository.selectPageByProject(eq(1), eq(10), eq(PROJECT_ID), any(), any()))
                .thenReturn(PageResult.of(List.of(row), 42L, 1, 10));
        IPage<PmActivity> out = activityService.page(null, null, PROJECT_ID, null, null);
        assertEquals(42L, out.getTotal());
        assertSame(row, out.getRecords().get(0));
    }

    @Test
    @DisplayName("activity page：projectId 为空直接拒绝且不触库")
    void activity_空参拒绝() {
        assertThrows(ServiceException.class, () -> activityService.page(1, 10, null, null, null));
        verify(activityRepository, never()).selectPageByProject(anyInt(), anyInt(), any(), any(), any());
    }

    @Test
    @DisplayName("baseline list：命名端口结果透传")
    void baseline_列表透传() {
        PmBaseline b = new PmBaseline();
        when(baselineRepository.selectByProjectIdOrderVersionNoDesc(PROJECT_ID)).thenReturn(List.of(b));
        assertSame(b, baselineService.list(PROJECT_ID).get(0));
        verify(permission).requireView(PROJECT_ID);
    }

    @Test
    @DisplayName("notification page/unreadCount：本人口径与计数透传")
    void notification_分页与计数() {
        PmNotification n = new PmNotification();
        when(notificationRepository.selectPageByUserId(1, 20, 1L, "0"))
                .thenReturn(PageResult.of(List.of(n), 7L, 1, 20));
        IPage<PmNotification> out = notificationService.page("0", 1, 20);
        assertEquals(7L, out.getTotal());
        assertSame(n, out.getRecords().get(0));
        when(notificationRepository.countByUserIdAndIsRead(1L, "0")).thenReturn(3L);
        assertEquals(3L, notificationService.unreadCount());
    }

    @Test
    @DisplayName("recycle page：非超管无可见项目直接空页且不触库")
    void recycle_可见范围短路() {
        when(permission.isSuperAdmin()).thenReturn(false);
        when(memberRepository.selectList(any())).thenReturn(List.<PmMember>of());
        when(projectRepository.selectByManagerIdIncludeDeleted(any())).thenReturn(List.of());
        IPage<PmRecycle> empty = recycleService.page(null, 1, 10);
        assertEquals(0L, empty.getTotal());
        verify(recycleRepository, never()).selectPageByProjectScope(anyInt(), anyInt(), any(), any());
    }

    @Test
    @DisplayName("recycle page：越权项目 403 文案逐字")
    void recycle_越权拒绝() {
        when(permission.isSuperAdmin()).thenReturn(false);
        when(memberRepository.selectList(any())).thenReturn(List.<PmMember>of());
        when(projectRepository.selectByManagerIdIncludeDeleted(any())).thenReturn(List.of());
        ServiceException e = assertThrows(ServiceException.class, () -> recycleService.page(999L, 1, 10));
        assertEquals("无权查看该项目回收站", e.getMessage());
    }
}
