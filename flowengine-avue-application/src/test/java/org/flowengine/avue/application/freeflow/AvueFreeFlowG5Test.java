package org.flowengine.avue.application.freeflow;

import org.flowengine.avue.domain.model.entity.FreeFlowInst;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;
import org.flowengine.avue.domain.repository.FreeFlowRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * G5 自由流增强（撤回 / 催办 / 超时）服务层单测。
 * 20261003-chenweihua：按 TDD 红→绿交付——先钉死服务层行为契约再实现；
 * 仓储层并发正确性（CAS）已在 FreeFlowRepositoryImpl 用参数化 SQL 保证，
 * 本测试只 Mock 仓储、聚焦服务编排与权限/状态校验，不连真实库。
 * <p>
 * 覆盖验收：撤回（未处理可撤/已处理不可撤/非发起人不可撤）、催办（次数递增/
 * 状态校验）、超时扫描（未超时不标/超时标定/CAS 幂等）的正常+边界+异常场景。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueFreeFlowG5Test {

    @Mock
    private FreeFlowRepository freeFlowRepository;

    @InjectMocks
    private AvueFreeFlowApplicationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    // ==================== 撤回 recall ====================

    private static FreeFlowInst openInst(Long id, String starter, Long currentTaskId) {
        return new FreeFlowInst().setId(id).setStarter(starter).setStatus("open").setCurrentTaskId(currentTaskId);
    }

    private static FreeFlowTask pendingTask(Long id, Long instId) {
        return new FreeFlowTask().setId(id).setInstId(instId).setAction("pending").setCreateTime(LocalDateTime.now().minusHours(1));
    }

    @Test
    void recallWhenPendingSucceeds() {
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L));
        when(freeFlowRepository.recallInst(eq(1L), eq(10L), any())).thenReturn(true);
        when(freeFlowRepository.terminatePendingTasks(1L)).thenReturn(2);

        Map<String, Object> result = service.recall(1L);

        assertEquals("recalled", result.get("status"));
        assertEquals(2, result.get("cancelledTasks"));
        // 只有实例撤回 CAS 成功才允许终止剩余待办（先撤后终，顺序不可颠倒）
        verify(freeFlowRepository, times(1)).recallInst(eq(1L), eq(10L), any());
        verify(freeFlowRepository, times(1)).terminatePendingTasks(1L);
    }

    @Test
    void recallHandledTaskRejects() {
        // 任务已被他人处理：EXISTS(pending) 判负导致 CAS 返回 false，不许撤回
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L));
        when(freeFlowRepository.recallInst(eq(1L), eq(10L), any())).thenReturn(false);

        ServiceException e = assertThrows(ServiceException.class, () -> service.recall(1L));

        assertTrue(e.getMessage().contains("任务已被处理"));
        // 撤回失败绝不能顺手终止待办——那会把已处理的流程打成 cancelled 假象
        verify(freeFlowRepository, never()).terminatePendingTasks(any());
    }

    @Test
    void recallByNonStarterRejects() {
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U2", 10L));

        ServiceException e = assertThrows(ServiceException.class, () -> service.recall(1L));

        assertTrue(e.getMessage().contains("发起人"));
        verify(freeFlowRepository, never()).recallInst(any(), any(), any());
    }

    @Test
    void recallClosedInstRejects() {
        FreeFlowInst closed = openInst(1L, "U1", 10L);
        closed.setStatus("cancel");
        when(freeFlowRepository.getInst(1L)).thenReturn(closed);

        ServiceException e = assertThrows(ServiceException.class, () -> service.recall(1L));

        assertTrue(e.getMessage().contains("已结束"));
        verify(freeFlowRepository, never()).recallInst(any(), any(), any());
    }

    @Test
    void recallMissingInstRejects() {
        when(freeFlowRepository.getInst(99L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.recall(99L));

        assertTrue(e.getMessage().contains("流程不存在"));
        verify(freeFlowRepository, never()).recallInst(any(), any(), any());
        verify(freeFlowRepository, never()).terminatePendingTasks(any());
    }

    @Test
    void recallOpenInstWithoutPointerRejects() {
        // open 实例理论必有指针，防御性兜底：指针为空不允许撤回（无法定位"当前棒"）
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", null));

        ServiceException e = assertThrows(ServiceException.class, () -> service.recall(1L));

        assertTrue(e.getMessage().contains("已结束") || e.getMessage().contains("撤回"));
        verify(freeFlowRepository, never()).recallInst(any(), any(), any());
    }

    // ==================== 催办 urge ====================

    @Test
    void urgeIncrementsCount() {
        FreeFlowTask task = pendingTask(10L, 1L);
        when(freeFlowRepository.getTask(10L)).thenReturn(task);
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L));
        when(freeFlowRepository.urgeTask(eq(10L), any())).thenReturn(true);
        // CAS 成功后回读最新次数：催办前已是 1 次，本次 +1 → 2
        FreeFlowTask fresh = pendingTask(10L, 1L);
        fresh.setUrgeCount(2);
        fresh.setUrgeTime(LocalDateTime.now());
        when(freeFlowRepository.getTask(10L)).thenReturn(task, fresh);

        Map<String, Object> result = service.urge(10L);

        assertEquals("10", result.get("taskId"));
        assertEquals(2, result.get("urgeCount"));
        verify(freeFlowRepository, times(1)).urgeTask(eq(10L), any());
    }

    @Test
    void urgeHandledTaskRejects() {
        FreeFlowTask done = pendingTask(10L, 1L);
        done.setAction("approved");
        when(freeFlowRepository.getTask(10L)).thenReturn(done);

        ServiceException e = assertThrows(ServiceException.class, () -> service.urge(10L));

        assertTrue(e.getMessage().contains("已处理"));
        verify(freeFlowRepository, never()).urgeTask(any(), any());
    }

    @Test
    void urgeClosedInstRejects() {
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L));
        FreeFlowInst closed = openInst(1L, "U1", 10L);
        closed.setStatus("done");
        when(freeFlowRepository.getInst(1L)).thenReturn(closed);

        ServiceException e = assertThrows(ServiceException.class, () -> service.urge(10L));

        assertTrue(e.getMessage().contains("已结束"));
        verify(freeFlowRepository, never()).urgeTask(any(), any());
    }

    @Test
    void urgeByStrangerRejects() {
        // 非发起人且非参与人（处理人/抄送人）无权催办：me=U1、发起人=U2、非参与人
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U2", 10L));
        when(freeFlowRepository.isParticipant(1L, "U1")).thenReturn(false);

        ServiceException e = assertThrows(ServiceException.class, () -> service.urge(10L));

        assertTrue(e.getMessage().contains("无权催办"));
        verify(freeFlowRepository, never()).urgeTask(any(), any());
    }

    @Test
    void urgeByParticipantAllowed() {
        // 相关人（抄送人）可催：me=U1 非发起人 U2，但 isParticipant=true
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U2", 10L));
        when(freeFlowRepository.isParticipant(1L, "U1")).thenReturn(true);
        when(freeFlowRepository.urgeTask(eq(10L), any())).thenReturn(true);
        FreeFlowTask fresh = pendingTask(10L, 1L);
        fresh.setUrgeCount(1);
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L), fresh);

        Map<String, Object> result = service.urge(10L);

        assertEquals(1, result.get("urgeCount"));
        verify(freeFlowRepository, times(1)).urgeTask(eq(10L), any());
    }

    @Test
    void urgeCasFailRejects() {
        // 并发窗口：读时 pending，CAS 时已被他人处理 → 抛错，不返回虚假成功
        when(freeFlowRepository.getTask(10L)).thenReturn(pendingTask(10L, 1L));
        when(freeFlowRepository.getInst(1L)).thenReturn(openInst(1L, "U1", 10L));
        when(freeFlowRepository.urgeTask(eq(10L), any())).thenReturn(false);

        ServiceException e = assertThrows(ServiceException.class, () -> service.urge(10L));

        // 注意连续子串："任务已被处理" 中应断"已被处理"，"已处理"不连续
        assertTrue(e.getMessage().contains("已被处理"));
    }

    // ==================== 超时扫描 timeoutScan ====================

    @Test
    void scanSkipsNotOverdue() {
        FreeFlowTask notOverdue = pendingTask(10L, 1L);
        notOverdue.setTimeoutHours(72);
        when(freeFlowRepository.listTimeoutCandidates()).thenReturn(List.of(notOverdue));

        Map<String, Object> result = service.timeoutScan();

        assertEquals(1, result.get("scanned"));
        assertEquals(0, result.get("marked"));
        verify(freeFlowRepository, never()).markTaskTimeout(any(), any());
    }

    @Test
    void scanMarksOverdue() {
        FreeFlowTask overdue = pendingTask(10L, 1L);
        overdue.setTimeoutHours(72);
        overdue.setCreateTime(LocalDateTime.now().minusDays(4)); // 超时 1 天
        when(freeFlowRepository.listTimeoutCandidates()).thenReturn(List.of(overdue));
        when(freeFlowRepository.markTaskTimeout(eq(10L), any())).thenReturn(true);

        Map<String, Object> result = service.timeoutScan();

        assertEquals(1, result.get("scanned"));
        assertEquals(1, result.get("marked"));
        verify(freeFlowRepository, times(1)).markTaskTimeout(eq(10L), any());
    }

    @Test
    void scanSkipsAlreadyMarked() {
        // CAS 幂等：任务已被标过（或并发处理），第二次扫描不计入 marked
        FreeFlowTask overdue = pendingTask(10L, 1L);
        overdue.setTimeoutHours(72);
        overdue.setCreateTime(LocalDateTime.now().minusDays(4));
        when(freeFlowRepository.listTimeoutCandidates()).thenReturn(List.of(overdue));
        when(freeFlowRepository.markTaskTimeout(eq(10L), any())).thenReturn(false);

        Map<String, Object> result = service.timeoutScan();

        assertEquals(1, result.get("scanned"));
        assertEquals(0, result.get("marked"));
    }

    @Test
    void scanMixedWhenSomeOverdue() {
        FreeFlowTask ok = pendingTask(11L, 1L);
        ok.setTimeoutHours(72);
        ok.setCreateTime(LocalDateTime.now().minusHours(1));
        FreeFlowTask overdue = pendingTask(12L, 1L);
        overdue.setTimeoutHours(72);
        overdue.setCreateTime(LocalDateTime.now().minusDays(4));
        when(freeFlowRepository.listTimeoutCandidates()).thenReturn(List.of(ok, overdue));
        when(freeFlowRepository.markTaskTimeout(eq(12L), any())).thenReturn(true);

        Map<String, Object> result = service.timeoutScan();

        assertEquals(2, result.get("scanned"));
        assertEquals(1, result.get("marked"));
        verify(freeFlowRepository, never()).markTaskTimeout(eq(11L), any());
    }

    // ==================== 纯函数 isOverdue ====================

    @Test
    void overdueExactlyAtLimitIsNotOverdue() {
        FreeFlowTask t = pendingTask(10L, 1L);
        t.setTimeoutHours(72);
        LocalDateTime create = LocalDateTime.of(2026, 10, 1, 8, 0, 0);
        t.setCreateTime(create);
        // 恰好 72h：不到"超过"不算超时（isBefore 严格小于），与"3 天未处理"口径一致
        assertFalse(AvueFreeFlowApplicationService.isOverdue(t, create.plusHours(72)));
    }

    @Test
    void overdueAfterOneSecond() {
        FreeFlowTask t = pendingTask(10L, 1L);
        t.setTimeoutHours(72);
        LocalDateTime create = LocalDateTime.of(2026, 10, 1, 8, 0, 0);
        t.setCreateTime(create);
        assertTrue(AvueFreeFlowApplicationService.isOverdue(t, create.plusHours(72).plusSeconds(1)));
    }

    @Test
    void overdueDisabledWhenHoursZero() {
        FreeFlowTask t = pendingTask(10L, 1L);
        t.setTimeoutHours(0);
        LocalDateTime create = LocalDateTime.of(2026, 10, 1, 8, 0, 0);
        t.setCreateTime(create);
        // hours<=0 = 不设守卫：再久也不算超时
        assertFalse(AvueFreeFlowApplicationService.isOverdue(t, t.getCreateTime().plusDays(30)));
    }

    @Test
    void overdueDefaultsToSeventyTwoHours() {
        FreeFlowTask t = pendingTask(10L, 1L);
        t.setTimeoutHours(null); // 兜底 DEFAULT_TIMEOUT_HOURS=72
        LocalDateTime create = LocalDateTime.of(2026, 10, 1, 8, 0, 0);
        t.setCreateTime(create);
        assertFalse(AvueFreeFlowApplicationService.isOverdue(t, create.plusHours(72)));
        assertTrue(AvueFreeFlowApplicationService.isOverdue(t, create.plusHours(72).plusSeconds(1)));
    }

    @Test
    void overdueNullCreateTimeIsNotOverdue() {
        FreeFlowTask t = pendingTask(10L, 1L);
        t.setCreateTime(null);
        // 创建时间缺失绝不该被误判为超时（宁缓勿错）
        assertFalse(AvueFreeFlowApplicationService.isOverdue(t, LocalDateTime.now()));
    }
}