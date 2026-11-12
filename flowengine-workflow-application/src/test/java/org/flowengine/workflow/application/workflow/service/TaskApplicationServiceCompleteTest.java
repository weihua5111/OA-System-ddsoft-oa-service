package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * TaskApplicationService 任务完成功能单元测试
 * <p>
 * 开发时间: 2026-09-05
 * 作者: chenweihua
 * <p>
 * 20261112-修订：TaskApplicationService 已重构为薄门面，completeTask 的业务逻辑
 * （任务校验/意见记录/待办状态更新）整体迁入 TaskExecutionService。
 * 本类改为锁定门面的委托契约：透传调用、异常不吞。
 * 原业务行为断言对应的实现已不在本类，继续 mock Mapper 只会得到假覆盖。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TaskApplicationServiceCompleteTest {

    @Mock
    private TaskSupportService taskSupportService;

    @Mock
    private TaskNextStepService taskNextStepService;

    @Mock
    private TaskSignService taskSignService;

    @Mock
    private TaskForwardService taskForwardService;

    @Mock
    private TaskExecutionService taskExecutionService;

    @Mock
    private TaskQueryService taskQueryService;

    @InjectMocks
    private TaskApplicationService taskApplicationService;

    private TaskActionDTO taskActionDTO;

    @BeforeEach
    void setUp() {
        taskActionDTO = new TaskActionDTO();
        taskActionDTO.setTaskId("task-001");
        taskActionDTO.setUserId("user-001");
        taskActionDTO.setActionType("approve");
        taskActionDTO.setOpinion("同意");
        taskActionDTO.setApprovalResult(1);
        taskActionDTO.setVariables(new HashMap<>());
    }

    @Test
    void testCompleteTask_Success() {
        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 原样委托给执行服务（事务边界在门面上）
        verify(taskExecutionService).completeTask(eq("task-001"), eq(taskActionDTO));
        verifyNoInteractions(taskQueryService, taskSignService, taskForwardService, taskNextStepService);
    }

    @Test
    void testCompleteTask_TaskNotFound() {
        // Given: 执行服务判定任务不存在
        doThrow(new WorkflowBusinessException("任务不存在"))
                .when(taskExecutionService).completeTask(eq("non-existent-task"), any(TaskActionDTO.class));

        // When & Then: 业务异常原样上抛，门面不吞
        assertThrows(WorkflowBusinessException.class, () ->
                taskApplicationService.completeTask("non-existent-task", taskActionDTO));
    }

    @Test
    void testCompleteTask_InstanceNotFound() {
        // Given: 执行服务判定流程实例不存在
        doThrow(new WorkflowBusinessException("流程实例不存在"))
                .when(taskExecutionService).completeTask(eq("task-001"), any(TaskActionDTO.class));

        // When & Then: 业务异常原样上抛
        assertThrows(WorkflowBusinessException.class, () ->
                taskApplicationService.completeTask("task-001", taskActionDTO));
    }

    @Test
    void testCompleteTask_WithVariables() {
        // Given: 带变量完成任务
        taskActionDTO.getVariables().put("var1", "value1");
        taskActionDTO.getVariables().put("var2", 123);

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: DTO 携带变量原样透传，门面不改写
        verify(taskExecutionService).completeTask(eq("task-001"), argThat(dto ->
                dto.getVariables().containsKey("var1") && dto.getVariables().containsKey("var2")));
    }

    @Test
    void testCompleteTask_OpinionRecord() {
        // Given: 意见随 DTO 透传，落库由执行服务负责
        taskActionDTO.setOpinion("测试意见");

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 意见字段未被门面丢弃
        verify(taskExecutionService).completeTask(eq("task-001"), argThat(dto ->
                "测试意见".equals(dto.getOpinion())));
    }

    @Test
    void testCompleteTask_SignUserUpdate() {
        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 待办状态更新职责在执行服务，门面只委托一次
        verify(taskExecutionService, times(1)).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void testCompleteTask_FlowableException() {
        // Given: 执行服务抛出引擎异常
        doThrow(new RuntimeException("Flowable 异常"))
                .when(taskExecutionService).completeTask(anyString(), any(TaskActionDTO.class));

        // When & Then: 异常原样上抛触发事务回滚
        assertThrows(RuntimeException.class, () ->
                taskApplicationService.completeTask("task-001", taskActionDTO));
    }

    @Test
    void testCompleteTask_NullOpinion() {
        // Given: 意见为空
        taskActionDTO.setOpinion(null);

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 空意见不影响委托
        verify(taskExecutionService).completeTask(eq("task-001"), eq(taskActionDTO));
    }

    @Test
    void testCompleteTask_NullTaskId() {
        // Given: 任务ID为空——校验职责在执行服务（门面不预校验）
        doThrow(new IllegalArgumentException("taskId 不能为空"))
                .when(taskExecutionService).completeTask(eq(null), any(TaskActionDTO.class));

        // When & Then: 校验异常来自执行服务并原样上抛
        assertThrows(IllegalArgumentException.class, () ->
                taskApplicationService.completeTask(null, taskActionDTO));
    }

    @Test
    void testCompleteTask_StatsCounter() {
        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 统计职责在执行服务内部，门面无额外副作用
        verify(taskExecutionService).completeTask(eq("task-001"), eq(taskActionDTO));
        verifyNoMoreInteractions(taskExecutionService);
    }
}