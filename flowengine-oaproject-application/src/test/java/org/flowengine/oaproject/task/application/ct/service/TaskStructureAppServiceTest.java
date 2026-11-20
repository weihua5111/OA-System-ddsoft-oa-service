package org.flowengine.oaproject.task.application.ct.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;
import org.flowengine.oaproject.task.domain.ct.repository.DataScope;
import org.flowengine.oaproject.task.domain.ct.repository.TaskDependencyRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 20261116-chenweihua：结构服务单测（ct 重构 T0-05）
 * 覆盖：层级防环、深度上限、依赖防环、树构建 O(n) 正确性。
 */
@Tag("dev")
class TaskStructureAppServiceTest {

    private TaskRepository taskRepository;
    private TaskDependencyRepository dependencyRepository;
    private CtDataScopeResolver scopeResolver;
    private TaskStructureAppService service;
    private MockedStatic<LoginHelper> loginMock;

    @BeforeEach
    void setUp() {
        taskRepository = mock(TaskRepository.class);
        dependencyRepository = mock(TaskDependencyRepository.class);
        scopeResolver = mock(CtDataScopeResolver.class);
        service = new TaskStructureAppService(taskRepository, dependencyRepository, scopeResolver);
        loginMock = mockStatic(LoginHelper.class);
        loginMock.when(LoginHelper::getUserId).thenReturn(1L);
        loginMock.when(LoginHelper::getTenantId).thenReturn("000000");
        when(scopeResolver.resolveCurrent()).thenReturn(DataScope.unrestricted());
    }

    @AfterEach
    void tearDown() {
        loginMock.close();
    }

    private Task task(long id, Long parentId, int level) {
        Task t = Task.create("任务" + id, "TASK", 1L, "000000");
        t.setId(id);
        t.setParentId(parentId);
        t.setLevel(level);
        t.setRootId(parentId == null ? id : 1L);
        return t;
    }

    @Test
    void moveToOwnDescendantRejected() {
        // 1 → 2 → 3；把 1 移到 3 之下必须拒绝
        Task t1 = task(1L, null, 1);
        Task t3 = task(3L, 2L, 3);
        Task t2 = task(2L, 1L, 2);
        when(taskRepository.findById(1L)).thenReturn(t1);
        when(taskRepository.findById(3L)).thenReturn(t3);
        when(taskRepository.findById(2L)).thenReturn(t2);
        ServiceException e = assertThrows(ServiceException.class, () -> service.move(1L, 3L));
        assertTrue(e.getMessage().contains("环路"));
    }

    @Test
    void moveBeyondMaxLevelRejected() {
        Task t9 = task(9L, null, 1);
        Task t5 = task(5L, 4L, 5);
        when(taskRepository.findById(9L)).thenReturn(t9);
        when(taskRepository.findById(5L)).thenReturn(t5);
        when(taskRepository.findById(4L)).thenReturn(task(4L, 3L, 4));
        when(taskRepository.findById(3L)).thenReturn(task(3L, 2L, 3));
        when(taskRepository.findById(2L)).thenReturn(task(2L, 1L, 2));
        when(taskRepository.findById(1L)).thenReturn(task(1L, null, 1));
        assertThrows(ServiceException.class, () -> service.move(9L, 5L));
    }

    @Test
    void moveUpdatesSubtreeLevels() {
        Task t1 = task(1L, null, 1);
        Task t2 = task(2L, 1L, 2);
        Task t3 = task(3L, 2L, 3);
        Task newParent = task(10L, null, 1);
        when(taskRepository.findById(1L)).thenReturn(t1);
        when(taskRepository.findById(10L)).thenReturn(newParent);
        when(taskRepository.findChildren(1L)).thenReturn(List.of(t2));
        when(taskRepository.findChildren(2L)).thenReturn(List.of(t3));
        when(taskRepository.findChildren(3L)).thenReturn(List.of());
        service.move(1L, 10L);
        assertEquals(2, t1.getLevel());
        assertEquals(3, t2.getLevel());
        assertEquals(4, t3.getLevel());
        assertEquals(10L, t2.getRootId());
        assertEquals(10L, t3.getRootId());
    }

    @Test
    void selfDependencyRejected() {
        when(taskRepository.findById(1L)).thenReturn(task(1L, null, 1));
        assertThrows(ServiceException.class, () -> service.addDependency(1L, 1L, "FS", 0));
    }

    @Test
    void dependencyCycleRejected() {
        // 已有 2 依赖 1；再加 1 依赖 2 应拒绝
        when(taskRepository.findById(1L)).thenReturn(task(1L, null, 1));
        when(taskRepository.findById(2L)).thenReturn(task(2L, null, 1));
        TaskDependency existing = new TaskDependency();
        existing.setTaskId(2L);
        existing.setTargetTaskId(1L);
        when(dependencyRepository.findByTaskId(1L)).thenReturn(List.of());
        when(dependencyRepository.findByTaskId(2L)).thenReturn(List.of(existing));
        ServiceException e = assertThrows(ServiceException.class, () -> service.addDependency(1L, 2L, "FS", 0));
        assertTrue(e.getMessage().contains("环路"));
    }

    @Test
    void duplicateDependencyRejected() {
        when(taskRepository.findById(1L)).thenReturn(task(1L, null, 1));
        when(taskRepository.findById(2L)).thenReturn(task(2L, null, 1));
        TaskDependency existing = new TaskDependency();
        existing.setTaskId(1L);
        existing.setTargetTaskId(2L);
        when(dependencyRepository.findByTaskId(1L)).thenReturn(List.of(existing));
        assertThrows(ServiceException.class, () -> service.addDependency(1L, 2L, "FS", 0));
    }

    @Test
    void validDependencySaved() {
        when(taskRepository.findById(1L)).thenReturn(task(1L, null, 1));
        when(taskRepository.findById(2L)).thenReturn(task(2L, null, 1));
        when(dependencyRepository.findByTaskId(anyLong())).thenReturn(List.of());
        when(dependencyRepository.save(any())).thenReturn(99L);
        Long id = service.addDependency(1L, 2L, "SS", 2);
        assertEquals(99L, id);
    }

    @Test
    void buildTreeMountsChildrenOnce() {
        Task root = task(1L, null, 1);
        Task c1 = task(2L, 1L, 2);
        Task c2 = task(3L, 1L, 2);
        Task gc = task(4L, 2L, 3);
        List<TaskStructureAppService.TreeNode> roots = service.buildTree(List.of(root, c1, c2, gc));
        assertEquals(1, roots.size());
        assertEquals(2, roots.get(0).children().size());
        assertEquals(1, roots.get(0).children().get(0).children().size());
        assertEquals(4L, roots.get(0).children().get(0).children().get(0).task().getId());
    }

    @Test
    void layerUsesRootOnlyQueryWithScope() {
        Task root = task(1L, null, 1);
        when(taskRepository.page(any(TaskQuery.class), any(DataScope.class)))
                .thenReturn(new TaskRepository.PageResult(1, List.of(root), 1, 200));
        List<Task> rows = service.layer(7L, null);
        assertEquals(1, rows.size());
    }
}