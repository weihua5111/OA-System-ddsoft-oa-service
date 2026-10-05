package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.SaveDraftCallbackDTO;
import org.flowengine.workflow.application.workflow.dto.SaveDraftResultVO;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * ProcessInstanceDraftService 单元测试
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstanceDraftServiceTest {

    @Mock
    private ProcessInstanceRepository processInstanceRepository;

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private InstInfoMapper instInfoMapper;

    @Mock
    private ProcessOperateLogService processOperateLogService;

    @Mock
    private org.flowengine.workflow.application.definition.SerialNumberApplicationService serialNumberApplicationService;

    @InjectMocks
    private ProcessInstanceDraftService draftService;

    private SaveDraftCallbackDTO testDraftDTO;
    private ProcessInstance testInstance;

    @BeforeEach
    void setUp() {
        testDraftDTO = new SaveDraftCallbackDTO();
        testDraftDTO.setInstId("test-inst-001");
        testDraftDTO.setUserId("user-001");
        testDraftDTO.setUserName("测试用户");
        testDraftDTO.setProcKey("test-process");
        testDraftDTO.setTitle("测试草稿");
        testDraftDTO.setDraftData("{\"field1\":\"value1\"}");
        testDraftDTO.setAutoSave(false);

        testInstance = ProcessInstance.builder()
                .id("test-inst-001")
                .processDefinitionKey("test-process")
                .name("测试流程")
                .startUserId("user-001")
                .status(ProcessInstance.STATUS_RUNNING)
                .build();
    }

    @Test
    void testSaveDraftCallback_WithExistingInstId() {
        // Given
        InstInfoPO instInfoPO = new InstInfoPO();
        instInfoPO.setInstId("test-inst-001");
        instInfoPO.setName("测试草稿");
        
        when(instInfoMapper.selectByInstId("test-inst-001")).thenReturn(instInfoPO);
        when(flowableEngineService.setVariable(anyString(), anyString(), any())).thenReturn(true);

        // When
        SaveDraftResultVO result = draftService.saveDraftCallback(testDraftDTO);

        // Then
        assertNotNull(result);
        assertEquals("test-inst-001", result.getInstId());
        assertTrue(result.getSuccess());
        verify(instInfoMapper, times(1)).selectByInstId("test-inst-001");
    }

    @Test
    void testSaveDraftCallback_WithNewInstId() {
        // Given
        testDraftDTO.setInstId(null);
        
        when(processInstanceRepository.findByProcKey("test-process")).thenReturn(Optional.of(testInstance));
        when(flowableEngineService.generateInstId()).thenReturn("new-inst-001");
        when(serialNumberApplicationService.generateSerialNumber(anyString(), anyString())).thenReturn("SN-001");
        when(instInfoMapper.insert(any(InstInfoPO.class))).thenReturn(1);
        when(flowableEngineService.setVariable(anyString(), anyString(), any())).thenReturn(true);

        // When
        SaveDraftResultVO result = draftService.saveDraftCallback(testDraftDTO);

        // Then
        assertNotNull(result);
        assertEquals("new-inst-001", result.getInstId());
        assertTrue(result.getSuccess());
        verify(processInstanceRepository, times(1)).findByProcKey("test-process");
        verify(instInfoMapper, times(1)).insert(any(InstInfoPO.class));
    }

    @Test
    void testSaveDraftCallback_ProcessNotFound() {
        // Given
        testDraftDTO.setInstId(null);
        when(processInstanceRepository.findByProcKey("test-process")).thenReturn(Optional.empty());

        // When & Then
        assertThrows(WorkflowBusinessException.class, () -> draftService.saveDraftCallback(testDraftDTO));
        verify(processInstanceRepository, times(1)).findByProcKey("test-process");
    }

    @Test
    void testGetDraftData_Success() {
        // Given
        Map<String, Object> variables = new HashMap<>();
        variables.put("draft_field1", "value1");
        variables.put("draft_field2", "value2");
        variables.put("other_field", "other_value");
        
        when(flowableEngineService.getVariables("test-inst-001")).thenReturn(variables);

        // When
        Map<String, Object> result = draftService.getDraftData("test-inst-001");

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("value1", result.get("field1"));
        assertEquals("value2", result.get("field2"));
        assertFalse(result.containsKey("other_field"));
        verify(flowableEngineService, times(1)).getVariables("test-inst-001");
    }

    @Test
    void testGetDraftData_EmptyVariables() {
        // Given
        when(flowableEngineService.getVariables("test-inst-001")).thenReturn(new HashMap<>());

        // When
        Map<String, Object> result = draftService.getDraftData("test-inst-001");

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(flowableEngineService, times(1)).getVariables("test-inst-001");
    }

    @Test
    void testGetDraftData_Exception() {
        // Given
        when(flowableEngineService.getVariables("test-inst-001")).thenThrow(new RuntimeException("DB error"));

        // When
        Map<String, Object> result = draftService.getDraftData("test-inst-001");

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(flowableEngineService, times(1)).getVariables("test-inst-001");
    }

}
