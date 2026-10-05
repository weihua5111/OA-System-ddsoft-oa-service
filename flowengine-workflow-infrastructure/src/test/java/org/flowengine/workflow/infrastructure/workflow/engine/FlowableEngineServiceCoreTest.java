package org.flowengine.workflow.infrastructure.workflow.engine;

import org.flowable.common.engine.api.FlowableObjectNotFoundException;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.IdentityService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * FlowableEngineService 核心功能单元测试
 * <p>
 * 开发时间: 2026-09-05
 * 作者: chenweihua
 * <p>
 * 测试Flowable引擎服务的核心功能，包括流程启动、任务操作等
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FlowableEngineServiceCoreTest {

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
    private Task mockTask;

    @BeforeEach
    void setUp() {
        // Mock 流程实例
        mockProcessInstance = mock(ProcessInstance.class);
        when(mockProcessInstance.getId()).thenReturn("test-inst-001");
        when(mockProcessInstance.getProcessDefinitionId()).thenReturn("test-process:1:001");

        // Mock 任务
        mockTask = mock(Task.class);
        when(mockTask.getId()).thenReturn("task-001");
        when(mockTask.getProcessInstanceId()).thenReturn("test-inst-001");
        when(mockTask.getTaskDefinitionKey()).thenReturn("step-001");
        when(mockTask.getAssignee()).thenReturn("user-001");
    }

    @Test
    void testStartProcessInstance_Success() {
        // Given: 正常启动流程
        when(runtimeService.startProcessInstanceByKey(anyString(), anyString(), any(Map.class)))
                .thenReturn(mockProcessInstance);

        Map<String, Object> variables = new HashMap<>();
        variables.put("var1", "value1");

        // When: 启动流程
        ProcessInstance result = flowableEngineService.startProcessInstance("test-process", "business-001", variables);

        // Then: 验证调用
        assertNotNull(result);
        verify(runtimeService).startProcessInstanceByKey("test-process", "business-001", variables);
    }

    @Test
    void testCompleteTask_Success() {
        // Given: 正常完成任务
        when(taskService.createTaskQuery().taskId("task-001").singleResult()).thenReturn(mockTask);

        Map<String, Object> variables = new HashMap<>();
        variables.put("approvalResult", "approve");

        // When: 完成任务
        flowableEngineService.completeTask("task-001", variables);

        // Then: 验证调用
        verify(taskService).complete("task-001", variables);
    }

    @Test
    void testClaimTask_Success() {
        // Given: 正常签收任务
        when(taskService.createTaskQuery().taskId("task-001").singleResult()).thenReturn(mockTask);

        // When: 签收任务
        flowableEngineService.claimTask("task-001", "user-001");

        // Then: 验证调用
        verify(taskService).claim("task-001", "user-001");
    }

    @Test
    void testDelegateTask_Success() {
        // Given: 正常委托任务
        when(taskService.createTaskQuery().taskId("task-001").singleResult()).thenReturn(mockTask);

        // When: 委托任务
        flowableEngineService.delegateTask("task-001", "target-user-001");

        // Then: 验证调用
        verify(taskService).delegateTask("task-001", "target-user-001");
    }

    @Test
    void testAddCandidateUser_Success() {
        // Given: 正常添加候选用户
        when(taskService.createTaskQuery().taskId("task-001").singleResult()).thenReturn(mockTask);

        // When: 添加候选用户
        flowableEngineService.addCandidateUser("task-001", "candidate-user-001");

        // Then: 验证调用
        verify(taskService).addCandidateUser("task-001", "candidate-user-001");
    }

    @Test
    void testDeleteProcessInstance_Success() {
        // Given: 正常删除流程实例
        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("test-inst-001")
                .singleResult()).thenReturn(mockProcessInstance);

        // When: 删除流程实例
        flowableEngineService.deleteProcessInstance("test-inst-001", "测试删除");

        // Then: 验证调用
        verify(runtimeService).deleteProcessInstance("test-inst-001", "测试删除");
    }

    @Test
    void testDeleteProcessInstance_InstanceNotFound() {
        // Given: 流程实例不存在
        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("non-existent-inst")
                .singleResult()).thenReturn(null);

        // When & Then: 抛出异常
        assertThrows(FlowableObjectNotFoundException.class, () -> 
                flowableEngineService.deleteProcessInstance("non-existent-inst", "测试删除"));
    }

    @Test
    void testGetTaskById_Success() {
        // Given: 正常获取任务
        when(taskService.createTaskQuery().taskId("task-001").singleResult()).thenReturn(mockTask);

        // When: 获取任务
        Task result = flowableEngineService.getTaskById("task-001");

        // Then: 验证结果
        assertNotNull(result);
        assertEquals("task-001", result.getId());
    }

    @Test
    void testGetTaskById_NotFound() {
        // Given: 任务不存在
        when(taskService.createTaskQuery().taskId("non-existent-task").singleResult()).thenReturn(null);

        // When: 获取任务
        Task result = flowableEngineService.getTaskById("non-existent-task");

        // Then: 验证结果为null
        assertNull(result);
    }

    @Test
    void testSetVariable_Success() {
        // Given: 正常设置变量
        when(runtimeService.createExecutionQuery()
                .executionId("exec-001")
                .singleResult()).thenReturn(mock(org.flowable.engine.runtime.Execution.class));

        // When: 设置变量
        boolean result = flowableEngineService.setVariable("exec-001", "var1", "value1");

        // Then: 验证结果
        assertTrue(result);
        verify(runtimeService).setVariable("exec-001", "var1", "value1");
    }

    @Test
    void testSetVariable_False() {
        // Given: execution不存在
        when(runtimeService.createExecutionQuery()
                .executionId("non-existent-exec")
                .singleResult()).thenReturn(null);

        when(runtimeService.createProcessInstanceQuery()
                .processInstanceId("non-existent-exec")
                .singleResult()).thenReturn(null);

        // When: 设置变量
        boolean result = flowableEngineService.setVariable("non-existent-exec", "var1", "value1");

        // Then: 验证结果为false
        assertFalse(result);
    }

    @Test
    void testSuspendProcessDefinition_Success() {
        // Given: 正常挂起流程定义
        // When: 挂起流程定义
        flowableEngineService.suspendProcessDefinition("test-process");

        // Then: 验证调用
        verify(repositoryService).suspendProcessDefinitionByKey("test-process");
    }

    @Test
    void testActivateProcessDefinition_Success() {
        // Given: 正常激活流程定义
        // When: 激活流程定义
        flowableEngineService.activateProcessDefinition("test-process");

        // Then: 验证调用
        verify(repositoryService).activateProcessDefinitionByKey("test-process");
    }
}