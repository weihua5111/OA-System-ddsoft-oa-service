package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmDailySnapshotRepository;
import org.flowengine.pm.domain.repository.PmIterationRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 迭代应用服务契约测试：
 * ①三态 planning→active→closed，同项目仅一个 active，关闭后只读；
 * ②close 未完成项（含 statusCategory 为 null）必须显式去向 backlog/iteration，否则拒绝；
 * ③转入目标须同项目、非自身、非关闭；④乐观锁 0 行 → 409。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmIterationApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long ITERATION_ID = 400L;
    private static final Long TARGET_ID = 401L;

    @Mock
    private PmIterationRepository iterationRepository;
    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmDailySnapshotRepository dailySnapshotRepository;

    @InjectMocks
    private PmIterationApplicationService service;

    private PmIteration existing(String status) {
        PmIteration it = new PmIteration();
        it.setId(ITERATION_ID);
        it.setProjectId(PROJECT_ID);
        it.setName("Sprint 1");
        it.setStatus(status);
        it.setStartDate(LocalDate.now().minusDays(14));
        it.setEndDate(LocalDate.now());
        it.setVersion(2);
        return it;
    }

    private static PmTask task(Long id, String statusCategory) {
        PmTask t = new PmTask();
        t.setId(id);
        t.setStatusCategory(statusCategory);
        return t;
    }

    // ---------- insert ----------

    @Test
    void insert_happyStartsPlanning() {
        when(iterationRepository.insert(any(PmIteration.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmIteration.class).setId(ITERATION_ID);
            return 1;
        });
        PmIteration entity = new PmIteration();
        entity.setProjectId(PROJECT_ID);
        entity.setName("Sprint 1");
        entity.setStartDate(LocalDate.now());
        entity.setEndDate(LocalDate.now().plusDays(14));

        Long id = service.insert(entity);

        assertEquals(ITERATION_ID, id);
        assertEquals("planning", entity.getStatus());
        assertEquals(0, entity.getVersion());
        assertEquals("000000", entity.getTenantId());
    }

    @Test
    void insert_endNotAfterStartRejected() {
        PmIteration entity = new PmIteration();
        entity.setProjectId(PROJECT_ID);
        entity.setName("Sprint 1");
        entity.setStartDate(LocalDate.now());
        entity.setEndDate(LocalDate.now());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("结束日期必须晚于开始日期"));
    }

    @Test
    void insert_negativeCapacityRejected() {
        PmIteration entity = new PmIteration();
        entity.setProjectId(PROJECT_ID);
        entity.setName("Sprint 1");
        entity.setCapacityPoints(new BigDecimal("-1"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("容量点数不能为负数"));
    }

    // ---------- start ----------

    @Test
    void start_happyPlanningToActive() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("planning"));
        when(iterationRepository.countByProjectIdAndStatus(any(), eq("active"))).thenReturn(0L);
        when(iterationRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.start(ITERATION_ID);

        ArgumentCaptor<PmIteration> patch = ArgumentCaptor.forClass(PmIteration.class);
        verify(iterationRepository).updateWithVersion(patch.capture(), eq(2));
        assertEquals("active", patch.getValue().getStatus());
    }

    @Test
    void start_anotherActiveIterationRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("planning"));
        when(iterationRepository.countByProjectIdAndStatus(any(), eq("active"))).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(ITERATION_ID));
        assertTrue(ex.getMessage().contains("项目已有进行中的迭代"));
        verify(iterationRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void start_notPlanningRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("closed"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(ITERATION_ID));
        assertTrue(ex.getMessage().contains("只有规划中的迭代可启动"));
    }

    // ---------- close：未完成项去向 ----------

    @Test
    void close_unfinishedWithoutTargetRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        // null 类别也算未完成（SQL notIn 会漏 NULL，服务须内存判定）
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, null), task(12L, "doing")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.close(ITERATION_ID, null, null));
        assertTrue(ex.getMessage().contains("2 个未完成项"));
        assertTrue(ex.getMessage().contains("backlog"));
        assertTrue(ex.getMessage().contains("iteration"));
        verify(iterationRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void close_backlogClearsIterationAssignment() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, null), task(12L, "doing")));
        when(iterationRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.close(ITERATION_ID, "backlog", null);

        verify(taskRepository).reassignIteration(eq(List.of(11L, 12L)), isNull(), eq("1"));
        ArgumentCaptor<PmIteration> patch = ArgumentCaptor.forClass(PmIteration.class);
        verify(iterationRepository).updateWithVersion(patch.capture(), eq(2));
        assertEquals("closed", patch.getValue().getStatus());
    }

    @Test
    void close_transferToTargetIteration() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, "todo")));
        PmIteration target = existing("planning");
        target.setId(TARGET_ID);
        when(iterationRepository.selectById(TARGET_ID)).thenReturn(target);
        when(iterationRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.close(ITERATION_ID, "iteration", TARGET_ID);

        verify(taskRepository).reassignIteration(eq(List.of(11L)), eq(TARGET_ID), eq("1"));
    }

    @Test
    void close_targetIsSelfRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, "todo")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.close(ITERATION_ID, "iteration", ITERATION_ID));
        assertTrue(ex.getMessage().contains("目标迭代不能是当前关闭的迭代"));
    }

    @Test
    void close_targetClosedRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, "todo")));
        PmIteration target = existing("closed");
        target.setId(TARGET_ID);
        when(iterationRepository.selectById(TARGET_ID)).thenReturn(target);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.close(ITERATION_ID, "iteration", TARGET_ID));
        assertTrue(ex.getMessage().contains("目标迭代已关闭，不能转入"));
    }

    @Test
    void close_targetMissingRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, "todo")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.close(ITERATION_ID, "iteration", null));
        assertTrue(ex.getMessage().contains("请选择转入的目标迭代"));
    }

    @Test
    void close_targetFromOtherProjectRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, "todo")));
        PmIteration target = existing("planning");
        target.setId(TARGET_ID);
        target.setProjectId(999L);
        when(iterationRepository.selectById(TARGET_ID)).thenReturn(target);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.close(ITERATION_ID, "iteration", TARGET_ID));
        assertTrue(ex.getMessage().contains("目标迭代不存在或不属于本项目"));
    }

    @Test
    void close_allFinishedClosesWithoutReassign() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of(task(11L, "done"), task(12L, "closed")));
        when(iterationRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.close(ITERATION_ID, null, null);

        verify(taskRepository, never()).reassignIteration(anyList(), any(), anyString());
        ArgumentCaptor<PmIteration> patch = ArgumentCaptor.forClass(PmIteration.class);
        verify(iterationRepository).updateWithVersion(patch.capture(), eq(2));
        assertEquals("closed", patch.getValue().getStatus());
    }

    @Test
    void close_notActiveRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("planning"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.close(ITERATION_ID, null, null));
        assertTrue(ex.getMessage().contains("只有进行中的迭代可关闭"));
    }

    @Test
    void close_versionConflictReturns409() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(taskRepository.selectList(any())).thenReturn(List.of());
        when(iterationRepository.updateWithVersion(any(), eq(2))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.close(ITERATION_ID, null, null));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("迭代已被其他人修改"));
    }

    // ---------- update / delete ----------

    @Test
    void update_closedReadonlyRejected() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("closed"));
        PmIteration entity = new PmIteration();
        entity.setId(ITERATION_ID);
        entity.setName("改名");
        entity.setVersion(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertTrue(ex.getMessage().contains("迭代已关闭，只读不可修改"));
    }

    @Test
    void update_versionConflictReturns409() {
        when(iterationRepository.selectById(ITERATION_ID)).thenReturn(existing("active"));
        when(iterationRepository.updateWithVersion(any(), eq(2))).thenReturn(0);
        PmIteration entity = new PmIteration();
        entity.setId(ITERATION_ID);
        entity.setName("改名");
        entity.setVersion(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("迭代已被其他人修改"));
    }

    @Test
    void delete_withTasksRejected() {
        when(iterationRepository.selectByIds(any())).thenReturn(List.of(existing("planning")));
        when(taskRepository.selectCount(any())).thenReturn(3L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(List.of(ITERATION_ID)));
        assertTrue(ex.getMessage().contains("迭代下仍有任务"));
        verify(iterationRepository, never()).deleteByIds(anyList());
    }
}