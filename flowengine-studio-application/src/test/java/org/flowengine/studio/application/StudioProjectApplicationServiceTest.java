package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.repository.StudioProjectPreferenceRepository;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioViewSessionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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

    @Mock
    private StudioCollabApplicationService studioCollabApplicationService;

    @Mock
    private StudioViewSessionRepository studioViewSessionRepository;

    @Mock
    private StudioProjectPreferenceRepository studioProjectPreferenceRepository;

    @InjectMocks
    private StudioProjectApplicationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void mockLogin() {
        // 列表查询要问「是不是管理员」来决定是否按创建人过滤；走管理员分支省掉用户上下文
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::isAdmin).thenReturn(true);
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
    }

    @Test
    void selectPageFillsPageCountInOneBatchQuery() {
        StudioProject first = new StudioProject().setId(55L);
        StudioProject second = new StudioProject().setId(66L);
        Page<StudioProject> page = new Page<>(1, 24);
        page.setRecords(List.of(first, second));
        when(studioProjectRepository.selectPage(any(), any(), any(), any(), any())).thenReturn(page);
        // 66 号项目一个页面都没有，GROUP BY 结果里就不会有它
        when(studioProjectRepository.countPagesByProjectIds(any())).thenReturn(Map.of(55L, 3L));

        IPage<StudioProject> result = service.selectPage(1, 24, null, null, null);

        assertEquals(3L, result.getRecords().get(0).getPageCount());
        assertEquals(0L, result.getRecords().get(1).getPageCount());
        // 关键：整页只查一次，不回到「每行一次 count」
        verify(studioProjectRepository, times(1)).countPagesByProjectIds(any());
    }

    @Test
    void selectPageSkipsCountQueryWhenEmpty() {
        Page<StudioProject> page = new Page<>(1, 24);
        page.setRecords(List.of());
        when(studioProjectRepository.selectPage(any(), any(), any(), any(), any())).thenReturn(page);

        IPage<StudioProject> result = service.selectPage(1, 24, null, null, null);

        assertEquals(0, result.getRecords().size());
        // 空列表不该白发一次查询
        verify(studioProjectRepository, never()).countPagesByProjectIds(any());
    }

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
    void deleteAlsoClearsViewSessionProjectPreferenceAndCollab() {
        // 20261002: 这三处原先不在级联范围，删项目会留下孤儿数据。
        // 协作那三张表背后还有服务端内存态，只删库会被写回来，所以走协作服务自己的清理入口。
        when(studioProjectRepository.deleteByIds(anyList())).thenReturn(1);

        service.deleteByIds(List.of(55L));

        verify(studioViewSessionRepository).deleteByProjectId(55L);
        verify(studioProjectPreferenceRepository).deleteByProjectId(55L);
        verify(studioCollabApplicationService).deleteProjectData("55");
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
