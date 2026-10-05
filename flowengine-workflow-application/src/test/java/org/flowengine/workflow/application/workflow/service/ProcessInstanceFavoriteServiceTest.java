package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ProcessInstanceFavoriteService 单元测试
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstanceFavoriteServiceTest {

    @Mock
    private InstFavoriteRepository instFavoriteRepository;

    @Mock
    private ProcessInstanceRepository processInstanceRepository;

    @Mock
    private ProcessOperateLogService processOperateLogService;

    @InjectMocks
    private ProcessInstanceFavoriteService favoriteService;

    private ProcessInstance testInstance;

    @BeforeEach
    void setUp() {
        testInstance = ProcessInstance.builder()
                .id("test-inst-001")
                .processDefinitionKey("test-process")
                .name("测试流程")
                .startUserId("user-001")
                .status(ProcessInstance.STATUS_RUNNING)
                .startTime(LocalDateTime.now())
                .build();
    }

    @Test
    void testFavorite_Success() {
        // Given
        when(instFavoriteRepository.existsByUserAndInst("user-001", "test-inst-001")).thenReturn(false);
        when(processInstanceRepository.findById("test-inst-001")).thenReturn(Optional.of(testInstance));
        when(instFavoriteRepository.save(any(InstFavorite.class))).thenReturn(InstFavorite.builder().id(1L).userId("user-001").instId("test-inst-001").createTime(LocalDateTime.now()).build());

        // When
        favoriteService.favorite("test-inst-001");

        // Then
        verify(instFavoriteRepository, times(1)).existsByUserAndInst("user-001", "test-inst-001");
        verify(processInstanceRepository, times(1)).findById("test-inst-001");
        verify(instFavoriteRepository, times(1)).save(any(InstFavorite.class));
    }

    @Test
    void testFavorite_AlreadyFavorited() {
        // Given
        when(instFavoriteRepository.existsByUserAndInst("user-001", "test-inst-001")).thenReturn(true);

        // When
        favoriteService.favorite("test-inst-001");

        // Then
        verify(instFavoriteRepository, times(1)).existsByUserAndInst("user-001", "test-inst-001");
        verify(processInstanceRepository, never()).findById(anyString());
        verify(instFavoriteRepository, never()).save(any(InstFavorite.class));
    }

    @Test
    void testFavorite_InstanceNotFound() {
        // Given
        when(instFavoriteRepository.existsByUserAndInst("user-001", "not-found")).thenReturn(false);
        when(processInstanceRepository.findById("not-found")).thenReturn(Optional.empty());

        // When & Then
        assertThrows(WorkflowBusinessException.class, () -> favoriteService.favorite("not-found"));
        verify(instFavoriteRepository, times(1)).existsByUserAndInst("user-001", "not-found");
        verify(processInstanceRepository, times(1)).findById("not-found");
        verify(instFavoriteRepository, never()).save(any(InstFavorite.class));
    }

    @Test
    void testCancelFavorite_Success() {
        // Given
        doNothing().when(instFavoriteRepository).delete("user-001", "test-inst-001");

        // When
        favoriteService.cancelFavorite("test-inst-001");

        // Then
        verify(instFavoriteRepository, times(1)).delete("user-001", "test-inst-001");
    }

    @Test
    void testIsFavorited_True() {
        // Given
        when(instFavoriteRepository.existsByUserAndInst("user-001", "test-inst-001")).thenReturn(true);

        // When
        boolean result = favoriteService.isFavorited("test-inst-001");

        // Then
        assertTrue(result);
        verify(instFavoriteRepository, times(1)).existsByUserAndInst("user-001", "test-inst-001");
    }

    @Test
    void testIsFavorited_False() {
        // Given
        when(instFavoriteRepository.existsByUserAndInst("user-001", "test-inst-001")).thenReturn(false);

        // When
        boolean result = favoriteService.isFavorited("test-inst-001");

        // Then
        assertFalse(result);
        verify(instFavoriteRepository, times(1)).existsByUserAndInst("user-001", "test-inst-001");
    }
}
