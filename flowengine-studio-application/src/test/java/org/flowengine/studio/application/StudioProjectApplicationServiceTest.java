package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Studio 项目应用服务单测
 * <p>
 * 只覆盖批量删除的两种边界：删到的行数对不上时必须报错、重复 id 不能被误判成删除失败。
 * 前者是「用户点了删除却什么都没发生」的来源 —— 接口返回成功、前端没有任何提示，
 * 卡片还在原地，看的人只能得出「删不掉」的结论。
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioProjectApplicationServiceTest {

    @Mock
    private StudioProjectRepository studioProjectRepository;

    @Mock
    private StudioPageApplicationService studioPageApplicationService;

    @Mock
    private StudioCanvasApplicationService studioCanvasApplicationService;

    @Mock
    private StudioFolderApplicationService studioFolderApplicationService;

    @Mock
    private StudioAccessGuard studioAccessGuard;

    @Mock
    private StudioVersionApplicationService studioVersionApplicationService;

    @Mock
    private StudioCommentApplicationService studioCommentApplicationService;

    @Mock
    private StudioAssetApplicationService studioAssetApplicationService;

    @Mock
    private StudioComponentApplicationService studioComponentApplicationService;

    @Mock
    private StudioComponentSetApplicationService studioComponentSetApplicationService;

    @Mock
    private StudioTokenCollectionApplicationService studioTokenCollectionApplicationService;

    @InjectMocks
    private StudioProjectApplicationService service;

    @Test
    void deleteRemovesProjectAndCascadesChildren() {
        when(studioProjectRepository.deleteByIds(anyList())).thenReturn(1);

        service.deleteByIds(List.of(55L));

        verify(studioProjectRepository).deleteByIds(List.of(55L));
        verify(studioAccessGuard).assertProjectAccessible(55L);
        verify(studioPageApplicationService).deleteByProjectId(55L);
        verify(studioCanvasApplicationService).deleteByProjectId(55L);
    }

    @Test
    void deleteFailsWhenProjectMissingAndSkipsCascade() {
        // 项目已被别人删掉（或 id 拼错）：影响行数 0
        when(studioProjectRepository.deleteByIds(anyList())).thenReturn(0);

        assertThrows(ServiceException.class, () -> service.deleteByIds(List.of(55L)));

        // 关键：既然项目本身没删到，子表一行都不许动，避免留下「父在子亡」
        verifyNoInteractions(studioPageApplicationService);
        verifyNoInteractions(studioCanvasApplicationService);
    }

    @Test
    void deleteTreatsRepeatedIdsAsOne() {
        // 同一 id 传两遍只对应 1 行受影响，不能因此被判成删除失败
        when(studioProjectRepository.deleteByIds(anyList())).thenReturn(1);

        service.deleteByIds(List.of(55L, 55L));

        verify(studioProjectRepository).deleteByIds(List.of(55L));
        verify(studioPageApplicationService).deleteByProjectId(55L);
        verify(studioPageApplicationService, never()).deleteByProjectId(56L);
    }

    @Test
    void deleteRejectsEmptyIds() {
        assertThrows(ServiceException.class, () -> service.deleteByIds(List.of()));
        verifyNoInteractions(studioProjectRepository);
    }
}
