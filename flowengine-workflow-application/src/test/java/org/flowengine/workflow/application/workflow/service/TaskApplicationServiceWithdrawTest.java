package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.application.workflow.service.WorkflowStatsCounterService;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentMatchers;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TaskApplicationService 撤回功能单元测试
 * <p>
 * 开发时间: 2026-09-07
 * 作者: 陈伟华
 * <p>
 * 测试撤回流程功能的业务层逻辑，包括权限检查、并发控制等
 */
@ExtendWith(MockitoExtension.class)
class TaskApplicationServiceWithdrawTest {

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private InstInfoMapper instInfoMapper;

    @Mock
    private OpinionMapper opinionMapper;

    @Mock
    private WorkflowStatsCounterService statsCounterService;

    @Mock
    private IdempotentService idempotentService;

    @InjectMocks
    private TaskApplicationService taskApplicationService;

    private InstInfoPO testInstInfo;

    @BeforeEach
    void setUp() {
        // 创建测试流程实例信息
        testInstInfo = new InstInfoPO();
        testInstInfo.setInstId("test-inst-001");
        testInstInfo.setStarter("user-001");
        testInstInfo.setProcKey("test-process");
    }

    /**
     * 测试撤回流程成功 - 正常场景
     */
    @Test
    void testWithdrawProcess_Success() {
        // Arrange
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);
        when(opinionMapper.insert(ArgumentMatchers.<OpinionPO>any())).thenReturn(1);

        // Act
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Assert
        verify(flowableEngineService).withdrawProcess("test-inst-001", "user-001", "测试撤回");
        verify(opinionMapper).insert(ArgumentMatchers.<OpinionPO>any());
        verify(statsCounterService).onTaskReturned("user-001", "test-process");
        verify(idempotentService).releaseLock("withdraw:test-inst-001");
    }

    /**
     * 测试撤回流程 - 权限检查失败（非发起人）
     */
    @Test
    void testWithdrawProcess_PermissionDenied() {
        // Arrange
        testInstInfo.setStarter("user-002"); // 发起人是user-002
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);

        // Act & Assert
        WorkflowBusinessException exception = assertThrows(WorkflowBusinessException.class, () ->
                taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));

        assertEquals("只有流程发起人才能撤回流程", exception.getMessage());
        verify(flowableEngineService, never()).withdrawProcess(anyString(), anyString(), anyString());
        verify(idempotentService).releaseLock("withdraw:test-inst-001");
    }

    /**
     * 测试撤回流程 - 流程实例不存在
     */
    @Test
    void testWithdrawProcess_InstanceNotFound() {
        // Arrange
        when(instInfoMapper.selectByInstId("non-existent-inst")).thenReturn(null);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);

        // Act & Assert
        WorkflowBusinessException exception = assertThrows(WorkflowBusinessException.class, () ->
                taskApplicationService.withdrawProcess("non-existent-inst", "user-001", "测试撤回"));

        assertEquals("流程实例不存在: non-existent-inst", exception.getMessage());
        verify(flowableEngineService, never()).withdrawProcess(anyString(), anyString(), anyString());
        verify(idempotentService).releaseLock("withdraw:non-existent-inst");
    }

    /**
     * 测试撤回流程 - 并发撤回冲突
     */
    @Test
    void testWithdrawProcess_ConcurrentWithdraw() {
        // Arrange
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(false); // 锁获取失败

        // Act & Assert
        WorkflowBusinessException exception = assertThrows(WorkflowBusinessException.class, () ->
                taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));

        assertEquals("流程正在撤回中，请稍后重试", exception.getMessage());
        verify(flowableEngineService, never()).withdrawProcess(anyString(), anyString(), anyString());
        verify(idempotentService, never()).releaseLock(anyString());
    }

    /**
     * 测试撤回流程 - 发起人为空
     */
    @Test
    void testWithdrawProcess_NullStarter() {
        // Arrange
        testInstInfo.setStarter(null); // 发起人为空
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);

        // Act & Assert
        WorkflowBusinessException exception = assertThrows(WorkflowBusinessException.class, () ->
                taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));

        assertEquals("只有流程发起人才能撤回流程", exception.getMessage());
        verify(flowableEngineService, never()).withdrawProcess(anyString(), anyString(), anyString());
        verify(idempotentService).releaseLock("withdraw:test-inst-001");
    }

    /**
     * 测试撤回流程 - 空撤回意见
     */
    @Test
    void testWithdrawProcess_EmptyOpinion() {
        // Arrange
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);
        when(opinionMapper.insert(ArgumentMatchers.<OpinionPO>any())).thenReturn(1);

        // Act
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", null);

        // Assert
        verify(flowableEngineService).withdrawProcess("test-inst-001", "user-001", null);
        verify(opinionMapper).insert(argThat(opinion ->
                opinion.getContent().equals("撤回流程: ") &&
                opinion.getOpinionTypeStr().equals("withdraw")));
    }

    /**
     * 测试撤回流程 - 撤回意见为空字符串
     */
    @Test
    void testWithdrawProcess_BlankOpinion() {
        // Arrange
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);
        when(opinionMapper.insert(ArgumentMatchers.<OpinionPO>any())).thenReturn(1);

        // Act
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", "");

        // Assert
        verify(flowableEngineService).withdrawProcess("test-inst-001", "user-001", "");
        verify(opinionMapper).insert(argThat(opinion ->
                opinion.getContent().equals("撤回流程: ") &&
                opinion.getOpinionTypeStr().equals("withdraw")));
    }

    /**
     * 测试撤回流程 - 异常时释放锁
     */
    @Test
    void testWithdrawProcess_ExceptionReleaseLock() {
        // Arrange
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(testInstInfo);
        when(idempotentService.tryLock(anyString(), anyInt())).thenReturn(true);
        when(flowableEngineService.withdrawProcess(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("引擎异常"));

        // Act & Assert
        assertThrows(RuntimeException.class, () ->
                taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));
        
        // 验证异常时锁仍然被释放
        verify(idempotentService).releaseLock("withdraw:test-inst-001");
    }
}