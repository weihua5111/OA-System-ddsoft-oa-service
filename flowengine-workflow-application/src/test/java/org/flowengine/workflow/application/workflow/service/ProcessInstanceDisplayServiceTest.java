package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * ProcessInstanceDisplayService 单元测试
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstanceDisplayServiceTest {

    @Mock
    private ProcessInstanceRepository processInstanceRepository;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @Mock
    private InstStepQueryRepository instStepQueryRepository;

    @Mock
    private ProcessOperateLogService processOperateLogService;

    @InjectMocks
    private ProcessInstanceDisplayService displayService;

    private ProcessInstance testInstance;

    @BeforeEach
    void setUp() {
        testInstance = ProcessInstance.builder()
                .id("test-inst-001")
                .processDefinitionKey("test-process")
                .name("测试流程")
                .startUserId("user-001")
                // 仓储回转的领域对象 status 是数字串（2=执行中，与 InstInfoPO 一致），
                // 不是领域语义常量 "RUNNING"——转换器按 Integer.parseInt 解析
                .status("2")
                .startTime(LocalDateTime.now())
                .urgency("general")
                .build();
    }

    @Test
    void testGetTimeline_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));
        when(instStepQueryRepository.findByInstId("test-inst-001")).thenReturn(List.of());

        // When
        List<Map<String, Object>> result = displayService.getTimeline("test-inst-001");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size()); // 至少包含开始节点
        assertEquals("start", result.get(0).get("type"));
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
        verify(instStepQueryRepository, times(1)).findByInstId("test-inst-001");
    }

    @Test
    void testGetTimeline_InstanceNotFound() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When
        List<Map<String, Object>> result = displayService.getTimeline("not-found");

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(processInstanceRepository, times(1)).findById("not-found");
        verify(instStepQueryRepository, never()).findByInstId(anyString());
    }

    @Test
    void testGetTimeline_EmptyInstId() {
        // When
        List<Map<String, Object>> result = displayService.getTimeline("");

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(processInstanceRepository, never()).findById(anyString());
    }

    @Test
    void testGetTrace_Success() {
        // Given
        when(flowableEngineGateway.getProcessTraceSvg("test-inst-001")).thenReturn("<svg>test</svg>");

        // When
        String result = displayService.getTrace("test-inst-001");

        // Then
        assertEquals("<svg>test</svg>", result);
        verify(flowableEngineGateway, times(1)).getProcessTraceSvg("test-inst-001");
    }

    @Test
    void testGetTrace_Exception() {
        // Given
        when(flowableEngineGateway.getProcessTraceSvg("test-inst-001")).thenThrow(new RuntimeException("Engine error"));

        // When
        String result = displayService.getTrace("test-inst-001");

        // Then
        assertEquals("", result);
        verify(flowableEngineGateway, times(1)).getProcessTraceSvg("test-inst-001");
    }

    @Test
    void testGetTrace_EmptyInstId() {
        // When
        String result = displayService.getTrace("");

        // Then
        assertEquals("", result);
        verify(flowableEngineGateway, never()).getProcessTraceSvg(anyString());
    }

    @Test
    void testGetUrgency_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));

        // When
        String result = displayService.getUrgency("test-inst-001");

        // Then
        assertEquals("general", result);
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
    }

    @Test
    void testGetUrgency_InstanceNotFound() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When & Then
        assertThrows(WorkflowBusinessException.class, () -> displayService.getUrgency("not-found"));
        verify(processInstanceRepository, times(1)).findById("not-found");
    }

    @Test
    void testGetUrgency_NullUrgency() {
        // Given
        testInstance.setUrgency(null);
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));

        // When
        String result = displayService.getUrgency("test-inst-001");

        // Then
        assertEquals("通用", result);
    }

    @Test
    void testUpdateUrgency_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));
        when(processInstanceRepository.update(any(ProcessInstance.class))).thenReturn(testInstance);

        // When
        displayService.updateUrgency("test-inst-001", "urgent");

        // Then
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
        verify(processInstanceRepository, times(1)).update(any(ProcessInstance.class));
    }

    @Test
    void testUpdateWorkName_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));
        when(processInstanceRepository.update(any(ProcessInstance.class))).thenReturn(testInstance);

        // When
        displayService.updateWorkName("test-inst-001", "新工作名称");

        // Then
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
        verify(processInstanceRepository, times(1)).update(any(ProcessInstance.class));
    }

    @Test
    void testGetTitle_WithInstId() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));

        // When
        String result = displayService.getTitle("step-001", "proc-001", "test-inst-001");

        // Then
        assertEquals("测试流程", result);
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
    }

    @Test
    void testGetTitle_WithoutInstId() {
        // When
        String result = displayService.getTitle("step-001", "proc-001", null);

        // Then
        assertEquals("流程标题", result);
        verify(processInstanceRepository, never()).findById(anyString());
    }

    @Test
    void testGetRelatedInstList_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));
        when(processInstanceRepository.findByStarterAndProcKey("user-001", "test-process", 20))
                .thenReturn(List.of(testInstance));

        // When
        var result = displayService.getRelatedInstList("test-inst-001");

        // Then
        assertNotNull(result);
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
        verify(processInstanceRepository, times(1)).findByStarterAndProcKey("user-001", "test-process", 20);
    }

    @Test
    void testGetRelatedInstList_InstanceNotFound() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When
        var result = displayService.getRelatedInstList("not-found");

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(processInstanceRepository, times(1)).findById("not-found");
        verify(processInstanceRepository, never()).findByStarterAndProcKey(anyString(), anyString(), anyInt());
    }
}
