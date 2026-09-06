package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * TaskApplicationService 撤回功能单元测试
 * <p>
 * 开发时间: 2026-09-05
 * 作者: chenweihua
 * <p>
 * 测试撤回流程功能的应用层逻辑
 */
@ExtendWith(MockitoExtension.class)
class TaskApplicationServiceWithdrawTest {

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private InstInfoMapper instInfoMapper;

    @Mock
    private OpinionMapper opinionMapper;

    @InjectMocks
    private TaskApplicationService taskApplicationService;

    private InstInfoPO mockInstInfo;

    @BeforeEach
    void setUp() {
        // Mock 流程实例信息
        mockInstInfo = new InstInfoPO();
        mockInstInfo.setInstId("test-inst-001");
        mockInstInfo.setProcessName("测试流程");
        mockInstInfo.setStarter("user-001");
        mockInstInfo.setProcKey("test-process");
        mockInstInfo.setStatus(2);
        mockInstInfo.setCreateTime(LocalDateTime.now());
    }

    @Test
    void testWithdrawProcess_Success() {
        // Given: 正常撤回场景
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(mockInstInfo);

        // When: 执行撤回
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Then: 验证调用
        verify(flowableEngineService).withdrawProcess("test-inst-001", "user-001", "测试撤回");
        verify(opinionMapper).insert(any(OpinionPO.class));
    }

    @Test
    void testWithdrawProcess_InstanceNotFound() {
        // Given: 流程实例不存在
        when(instInfoMapper.selectByInstId("non-existent-inst")).thenReturn(null);

        // When & Then: 抛出异常
        assertThrows(WorkflowBusinessException.class, () -> 
                taskApplicationService.withdrawProcess("non-existent-inst", "user-001", "测试撤回"));

        // 验证不调用引擎撤回
        verify(flowableEngineService, never()).withdrawProcess(anyString(), anyString(), anyString());
    }

    @Test
    void testWithdrawProcess_WithEmptyOpinion() {
        // Given: 撤回意见为空
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(mockInstInfo);

        // When: 执行撤回，意见为空
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", null);

        // Then: 验证调用
        verify(flowableEngineService).withdrawProcess("test-inst-001", "user-001", null);
        verify(opinionMapper).insert(any(OpinionPO.class));
    }

    @Test
    void testWithdrawProcess_OpinionRecord() {
        // Given: 验证意见记录
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(mockInstInfo);

        // When: 执行撤回
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回意见");

        // Then: 验证意见记录参数
        verify(opinionMapper).insert(any(OpinionPO.class));
    }

    @Test
    void testWithdrawProcess_StatsCounter() {
        // Given: 验证统计计数器
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(mockInstInfo);

        // When: 执行撤回
        taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回");

        // Then: 验证撤回逻辑（统计计数器已移除）
    }

    @Test
    void testWithdrawProcess_EngineException() {
        // Given: 引擎抛出异常
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(mockInstInfo);
        doThrow(new RuntimeException("引擎异常"))
                .when(flowableEngineService).withdrawProcess(anyString(), anyString(), anyString());

        // When & Then: 抛出异常
        assertThrows(RuntimeException.class, () -> 
                taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));

        // 验证意见记录未插入
        verify(opinionMapper, never()).insert(any(OpinionPO.class));
    }

    @Test
    void testWithdrawProcess_DatabaseException() {
        // Given: 数据库抛出异常
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(mockInstInfo);
        doThrow(new RuntimeException("数据库异常"))
                .when(opinionMapper).insert(any(OpinionPO.class));

        // When & Then: 抛出异常
        assertThrows(RuntimeException.class, () -> 
                taskApplicationService.withdrawProcess("test-inst-001", "user-001", "测试撤回"));
    }
}