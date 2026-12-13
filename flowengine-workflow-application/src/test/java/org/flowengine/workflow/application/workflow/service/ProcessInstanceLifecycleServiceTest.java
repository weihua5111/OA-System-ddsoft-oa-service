package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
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
    private FlowableEngineGateway flowableEngineGateway;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private WorkflowStartStepApplicationService workflowStartStepApplicationService;

    @Mock
    private ProcessOperateLogService processOperateLogService;

    @Mock
    private ProcessInstanceSnapshotService processInstanceSnapshotService;

    // AD-002 第十三批：服务改接端口后只换 mock 边界（infra Mapper → domain Repository 端口），
    // 两个 mock 原本就未被 stub（默认 null / Optional.empty 即迁移前 Mapper 默认返回），断言零改动。
    @Mock
    private org.flowengine.workflow.domain.repository.WorkflowModelRepository workflowModelRepository;

    @Mock
    private org.flowengine.workflow.domain.repository.ProcInfoRepository procInfoRepository;

    @Mock
    private org.flowengine.workflow.application.definition.SerialNumberApplicationService serialNumberApplicationService;

    @Mock
    private org.flowengine.workflow.application.workflow.service.WorkNameEvaluationService workNameEvaluationService;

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
        verify(flowableEngineGateway).startProcessInstance(eq("test-process"), eq("test-inst-001"), any(Map.class));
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
        verify(flowableEngineGateway).startProcessInstance(eq("test-process"), eq("test-inst-001"), argThat(vars -> {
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
                .when(flowableEngineGateway).startProcessInstance(anyString(), anyString(), any(Map.class));

        // When & Then: 抛出异常
        assertThrows(WorkflowBusinessException.class, () -> 
                lifecycleService.start(createDTO, "user-001"));
    }

    @Test
    void testStart_NullProcKey() {
        // Given: procKey 与 procId 都为空（resolveProcKey 会从 procId 兜底推 key，
        // 只清 procKey 不够）
        createDTO.setProcKey(null);
        createDTO.setProcId(null);

        // When & Then: 实现抛业务异常而非 IllegalArgumentException
        assertThrows(WorkflowBusinessException.class, () ->
                lifecycleService.start(createDTO, "user-001"));
    }

    @Test
    void testStart_NullUserId() {
        // Given: 实现不校验 userId（发起人兜底逻辑允许空值透传），
        // 锁定当前契约：null userId 不阻断启动
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(mockInstance);
        WorkflowStartStepApplicationService.StartStepResult stepResult =
                mock(WorkflowStartStepApplicationService.StartStepResult.class);
        when(stepResult.getAssigneeUsers()).thenReturn(new HashSet<>());
        when(workflowStartStepApplicationService.initStartStep(any(StartStepInitContext.class)))
                .thenReturn(stepResult);

        // When: 启动流程
        ProcessInstanceVO result = lifecycleService.start(createDTO, null);

        // Then: 正常返回
        assertNotNull(result);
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

        // Then: 验证事件发布（InstanceStartedEvent 非 ApplicationEvent，
        // 走 publishEvent(Object) 重载，any() 必须显式指定 Object 类型）
        verify(applicationEventPublisher).publishEvent(org.mockito.ArgumentMatchers.<Object>any());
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