package org.flowengine.oaproject.task.application.ct.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.event.DomainEventPublisher;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskActivity;
import org.flowengine.oaproject.task.domain.ct.repository.AcceptanceRepository;
import org.flowengine.oaproject.task.domain.ct.repository.ProgressRepository;
import org.flowengine.oaproject.task.domain.ct.repository.StatusSchemeRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskActivityRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.statemachine.StatusScheme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261116-chenweihua：状态唯一写入口单测（ct 重构 T0-04，Mockito 不连真实库）
 * 重点：旁路封堵、守卫装配、乐观锁冲突转业务异常、事件与留痕。
 */
@Tag("dev")
class TaskStateAppServiceTest {

    private TaskRepository taskRepository;
    private StatusSchemeRepository schemeRepository;
    private AcceptanceRepository acceptanceRepository;
    private ProgressRepository progressRepository;
    private TaskActivityRepository activityRepository;
    private DomainEventPublisher eventPublisher;
    private TaskStateAppService service;
    private MockedStatic<LoginHelper> loginMock;

    @BeforeEach
    void setUp() {
        taskRepository = mock(TaskRepository.class);
        schemeRepository = mock(StatusSchemeRepository.class);
        acceptanceRepository = mock(AcceptanceRepository.class);
        progressRepository = mock(ProgressRepository.class);
        activityRepository = mock(TaskActivityRepository.class);
        eventPublisher = mock(DomainEventPublisher.class);
        service = new TaskStateAppService(taskRepository, schemeRepository,
                acceptanceRepository, progressRepository, activityRepository, eventPublisher);
        loginMock = mockStatic(LoginHelper.class);
        loginMock.when(LoginHelper::getUserId).thenReturn(1L);
        loginMock.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        loginMock.when(LoginHelper::getTenantId).thenReturn("000000");
        when(schemeRepository.loadDefault()).thenReturn(defaultScheme());
    }

    @AfterEach
    void tearDown() {
        loginMock.close();
    }

    private StatusScheme defaultScheme() {
        StatusScheme scheme = new StatusScheme(1001L);
        scheme.addStatus(new StatusScheme.StatusDef("DRAFT", "草稿", "TODO", null, 1));
        scheme.addStatus(new StatusScheme.StatusDef("TODO", "待开始", "TODO", null, 2));
        scheme.addStatus(new StatusScheme.StatusDef("DOING", "进行中", "DOING", null, 3));
        scheme.addStatus(new StatusScheme.StatusDef("SUBMITTED", "待提交", "DOING", null, 4));
        scheme.addStatus(new StatusScheme.StatusDef("AUDITING", "待验收", "DOING", null, 5));
        scheme.addStatus(new StatusScheme.StatusDef("DONE", "已完成", "DONE", null, 6));
        scheme.addStatus(new StatusScheme.StatusDef("PAUSED", "已暂停", "DOING", null, 7));
        scheme.addStatus(new StatusScheme.StatusDef("CANCELLED", "已取消", "CANCELLED", null, 8));
        scheme.addStatus(new StatusScheme.StatusDef("VOID", "已作废", "CANCELLED", null, 9));
        String[][] plain = {
                {"DRAFT", "TODO"}, {"TODO", "DOING"}, {"DOING", "SUBMITTED"},
                {"SUBMITTED", "AUDITING"}, {"AUDITING", "DOING"},
                {"DOING", "PAUSED"}, {"PAUSED", "DOING"},
        };
        for (String[] p : plain) {
            scheme.addTransition(new StatusScheme.TransitionDef(p[0], p[1], null));
        }
        scheme.addTransition(new StatusScheme.TransitionDef("AUDITING", "DONE", "{\"acceptanceRequired\":true}"));
        scheme.addTransition(new StatusScheme.TransitionDef("DOING", "VOID", "{\"roles\":[\"OWNER\",\"PM\",\"SYSTEM\"]}"));
        scheme.addTransition(new StatusScheme.TransitionDef("DONE", "DOING", "{\"roles\":[\"OWNER\",\"PM\",\"SYSTEM\"]}"));
        return scheme;
    }

