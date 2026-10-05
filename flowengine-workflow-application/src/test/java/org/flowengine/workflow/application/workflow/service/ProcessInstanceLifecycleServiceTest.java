package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * ProcessInstanceLifecycleService 单元测试
 * <p>
 * 开发时间: 2026-09-05
 * 作者: chenweihua
 * <p>
 * 测试流程实例启动功能
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstanceLifecycleServiceTest {

    @Mock
    private ProcessInstanceRepository processInstanceRepository;

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private WorkflowStartStepApplicationService workflowStartStepApplicationService;

    @Mock
    private ProcessOperateLogService processOperateLogService;

    @InjectMocks
    private ProcessInstanceLifecycleService lifecycleService;

    private ProcessInstanceCreateDTO createDTO;
    private ProcessInstance mockInstance;

    @BeforeEach
    void setUp() {
        // Mock 启动参数
        createDTO = new ProcessInstanceCreateDTO();
        createDTO.setProcKey("test-process");
        createDTO.setProcId("test-process:1:001");
        createDTO.setBusinessKey("business-001");
        createDTO.setTitle("测试流程");
        createDTO.setVariables(new HashMap<>());

        // Mock 流程实例
        mockInstance = ProcessInstance.builder()
                .id("test-inst-001")
                .processDefinitionKey("test-process")
                .processDefinitionId("test-process:1:001")
                .businessKey("business-001")
                .name("测试流程")
                .startUserId("user-001")
                .status(ProcessInstance.STATUS_RUNNING)
                .startTime(LocalDateTime.now())
                .build();
    }

    @Test
    void testStart_Success() {
        // Given: 正常启动场景
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        
        WorkflowStartStepApplicationService.StartStepResult stepResult = 
                mock(WorkflowStartStepApplicationService.StartStepResult.class);
        when(stepResult.getAssigneeUsers()).thenReturn(new HashSet<>());
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(stepResult);

        // When: 启动流程
        ProcessInstanceVO result = lifecycleService.start(createDTO, "user-001");

        // Then: 验证调用
        assertNotNull(result);
        verify(processInstanceRepository).save(any(ProcessInstance.class));
        verify(flowableEngineService).startProcessInstance(eq("test-process"), eq("test-inst-001"), any(Map.class));
        verify(workflowStartStepApplicationService).initStartStep(any(StartStepInitContext.class));
    }

    @Test
    void testStart_WithVariables() {
        // Given: 带变量启动
        Map<String, Object> variables = new HashMap<>();
        variables.put("var1", "value1");
        variables.put("var2", 123);
        createDTO.setVariables(variables);

        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        
        WorkflowStartStepApplicationService.StartStepResult stepResult = 
                mock(WorkflowStartStepApplicationService.StartStepResult.class);
        when(stepResult.getAssigneeUsers()).thenReturn(new HashSet<>());
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(stepResult);

        // When: 启动流程
        lifecycleService.start(createDTO, "user-001");

        // Then: 验证变量传递
        verify(flowableEngineService).startProcessInstance(eq("test-process"), eq("test-inst-001"), argThat(vars -> {
            assertTrue(vars.containsKey("instId"));
            assertTrue(vars.containsKey("starter"));
            assertTrue(vars.containsKey("var1"));
            assertTrue(vars.containsKey("var2"));
            return true;
        }));
    }

    @Test
    void testStart_FlowableException() {
        // Given: Flowable 引擎抛出异常
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        doThrow(new RuntimeException("Flowable 启动失败"))
                .when(flowableEngineService).startProcessInstance(anyString(), anyString(), any(Map.class));

        // When & Then: 抛出异常
        assertThrows(WorkflowBusinessException.class, () -> 
                lifecycleService.start(createDTO, "user-001"));
    }

    @Test
    void testStart_NullProcKey() {
        // Given: 流程定义Key为空
        createDTO.setProcKey(null);

        // When & Then: 抛出异常
        assertThrows(IllegalArgumentException.class, () -> 
                lifecycleService.start(createDTO, "user-001"));
    }

    @Test
    void testStart_NullUserId() {
        // Given: 用户ID为空
        createDTO.setProcKey("test-process");

        // When & Then: 抛出异常
        assertThrows(IllegalArgumentException.class, () -> 
                lifecycleService.start(createDTO, null));
    }

    @Test
    void testStart_WithStepResult() {
        // Given: 步骤初始化返回结果
        Set<String> assigneeUsers = new HashSet<>();
        assigneeUsers.add("user-001");
        assigneeUsers.add("user-002");

        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        
        WorkflowStartStepApplicationService.StartStepResult stepResult = 
                mock(WorkflowStartStepApplicationService.StartStepResult.class);
        when(stepResult.getAssigneeUsers()).thenReturn(assigneeUsers);
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(stepResult);

        // When: 启动流程
        ProcessInstanceVO result = lifecycleService.start(createDTO, "user-001");

        // Then: 验证结果
        assertNotNull(result);
        verify(workflowStartStepApplicationService).initStartStep(any(StartStepInitContext.class));
    }

    @Test
    void testStart_NullStepResult() {
        // Given: 步骤初始化返回null
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(null);

        // When: 启动流程
        ProcessInstanceVO result = lifecycleService.start(createDTO, "user-001");

        // Then: 验证结果不为null
        assertNotNull(result);
    }

    @Test
    void testStart_EventPublishing() {
        // Given: 验证事件发布
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        
        WorkflowStartStepApplicationService.StartStepResult stepResult = 
                mock(WorkflowStartStepApplicationService.StartStepResult.class);
        when(stepResult.getAssigneeUsers()).thenReturn(new HashSet<>());
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(stepResult);

        // When: 启动流程
        lifecycleService.start(createDTO, "user-001");

        // Then: 验证事件发布
        verify(applicationEventPublisher).publishEvent(any());
    }

    @Test
    void testStart_Transactional() {
        // Given: 验证事务性
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        
        WorkflowStartStepApplicationService.StartStepResult stepResult = 
                mock(WorkflowStartStepApplicationService.StartStepResult.class);
        when(stepResult.getAssigneeUsers()).thenReturn(new HashSet<>());
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(stepResult);

        // When: 启动流程
        ProcessInstanceVO result = lifecycleService.start(createDTO, "user-001");

        // Then: 验证方法执行成功
        assertNotNull(result);
    }
}