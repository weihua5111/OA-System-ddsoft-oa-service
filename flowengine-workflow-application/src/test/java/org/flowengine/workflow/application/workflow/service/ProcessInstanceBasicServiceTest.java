package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
// 20261018-chenweihua：原先导入 domain 层的同名异常类。生产代码已统一改用 application 层的
// instanceNotFound()，否则 errorCode=null 会落到 mapStatus 的 500 兜底分支
// （详见 ProcessInstanceBasicService 里改 import 那段的说明）。此处同步换成 application 层，
// 并把 INSTANCE_NOT_FOUND 的 404 语义一并断言住，防止将来又退回无码异常。
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ProcessInstanceBasicService 单元测试
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstanceBasicServiceTest {

    @Mock
    private ProcessInstanceRepository processInstanceRepository;

    @InjectMocks
    private ProcessInstanceBasicService basicService;

    private ProcessInstance testInstance;

    @BeforeEach
    void setUp() {
        testInstance = ProcessInstance.builder()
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
    void testSave_Success() {
        // Given
        when(processInstanceRepository.save(any(ProcessInstance.class))).thenReturn(testInstance);

        // When
        ProcessInstance result = basicService.save(testInstance);

        // Then
        assertNotNull(result);
        assertEquals("test-inst-001", result.getId());
        verify(processInstanceRepository, times(1)).save(testInstance);
    }

    @Test
    void testUpdate_Success() {
        // Given
        when(processInstanceRepository.update(any(ProcessInstance.class))).thenReturn(testInstance);

        // When
        ProcessInstance result = basicService.update(testInstance);

        // Then
        assertNotNull(result);
        assertEquals("test-inst-001", result.getId());
        verify(processInstanceRepository, times(1)).update(testInstance);
    }

    @Test
    void testDelete_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));
        when(processInstanceRepository.update(any(ProcessInstance.class))).thenReturn(testInstance);

        // When
        basicService.delete("test-inst-001");

        // Then
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
        verify(processInstanceRepository, times(1)).update(any(ProcessInstance.class));
    }

    @Test
    void testDelete_NotFound() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When & Then
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> basicService.delete("not-found"));
        // 20261018-chenweihua：必须是有码的 INSTANCE_NOT_FOUND，否则会退化成 500 告警
        assertEquals("INSTANCE_NOT_FOUND", ex.getErrorCode());
        verify(processInstanceRepository, times(1)).findById("not-found");
        verify(processInstanceRepository, never()).update(any(ProcessInstance.class));
    }

    @Test
    void testGetById_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));

        // When
        ProcessInstance result = basicService.getById("test-inst-001");

        // Then
        assertNotNull(result);
        assertEquals("test-inst-001", result.getId());
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
    }

    @Test
    void testGetById_NotFound() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When & Then
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> basicService.getById("not-found"));
        // 20261018-chenweihua：同上，必须是有码的 404 语义而非无码 500
        assertEquals("INSTANCE_NOT_FOUND", ex.getErrorCode());
        verify(processInstanceRepository, times(1)).findById("not-found");
    }

    @Test
    void testFoundById_Success() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));

        // When
        Optional<ProcessInstance> result = basicService.findById("test-inst-001");

        // Then
        assertTrue(result.isPresent());
        assertEquals("test-inst-001", result.get().getId());
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
    }

    @Test
    void testFoundById_NotFound() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When
        Optional<ProcessInstance> result = basicService.findById("not-found");

        // Then
        assertFalse(result.isPresent());
        verify(processInstanceRepository, times(1)).findById("not-found");
    }

    @Test
    void testExists_True() {
        // Given
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));

        // When
        boolean result = basicService.exists("test-inst-001");

        // Then
        assertTrue(result);
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
    }

    @Test
    void testExists_False() {
        // Given
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When
        boolean result = basicService.exists("not-found");

        // Then
        assertFalse(result);
        verify(processInstanceRepository, times(1)).findById("not-found");
    }
}
