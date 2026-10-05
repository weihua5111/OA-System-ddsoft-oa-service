package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowable.common.engine.api.FlowableObjectNotFoundException;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.IdentityService;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.doNothing;

/**
 * FlowableEngineService 撤回功能单元测试
 * <p>
 * 开发时间: 2026-09-05
 * 作者: chenweihua
 * <p>
 * 测试撤回流程功能的各个场景，包括正常撤回、异常情况等
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FlowableEngineServiceWithdrawTest {

    @Mock
    private ProcessEngine processEngine;

    @Mock
    private RepositoryService repositoryService;

    @Mock
    private RuntimeService runtimeService;

    @Mock
    private TaskService taskService;

    @Mock
    private IdentityService identityService;

    @InjectMocks
    private FlowableEngineService flowableEngineService;

    private ProcessInstance mockProcessInstance;
    private Task mockActiveTask;
    private HistoricTaskInstance mockHistoricTask;

    @BeforeEach
    void setUp() {
        // Mock 流程实例
        mockProcessInstance = mock(ProcessInstance.class);
        when(mockProcessInstance.getId()).thenReturn("test-inst-001");
        when(mockProcessInstance.getProcessDefinitionId()).thenReturn("test-process:1:001");

        // Mock 当前活动任务
        mockActiveTask = mock(Task.class);
        when(mockActiveTask.getId()).thenReturn("active-task-001");
        when(mockActiveTask.getProcessInstanceId()).thenReturn("test-inst-001");

        // Mock 历史任务
        mockHistoricTask = mock(HistoricTaskInstance.class);
        when(mockHistoricTask.getId()).thenReturn("historic-task-001");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("previous-step");
        when(mockHistoricTask.getAssignee()).thenReturn("user-001");
        when(mockHistoricTask.getEndTime()).thenReturn(new java.util.Date());
    }

    @Test
    void testWithdrawProcess_Success() {
        // Given: 正常撤回场景
        when(mockActiveTask.getTaskDefinitionKey()).thenReturn("current-step");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("previous-step");

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(Arrays.asList(mockHistoricTask));

        org.flowable.engine.runtime.ChangeActivityStateBuilder mockBuilder = 
                mock(org.flowable.engine.runtime.ChangeActivityStateBuilder.class);
        when(processEngine.getRuntimeService()
                .createChangeActivityStateBuilder())
                .thenReturn(mockBuilder);
        when(mockBuilder.processInstanceId("test-inst-001")).thenReturn(mockBuilder);
        when(mockBuilder.moveActivityIdTo("current-step", "previous-step")).thenReturn(mockBuilder);
        doNothing().when(mockBuilder).changeState();

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .taskDefinitionKey("previous-step")
                .list()).thenReturn(new ArrayList<>());

        // When: 执行撤回
        flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Then: 验证调用
        verify(runtimeService).createProcessInstanceQuery();
        verify(taskService).createTaskQuery();
        verify(processEngine).getHistoryService();
        verify(taskService).deleteTask("active-task-001", "撤回流程删除当前任务");
        
        // 验证动态节点迁移API调用正确 - 关键验证点
        verify(mockBuilder).processInstanceId("test-inst-001");
        verify(mockBuilder).moveActivityIdTo("current-step", "previous-step");
        verify(mockBuilder).changeState();
        
        verify(runtimeService).setVariable(eq("test-inst-001"), eq("__withdraw_reason"), anyString());
        verify(runtimeService).setVariable(eq("test-inst-001"), eq("__withdraw_userId"), eq("user-001"));
        verify(runtimeService).setVariable(eq("test-inst-001"), eq("__withdraw_time"), any(LocalDateTime.class));
    }

    @Test
    void testWithdrawProcess_NullInstId() {
        // Given: 流程实例ID为空
        // When & Then: 抛出异常
        assertThrows(IllegalArgumentException.class, () -> 
                flowableEngineService.withdrawProcess(null, "user-001", "测试撤回"));
        
        assertThrows(IllegalArgumentException.class, () -> 
                flowableEngineService.withdrawProcess("", "user-001", "测试撤回"));
    }

    @Test
    void testWithdrawProcess_InstanceNotFound() {
        // Given: 流程实例不存在
        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("non-existent-inst")
                .singleResult()).thenReturn(null);

        // When & Then: 抛出异常
        assertThrows(FlowableObjectNotFoundException.class, () -> 
                flowableEngineService.withdrawProcess("non-existent-inst", "user-001", "测试撤回"));
    }

    @Test
    void testWithdrawProcess_NoActiveTasks() {
        // Given: 流程实例存在但没有活动任务
        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(new ArrayList<>());

        // When & Then: 抛出异常
        assertThrows(IllegalStateException.class, () -> 
                flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));
    }

    @Test
    void testWithdrawProcess_NoHistoricTasks() {
        // Given: 流程实例存在但没有历史任务
        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(new ArrayList<>());

        // When & Then: 抛出异常
        assertThrows(IllegalStateException.class, () -> 
                flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));
    }

    @Test
    void testWithdrawProcess_WithEmptyOpinion() {
        // Given: 撤回意见为空
        when(mockActiveTask.getTaskDefinitionKey()).thenReturn("current-step");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("previous-step");

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(Arrays.asList(mockHistoricTask));

        when(processEngine.getRuntimeService()
                .createChangeActivityStateBuilder())
                .thenReturn(mock(org.flowable.engine.runtime.ChangeActivityStateBuilder.class));

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .taskDefinitionKey("previous-step")
                .list()).thenReturn(new ArrayList<>());

        // When: 执行撤回，意见为空
        flowableEngineService.withdrawProcess("test-inst-001", "user-001", null);

        // Then: 验证使用默认意见
        verify(runtimeService).setVariable(eq("test-inst-001"), eq("__withdraw_reason"), eq("用户撤回"));
    }

    @Test
    void testWithdrawProcess_MultipleActiveTasks() {
        // Given: 多个活动任务
        Task mockActiveTask2 = mock(Task.class);
        when(mockActiveTask2.getId()).thenReturn("active-task-002");
        when(mockActiveTask2.getProcessInstanceId()).thenReturn("test-inst-001");
        when(mockActiveTask.getTaskDefinitionKey()).thenReturn("current-step");
        when(mockActiveTask2.getTaskDefinitionKey()).thenReturn("current-step");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("previous-step");

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask, mockActiveTask2));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(Arrays.asList(mockHistoricTask));

        when(processEngine.getRuntimeService()
                .createChangeActivityStateBuilder())
                .thenReturn(mock(org.flowable.engine.runtime.ChangeActivityStateBuilder.class));

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .taskDefinitionKey("previous-step")
                .list()).thenReturn(new ArrayList<>());

        // When: 执行撤回
        flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Then: 验证删除所有活动任务
        verify(taskService).deleteTask("active-task-001", "撤回流程删除当前任务");
        verify(taskService).deleteTask("active-task-002", "撤回流程删除当前任务");
    }

    @Test
    void testWithdrawProcess_WithRestoredTasks() {
        // Given: 恢复后的任务需要设置办理人
        Task mockRestoredTask = mock(Task.class);
        when(mockRestoredTask.getId()).thenReturn("restored-task-001");
        when(mockActiveTask.getTaskDefinitionKey()).thenReturn("current-step");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("previous-step");

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(Arrays.asList(mockHistoricTask));

        when(processEngine.getRuntimeService()
                .createChangeActivityStateBuilder())
                .thenReturn(mock(org.flowable.engine.runtime.ChangeActivityStateBuilder.class));

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .taskDefinitionKey("previous-step")
                .list()).thenReturn(Arrays.asList(mockRestoredTask));

        // When: 执行撤回
        flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Then: 验证设置办理人
        verify(taskService).setAssignee("restored-task-001", "user-001");
    }

    @Test
    void testWithdrawProcess_WithNullAssignee() {
        // Given: 历史任务办理人为空
        when(mockHistoricTask.getAssignee()).thenReturn(null);
        when(mockActiveTask.getTaskDefinitionKey()).thenReturn("current-step");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("previous-step");

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(Arrays.asList(mockHistoricTask));

        when(processEngine.getRuntimeService()
                .createChangeActivityStateBuilder())
                .thenReturn(mock(org.flowable.engine.runtime.ChangeActivityStateBuilder.class));

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .taskDefinitionKey("previous-step")
                .list()).thenReturn(new ArrayList<>());

        // When: 执行撤回
        flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Then: 验证不设置办理人
        verify(taskService, never()).setAssignee(anyString(), anyString());
    }

    @Test
    void testWithdrawProcess_SameCurrentAndPreviousTask() {
        // Given: 当前任务与上一步骤相同
        when(mockActiveTask.getTaskDefinitionKey()).thenReturn("same-step");
        when(mockHistoricTask.getTaskDefinitionKey()).thenReturn("same-step");

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        when(taskService.createTaskQuery()
                .processInstanceId("test-inst-001")
                .active()
                .list()).thenReturn(Arrays.asList(mockActiveTask));

        when(processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId("test-inst-001")
                .finished()
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list()).thenReturn(Arrays.asList(mockHistoricTask));

        // When & Then: 抛出异常
        assertThrows(IllegalStateException.class, () ->
                flowableEngineService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));
    }
}