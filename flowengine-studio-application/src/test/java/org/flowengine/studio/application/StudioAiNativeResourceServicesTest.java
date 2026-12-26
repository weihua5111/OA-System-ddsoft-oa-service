package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.repository.StudioAssetRepository;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioComponentRepository;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio S3a 画布/组件/素材显式身份写入口验收。 */
@Tag("local")
class StudioAiNativeResourceServicesTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;

    private StudioCanvasRepository canvasRepository;
    private StudioComponentRepository componentRepository;
    private StudioAssetRepository assetRepository;
    private StudioAccessGuard accessGuard;
    private StudioPreviewCacheInvalidator cacheInvalidator;
    private StudioCanvasApplicationService canvasService;
    private StudioComponentApplicationService componentService;
    private StudioAssetApplicationService assetService;

    @BeforeEach
    void setUp() {
        canvasRepository = mock(StudioCanvasRepository.class);
        componentRepository = mock(StudioComponentRepository.class);
        assetRepository = mock(StudioAssetRepository.class);
        accessGuard = mock(StudioAccessGuard.class);
        cacheInvalidator = mock(StudioPreviewCacheInvalidator.class);
        canvasService = new StudioCanvasApplicationService(canvasRepository, mock(StudioFolderRepository.class),
                accessGuard, cacheInvalidator);
        componentService = new StudioComponentApplicationService(componentRepository, accessGuard);
        assetService = new StudioAssetApplicationService(assetRepository, accessGuard);
    }

    @Test
    void canvasCreateOwnedUsesExplicitIdentityAndNextSortOrder() {
        when(canvasRepository.selectMaxSortOrder(7L)).thenReturn(2);
        when(canvasRepository.insert(any())).thenAnswer(invocation -> {
            StudioCanvas canvas = invocation.getArgument(0);
            canvas.setId(21L);
            return 1;
        });

        StudioCanvas saved = canvasService.createOwned(TENANT, USER, false, 7L, "  主画布 ", 1280, 720, "{}");

        assertEquals(21L, saved.getId());
        assertEquals("主画布", saved.getCanvasName());
        assertEquals(3, saved.getSortOrder());
        assertEquals("1001", saved.getCreateBy());
        assertEquals("1001", saved.getUpdateBy());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);
        verify(cacheInvalidator).evictProject(7L);
    }

    @Test
    void canvasCreateOwnedRejectsInvalidSizeBeforeWrite() {
        assertThrows(ServiceException.class,
                () -> canvasService.createOwned(TENANT, USER, false, 7L, "画布", 50, 720, null));
        verify(canvasRepository, never()).insert(any());
    }

    @Test
    void canvasUpdateOwnedReturnsNextRevisionAndRejectsConflict() {
        StudioCanvas existing = new StudioCanvas().setId(21L).setProjectId(7L).setRevision(4);
        when(canvasRepository.selectById(21L)).thenReturn(existing);
        when(canvasRepository.updateWithRevision(any())).thenReturn(1);

        int revision = canvasService.updateOwned(TENANT, USER, false, 21L, 4, "新画布", null, null, "bg");

        assertEquals(5, revision);
        ArgumentCaptor<StudioCanvas> captor = ArgumentCaptor.forClass(StudioCanvas.class);
        verify(canvasRepository).updateWithRevision(captor.capture());
        assertEquals("1001", captor.getValue().getUpdateBy());
        assertEquals("bg", captor.getValue().getBackground());
        verify(cacheInvalidator).evictProject(7L);

        when(canvasRepository.updateWithRevision(any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> canvasService.updateOwned(TENANT, USER, false, 21L, 5, "冲突", null, null, null));
        assertTrue(conflict.getMessage().contains("其他会话修改"));
    }

    @Test
    void canvasSortOwnedValidatesAllRowsBeforeAnyWrite() {
        StudioCanvas first = new StudioCanvas().setId(21L).setProjectId(7L);
        StudioCanvas second = new StudioCanvas().setId(22L).setProjectId(8L);
        when(canvasRepository.selectById(21L)).thenReturn(first);
        when(canvasRepository.selectById(22L)).thenReturn(second);
        doThrow(new ServiceException("无权访问该项目"))
                .when(accessGuard).assertAccessibleOwned(8L, USER, false);

        assertThrows(ServiceException.class, () -> canvasService.sortOwned(TENANT, USER, false,
                List.of(Map.of("id", "21", "sortOrder", 1), Map.of("id", "22", "sortOrder", 2))));
        verify(canvasRepository, never()).updateSortOrder(anyLong(), anyInt());
    }

    @Test
    void canvasSortOwnedUpdatesEachRowAndEvictsTouchedProjects() {
        when(canvasRepository.selectById(21L)).thenReturn(new StudioCanvas().setId(21L).setProjectId(7L));
        when(canvasRepository.selectById(22L)).thenReturn(new StudioCanvas().setId(22L).setProjectId(7L));
        when(canvasRepository.updateSortOrder(21L, 2)).thenReturn(1);
        when(canvasRepository.updateSortOrder(22L, 1)).thenReturn(1);

        int count = canvasService.sortOwned(TENANT, USER, false,
                List.of(Map.of("id", "21", "sortOrder", 2), Map.of("id", "22", "sortOrder", 1)));

        assertEquals(2, count);
        verify(canvasRepository).updateSortOrder(21L, 2);
        verify(canvasRepository).updateSortOrder(22L, 1);
        verify(cacheInvalidator, times(1)).evictProject(7L);
    }

    @Test
    void canvasDeleteOwnedKeepsAtLeastOneActiveCanvasPerProject() {
        when(canvasRepository.selectByIds(List.of(21L)))
                .thenReturn(List.of(new StudioCanvas().setId(21L).setProjectId(7L)));
        when(canvasRepository.countActiveByProject(7L)).thenReturn(1);

        assertThrows(ServiceException.class,
                () -> canvasService.deleteOwned(TENANT, USER, false, List.of(21L)));
        verify(canvasRepository, never()).softDeleteByIds(any());
        verify(cacheInvalidator, never()).evictProject(anyLong());
    }

    @Test
    void canvasDeleteOwnedSoftDeletesWhenProjectRetainsAnotherCanvas() {
        when(canvasRepository.selectByIds(List.of(21L)))
                .thenReturn(List.of(new StudioCanvas().setId(21L).setProjectId(7L)));
        when(canvasRepository.countActiveByProject(7L)).thenReturn(2);

        int count = canvasService.deleteOwned(TENANT, USER, false, List.of(21L, 21L));

        assertEquals(1, count);
        verify(canvasRepository).softDeleteByIds(List.of(21L));
        verify(cacheInvalidator).evictProject(7L);
    }

    @Test
    void componentCreateOwnedInsertsAndRejectsDuplicateMainNode() {
        when(componentRepository.selectListByProject(7L)).thenReturn(List.of());
        when(componentRepository.insert(any())).thenAnswer(invocation -> {
            StudioComponent component = invocation.getArgument(0);
            component.setId(31L);
            return 1;
        });

        StudioComponent saved = componentService.createOwned(TENANT, USER, false, 7L, "按钮", "n1",
                "描述", "{}", "[]");

        assertEquals(31L, saved.getId());
        assertEquals("1001", saved.getCreateBy());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);

        when(componentRepository.selectListByProject(7L))
                .thenReturn(List.of(new StudioComponent().setId(31L).setMainNodeId("n1")));
        assertThrows(ServiceException.class, () -> componentService.createOwned(TENANT, USER, false, 7L,
                "按钮2", "n1", null, null, null));
        assertThrows(ServiceException.class, () -> componentService.createOwned(TENANT, USER, false, 7L,
                "按钮3", "n".repeat(65), null, null, null));
    }

    @Test
    void componentUpdateOwnedPreservesExistingNameAndProject() {
        StudioComponent existing = new StudioComponent().setId(31L).setProjectId(7L)
                .setComponentName("旧组件").setMainNodeId("n1");
        when(componentRepository.selectById(31L)).thenReturn(existing);
        when(componentRepository.selectListByProject(7L)).thenReturn(List.of(existing));

        componentService.updateOwned(TENANT, USER, false, 31L, null, null, "新描述", null, null);

        ArgumentCaptor<StudioComponent> captor = ArgumentCaptor.forClass(StudioComponent.class);
        verify(componentRepository).updateById(captor.capture());
        assertEquals("旧组件", captor.getValue().getComponentName());
        assertEquals("n1", captor.getValue().getMainNodeId());
        assertEquals("新描述", captor.getValue().getDescription());
        assertEquals("1001", captor.getValue().getUpdateBy());
    }

    @Test
    void componentDeleteOwnedRejectsUnauthorizedBeforeDelete() {
        StudioComponent existing = new StudioComponent().setId(31L).setProjectId(7L);
        when(componentRepository.selectById(31L)).thenReturn(existing);
        doThrow(new ServiceException("无权访问该项目"))
                .when(accessGuard).assertAccessibleOwned(7L, USER, false);

        assertThrows(ServiceException.class,
                () -> componentService.deleteOwned(TENANT, USER, false, List.of(31L)));
        verify(componentRepository, never()).deleteByIds(any());
    }

    @Test
    void assetRegisterOwnedDefaultsImageAndWritesExplicitIdentity() {
        when(assetRepository.insert(any())).thenAnswer(invocation -> {
            StudioAsset asset = invocation.getArgument(0);
            asset.setId(41L);
            return 1;
        });

        StudioAsset saved = assetService.registerOwned(TENANT, USER, false, 7L, "logo.png", null,
                "image/png", "https://cdn.example/logo.png", 1024L, 200, 100);

        assertEquals(41L, saved.getId());
        assertEquals("image", saved.getAssetType());
        assertEquals("1001", saved.getCreateBy());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);
    }

    @Test
    void assetRegisterOwnedRejectsInvalidTypeAndOversize() {
        assertThrows(ServiceException.class, () -> assetService.registerOwned(TENANT, USER, false, 7L,
                "a", "zip", "application/zip", "https://x/a.zip", null, null, null));
        assertThrows(ServiceException.class, () -> assetService.registerOwned(TENANT, USER, false, 7L,
                "a", "image", "image/png", "https://x/" + "a".repeat(2000), null, null, null));
        assertThrows(ServiceException.class, () -> assetService.registerOwned(TENANT, USER, false, 7L,
                "a", "image", "image/png", "https://x/a.png", -1L, null, null));
        assertThrows(ServiceException.class, () -> assetService.registerOwned(TENANT, USER, false, 7L,
                "a".repeat(256), "image", "image/png", "https://x/a.png", null, null, null));
        assertThrows(ServiceException.class, () -> assetService.registerOwned(TENANT, USER, false, 7L,
                "a", "image", "x".repeat(129), "https://x/a.png", null, null, null));
        verify(assetRepository, never()).insert(any());
    }

    @Test
    void assetDeleteOwnedDeletesDistinctIds() {
        when(assetRepository.selectById(41L)).thenReturn(new StudioAsset().setId(41L).setProjectId(7L));

        int count = assetService.deleteOwned(TENANT, USER, false, List.of(41L, 41L));

        assertEquals(1, count);
        verify(assetRepository).deleteByIds(List.of(41L));
    }
}