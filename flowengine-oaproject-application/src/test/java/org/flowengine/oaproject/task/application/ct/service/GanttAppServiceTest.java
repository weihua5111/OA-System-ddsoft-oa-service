package org.flowengine.oaproject.task.application.ct.service;

import org.flowengine.oaproject.task.application.ct.dto.GanttViewVO;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;
import org.flowengine.oaproject.task.domain.ct.repository.DataScope;
import org.flowengine.oaproject.task.domain.ct.repository.TaskDependencyRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.repository.UserNameGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261116-chenweihua：甘特服务单测（ct 重构 T0-06）
 * 核心断言：真实数据下 CPM 字段下发（旧系统仅 Mock 生效的假能力根治）。
 */
@Tag("dev")
class GanttAppServiceTest {

    private TaskRepository taskRepository;
    private TaskDependencyRepository dependencyRepository;
    private UserNameGateway userNameGateway;
    private CtDataScopeResolver scopeResolver;
    private GanttAppService service;

    @BeforeEach
    void setUp() {
        taskRepository = mock(TaskRepository.class);
        dependencyRepository = mock(TaskDependencyRepository.class);
        userNameGateway = mock(UserNameGateway.class);
        scopeResolver = mock(CtDataScopeResolver.class);
        service = new GanttAppService(taskRepository, dependencyRepository, userNameGateway, scopeResolver);
        when(scopeResolver.resolveCurrent()).thenReturn(DataScope.unrestricted());
    }

    private Task task(long id, LocalDateTime start, LocalDateTime end) {
        Task t = Task.create("任务" + id, "TASK", 1L, "000000");
        t.setId(id);
        t.setOwnerId(1L);
        t.setPlanStart(start);
        t.setPlanEnd(end);
        return t;
    }

    @Test
    void criticalPathDeliveredOnRealData() {
        // A 3天 → B 4天 → D 2天；A → C 2天 → D；关键路径 A/B/D
        LocalDateTime d0 = LocalDateTime.of(2026, 11, 16, 0, 0);
        Task a = task(1L, d0, d0.plusDays(2));
        Task b = task(2L, d0.plusDays(3), d0.plusDays(6));
        Task c = task(3L, d0.plusDays(3), d0.plusDays(4));
        Task d = task(4L, d0.plusDays(7), d0.plusDays(8));
        when(taskRepository.page(any(TaskQuery.class), any(DataScope.class)))
                .thenReturn(new TaskRepository.PageResult(4, List.of(a, b, c, d), 1, 200));
        TaskDependency ab = dep(2L, 1L);
        TaskDependency bd = dep(4L, 2L);
        TaskDependency ac = dep(3L, 1L);
        TaskDependency cd = dep(4L, 3L);
        when(dependencyRepository.findByTaskIds(anyCollection())).thenReturn(List.of(ab, bd, ac, cd));
        when(userNameGateway.namesOf(anyCollection())).thenReturn(Map.of(1L, "张三"));

        GanttViewVO view = service.gantt(7L);
        assertEquals(4, view.tasks().size());
        Map<Long, GanttViewVO.GanttTaskVO> byId = view.tasks().stream()
                .collect(java.util.stream.Collectors.toMap(GanttViewVO.GanttTaskVO::id, v -> v));
        assertTrue(byId.get(1L).critical());
        assertTrue(byId.get(2L).critical());
        assertTrue(byId.get(4L).critical());
        assertFalse(byId.get(3L).critical());
        assertEquals(2, byId.get(3L).totalFloat());
        assertEquals(2, byId.get(3L).freeFloat());
        assertEquals("张三", byId.get(1L).ownerName());
        assertEquals(4, view.dependencies().size());
        // 批量查询：禁止逐任务 N+1
        verify(dependencyRepository, never()).findByTaskId(any());
    }

    @Test
    void emptySetReturnsEmptyView() {
        when(taskRepository.page(any(TaskQuery.class), any(DataScope.class)))
                .thenReturn(new TaskRepository.PageResult(0, List.of(), 1, 200));
        GanttViewVO view = service.gantt(7L);
        assertTrue(view.tasks().isEmpty());
        assertTrue(view.dependencies().isEmpty());
    }

    @Test
    void durationFallsBackToEstHours() {
        Task t = task(1L, null, null);
        t.setEstHours(new java.math.BigDecimal("20"));
        when(taskRepository.page(any(TaskQuery.class), any(DataScope.class)))
                .thenReturn(new TaskRepository.PageResult(1, List.of(t), 1, 200));
        when(dependencyRepository.findByTaskIds(anyCollection())).thenReturn(List.of());
        when(userNameGateway.namesOf(anyCollection())).thenReturn(Map.of());
        GanttViewVO view = service.gantt(7L);
        // 20h / 8h = 2.5 → 向上取整 3 天
        assertEquals(3, view.tasks().get(0).durationDays());
    }

    private TaskDependency dep(long taskId, long targetId) {
        TaskDependency d = new TaskDependency();
        d.setTaskId(taskId);
        d.setTargetTaskId(targetId);
        d.setDepType("FS");
        d.setLagDays(0);
        return d;
    }
}