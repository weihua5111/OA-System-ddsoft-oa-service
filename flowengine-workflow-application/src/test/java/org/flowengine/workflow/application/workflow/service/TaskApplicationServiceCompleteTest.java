package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.StatsCounterService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * TaskApplicationService 任务完成功能单元测试
 * <p>
 * 开发时间: 2025-01-21
 * 作者: chenweihua
 * <p>
 * 测试任务完成功能的应用层逻辑
 */
@ExtendWith(MockitoExtension.class)
class TaskApplicationServiceCompleteTest {

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private InstInfoMapper instInfoMapper;

    @Mock
    private InstStepMapper instStepMapper;

    @Mock
    private StepSignUserMapper stepSignUserMapper;

    @Mock
    private OpinionMapper opinionMapper;

    @Mock
    private StatsCounterService statsCounterService;

    @InjectMocks
    private TaskApplicationService taskApplicationService;

    private TaskActionDTO taskActionDTO;
    private Task mockTask;
    private InstInfoPO mockInstInfo;
    private StepSignUserPO mockSignUser;

    @BeforeEach
    void setUp() {
        // Mock 任务操作参数
        taskActionDTO = new TaskActionDTO();
        taskActionDTO.setTaskId("task-001");
        taskActionDTO.setUserId("user-001");
        taskActionDTO.setActionType("approve");
        taskActionDTO.setOpinion("同意");
        taskActionDTO.setApprovalResult(1);
        taskActionDTO.setVariables(new HashMap<>());

        // Mock Flowable 任务
        mockTask = mock(Task.class);
        when(mockTask.getId()).thenReturn("task-001");
        when(mockTask.getProcessInstanceId()).thenReturn("inst-001");
        when(mockTask.getTaskDefinitionKey()).thenReturn("step-001");
        when(mockTask.getAssignee()).thenReturn("user-001");

        // Mock 流程实例信息
        mockInstInfo = new InstInfoPO();
        mockInstInfo.setInstId("inst-001");
        mockInstInfo.setProcessName("测试流程");
        mockInstInfo.setStarter("user-001");
        mockInstInfo.setProcKey("test-process");
        mockInstInfo.setStatus(2);
        mockInstInfo.setCreateTime(LocalDateTime.now());

        // Mock 签字用户
        mockSignUser = new StepSignUserPO();
        mockSignUser.setId(1L);
        mockSignUser.setStepSignUserId("sign-user-001");
        mockSignUser.setInstId("inst-001");
        mockSignUser.setStepId("step-001");
        mockSignUser.setUserId("user-001");
        mockSignUser.setDealStatus(0);
        mockSignUser.setTaskId("task-001");
    }

    @Test
    void testCompleteTask_Success() {
        // Given: 正常完成任务场景
        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        when(instStepMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(new InstStepPO());

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 验证调用
        verify(flowableEngineService).completeTask(eq("task-001"), any(Map.class));
        verify(stepSignUserMapper).updateDealStatus(eq("task-001"), eq("user-001"), eq(1));
        verify(opinionMapper).insert(any(OpinionPO.class));
    }

    @Test
    void testCompleteTask_TaskNotFound() {
        // Given: 任务不存在
        when(flowableEngineService.getTaskById("non-existent-task")).thenReturn(null);

        // When & Then: 抛出异常
        assertThrows(WorkflowBusinessException.class, () -> 
                taskApplicationService.completeTask("non-existent-task", taskActionDTO));
    }

    @Test
    void testCompleteTask_InstanceNotFound() {
        // Given: 流程实例不存在
        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(null);

        // When & Then: 抛出异常
        assertThrows(WorkflowBusinessException.class, () -> 
                taskApplicationService.completeTask("task-001", taskActionDTO));
    }

    @Test
    void testCompleteTask_WithVariables() {
        // Given: 带变量完成任务
        Map<String, Object> variables = new HashMap<>();
        variables.put("var1", "value1");
        variables.put("var2", 123);
        taskActionDTO.setVariables(variables);

        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        when(instStepMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(new InstStepPO());

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 验证变量传递
        verify(flowableEngineService).completeTask(eq("task-001"), argThat(vars -> {
            assertTrue(vars.containsKey("var1"));
            assertTrue(vars.containsKey("var2"));
            return true;
        }));
    }

    @Test
    void testCompleteTask_OpinionRecord() {
        // Given: 验证意见记录
        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        when(instStepMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(new InstStepPO());

        // When: 完成任务
        taskActionDTO.setOpinion("测试意见");
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 验证意见记录参数
        verify(opinionMapper).insert(argThat(opinion -> {
            assertEquals("inst-001", opinion.getInstId());
            assertEquals("user-001", opinion.getUserId());
            assertEquals("测试意见", opinion.getContent());
            assertNotNull(opinion.getCreateTime());
            return true;
        }));
    }

    @Test
    void testCompleteTask_SignUserUpdate() {
        // Given: 验证签字用户状态更新
        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        when(instStepMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(new InstStepPO());

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 验证签字用户状态更新
        verify(stepSignUserMapper).updateDealStatus("task-001", "user-001", 1);
    }

    @Test
    void testCompleteTask_FlowableException() {
        // Given: Flowable 引擎抛出异常
        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        doThrow(new RuntimeException("Flowable 异常"))
                .when(flowableEngineService).completeTask(anyString(), any(Map.class));

        // When & Then: 抛出异常
        assertThrows(RuntimeException.class, () -> 
                taskApplicationService.completeTask("task-001", taskActionDTO));
    }

    @Test
    void testCompleteTask_NullOpinion() {
        // Given: 意见为空
        taskActionDTO.setOpinion(null);

        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        when(instStepMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(new InstStepPO());

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 验证调用成功
        verify(flowableEngineService).completeTask(eq("task-001"), any(Map.class));
    }

    @Test
    void testCompleteTask_NullTaskId() {
        // Given: 任务ID为空
        taskActionDTO.setTaskId(null);

        // When & Then: 抛出异常
        assertThrows(IllegalArgumentException.class, () -> 
                taskApplicationService.completeTask(null, taskActionDTO));
    }

    @Test
    void testCompleteTask_StatsCounter() {
        // Given: 验证统计计数器
        when(flowableEngineService.getTaskById("task-001")).thenReturn(mockTask);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(mockInstInfo);
        when(stepSignUserMapper.selectByTaskId("task-001")).thenReturn(mockSignUser);
        when(instStepMapper.selectByInstIdAndStepId("inst-001", "step-001")).thenReturn(new InstStepPO());

        // When: 完成任务
        taskApplicationService.completeTask("task-001", taskActionDTO);

        // Then: 验证统计计数器调用
        verify(statsCounterService).onTaskCompleted("user-001", "test-process");
    }
}