    private Task taskWithStatus(String status) {
        Task t = Task.create("测试任务", "TASK", 1L, "000000");
        t.setId(100L);
        t.setStatusCode(status);
        return t;
    }

    @Test
    void goldenPathPersistsActivityAndPublishesEvent() {
        Task t = taskWithStatus("DOING");
        when(taskRepository.findById(100L)).thenReturn(t);
        service.transit(100L, "SUBMITTED");
        assertEquals("SUBMITTED", t.getStatusCode());
        verify(taskRepository).save(t);
        verify(activityRepository).save(any(TaskActivity.class));
        verify(eventPublisher).publish(any());
    }

    @Test
    void bypassDoingToDoneRejectedWithoutWrite() {
        when(taskRepository.findById(100L)).thenReturn(taskWithStatus("DOING"));
        ServiceException e = assertThrows(ServiceException.class, () -> service.transit(100L, "DONE"));
        assertTrue(e.getMessage().contains("不允许的流转"));
        verify(taskRepository, never()).save(any());
        verify(activityRepository, never()).save(any());
    }

    @Test
    void acceptanceGuardAssembledFromRealData() {
        when(taskRepository.findById(100L)).thenReturn(taskWithStatus("AUDITING"));
        when(acceptanceRepository.existsPassed(100L)).thenReturn(false);
        assertThrows(ServiceException.class, () -> service.transit(100L, "DONE"));
        when(acceptanceRepository.existsPassed(100L)).thenReturn(true);
        service.transit(100L, "DONE");
        verify(taskRepository).save(any());
    }

    @Test
    void voidDeniedForNonOwnerMember() {
        Task t = taskWithStatus("DOING");
        t.setOwnerId(2L);
        t.setCreatorId(2L);
        when(taskRepository.findById(100L)).thenReturn(t);
        assertThrows(ServiceException.class, () -> service.transit(100L, "VOID"));
        t.setOwnerId(1L);
        service.transit(100L, "VOID");
        assertEquals("VOID", t.getStatusCode());
    }

    @Test
    void missingTaskRejected() {
        when(taskRepository.findById(404L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.transit(404L, "TODO"));
    }

    @Test
    void optimisticConflictTranslatedToServiceException() {
        Task t = taskWithStatus("DOING");
        when(taskRepository.findById(100L)).thenReturn(t);
        when(taskRepository.save(any())).thenThrow(new TaskRepository.OptimisticConflictException(100L));
        ServiceException e = assertThrows(ServiceException.class, () -> service.transit(100L, "SUBMITTED"));
        assertTrue(e.getMessage().contains("刷新后重试"));
        verify(activityRepository, never()).save(any());
    }

    @Test
    void projectSchemeOverridesDefault() {
        StatusScheme projectScheme = new StatusScheme(2002L);
        projectScheme.addStatus(new StatusScheme.StatusDef("DOING", "进行中", "DOING", null, 1));
        projectScheme.addStatus(new StatusScheme.StatusDef("DONE", "已完成", "DONE", null, 2));
        projectScheme.addTransition(new StatusScheme.TransitionDef("DOING", "DONE", null));
        Task t = taskWithStatus("DOING");
        t.setProjectId(77L);
        when(taskRepository.findById(100L)).thenReturn(t);
        when(schemeRepository.loadByProject(77L)).thenReturn(projectScheme);
        // 项目方案允许 DOING→DONE（无守卫），全局方案不允许——证明覆盖生效
        service.transit(100L, "DONE");
        assertEquals("DONE", t.getStatusCode());
        verify(schemeRepository, never()).loadDefault();
    }

    @Test
    void noSchemeFailsClosed() {
        when(schemeRepository.loadDefault()).thenReturn(null);
        when(taskRepository.findById(100L)).thenReturn(taskWithStatus("DOING"));
        assertThrows(ServiceException.class, () -> service.transit(100L, "SUBMITTED"));
    }
}