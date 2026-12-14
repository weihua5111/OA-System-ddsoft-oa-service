package org.flowengine.studio.application;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 画布 / 文件夹写路径的预览包缓存失效单测。
 * <p>
 * 20261214：这两个控制器原先挂 {@code @CacheEvict(allEntries = true)}，改一个画布或文件夹
 * 就把<b>所有项目</b>的预览包缓存清空。现已下沉到应用层按「本次真正动过的 projectId」精准失效，
 * 本类锁住这条口径：
 * <ul>
 *   <li>每个写入口都只失效它真正动过的那几个项目；</li>
 *   <li>跨项目批量操作（混删 / 混排）每个项目各失效一次，不多不少；</li>
 *   <li>画布保存的入参里<b>没有</b> projectId，失效必须用库里读出的那一行（exist.getProjectId()），
 *       不能因为「入参拿不到」就退化成全清。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioCanvasFolderCacheEvictionTest {

    @Mock
    private StudioCanvasRepository canvasRepository;

    @Mock
    private StudioFolderRepository folderRepository;

    @Mock
    private StudioAccessGuard accessGuard;

    @Mock
    private StudioPreviewCacheInvalidator previewCacheInvalidator;

    private StudioCanvasApplicationService canvasService;
    private StudioFolderApplicationService folderService;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1001");
        canvasService = new StudioCanvasApplicationService(
                canvasRepository, folderRepository, accessGuard, previewCacheInvalidator);
        folderService = new StudioFolderApplicationService(
                folderRepository, canvasRepository, accessGuard, previewCacheInvalidator);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    // ===================== 画布 =====================

    @Test
    void canvasInsert_evictsItsOwnProject() {
        StudioCanvas entity = new StudioCanvas().setProjectId(55L).setCanvasName("画布");

        canvasService.insert(entity);

        verify(previewCacheInvalidator).evictProject(55L);
    }

    /** 入参不带 projectId（前端保存画布只发 id/revision/background），必须用库里那一行的项目 ID */
    @Test
    void canvasUpdate_evictsProjectOfDbRow() {
        StudioCanvas exist = new StudioCanvas().setId(7L).setProjectId(55L).setRevision(3);
        when(canvasRepository.selectById(7L)).thenReturn(exist);
        when(canvasRepository.updateWithRevision(any())).thenReturn(1);

        canvasService.update(new StudioCanvas().setId(7L).setRevision(3));

        verify(previewCacheInvalidator).evictProject(55L);
    }

    @Test
    void canvasSoftDelete_evictsEachTouchedProject() {
        StudioCanvas a = new StudioCanvas().setId(1L).setProjectId(55L);
        StudioCanvas b = new StudioCanvas().setId(2L).setProjectId(66L);
        when(canvasRepository.selectByIds(List.of(1L, 2L))).thenReturn(List.of(a, b));
        when(canvasRepository.countActiveByProject(55L)).thenReturn(5);
        when(canvasRepository.countActiveByProject(66L)).thenReturn(5);

        canvasService.softDeleteByIds(List.of(1L, 2L));

        verify(previewCacheInvalidator).evictProject(55L);
        verify(previewCacheInvalidator).evictProject(66L);
    }

    @Test
    void canvasRestore_evictsProjectCollectedBeforeRestore() {
        StudioCanvas trashed = new StudioCanvas().setId(1L).setProjectId(55L).setDeletedAt(LocalDateTime.now());
        when(canvasRepository.selectByIds(List.of(1L))).thenReturn(List.of(trashed));
        when(canvasRepository.restoreByIds(List.of(1L))).thenReturn(1);

        canvasService.restoreByIds(List.of(1L));

        verify(previewCacheInvalidator).evictProject(55L);
    }

    @Test
    void canvasPurge_evictsProjectCollectedBeforePurge() {
        StudioCanvas trashed = new StudioCanvas().setId(1L).setProjectId(55L).setDeletedAt(LocalDateTime.now());
        when(canvasRepository.selectByIds(List.of(1L))).thenReturn(List.of(trashed));
        when(canvasRepository.purgeByIds(List.of(1L))).thenReturn(1);

        canvasService.purgeByIds(List.of(1L));

        verify(previewCacheInvalidator).evictProject(55L);
    }

    /** 彻底删除失败（rows=0）时不该失效任何项目 */
    @Test
    void canvasPurge_noRows_doesNotEvict() {
        StudioCanvas trashed = new StudioCanvas().setId(1L).setProjectId(55L).setDeletedAt(LocalDateTime.now());
        when(canvasRepository.selectByIds(List.of(1L))).thenReturn(List.of(trashed));
        when(canvasRepository.purgeByIds(List.of(1L))).thenReturn(0);

        org.junit.jupiter.api.Assertions.assertThrows(
                org.flowengine.common.core.exception.ServiceException.class,
                () -> canvasService.purgeByIds(List.of(1L)));

        verify(previewCacheInvalidator, never()).evictProject(any(Long.class));
    }

    @Test
    void canvasAssignFolder_evictsProject() {
        StudioCanvas canvas = new StudioCanvas().setId(1L).setProjectId(55L);
        when(canvasRepository.selectById(1L)).thenReturn(canvas);
        when(canvasRepository.updateFolderId(1L, null)).thenReturn(1);

        canvasService.assignFolder(1L, null);

        verify(previewCacheInvalidator).evictProject(55L);
    }

    @Test
    void canvasUpdateSortOrders_evictsOnlyTouchedProjects() {
        when(canvasRepository.selectById(1L)).thenReturn(new StudioCanvas().setId(1L).setProjectId(55L));
        when(canvasRepository.selectById(2L)).thenReturn(new StudioCanvas().setId(2L).setProjectId(66L));

        canvasService.updateSortOrders(List.of(
                Map.of("id", "1", "sortOrder", 1),
                Map.of("id", "2", "sortOrder", 2)));

        verify(previewCacheInvalidator).evictProject(55L);
        verify(previewCacheInvalidator).evictProject(66L);
    }

    // ===================== 文件夹 =====================

    @Test
    void folderInsert_evictsItsOwnProject() {
        StudioFolder entity = new StudioFolder().setProjectId(55L).setFolderName("文件夹");

        folderService.insert(entity);

        verify(previewCacheInvalidator).evictProject(55L);
    }

    @Test
    void folderUpdate_evictsProjectOfDbRow() {
        StudioFolder existing = new StudioFolder().setId(9L).setProjectId(55L);
        when(folderRepository.selectById(9L)).thenReturn(existing);

        folderService.update(new StudioFolder().setId(9L).setFolderName("改名"));

        verify(previewCacheInvalidator).evictProject(55L);
    }

    /** 删夹会改夹内画布的 folder_id（回根），影响预览结构，必须失效该项目 */
    @Test
    void folderDelete_evictsEachTouchedProject() {
        when(folderRepository.selectById(9L)).thenReturn(new StudioFolder().setId(9L).setProjectId(55L));
        when(folderRepository.selectById(10L)).thenReturn(new StudioFolder().setId(10L).setProjectId(66L));
        when(folderRepository.deleteByIds(List.of(9L, 10L))).thenReturn(2);

        folderService.deleteByIds(List.of(9L, 10L));

        verify(previewCacheInvalidator).evictProject(55L);
        verify(previewCacheInvalidator).evictProject(66L);
    }
}
