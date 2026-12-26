package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio 第一批原生 AI Action 的领域服务显式身份入口验收。 */
@Tag("local")
class StudioAiNativeActionServicesTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;

    private StudioProjectRepository projectRepository;
    private StudioPageRepository pageRepository;
    private StudioVersionRepository versionRepository;
    private StudioAccessGuard accessGuard;
    private StudioPreviewCacheInvalidator cacheInvalidator;
    private StudioPageApplicationService pageService;
    private StudioPageApplicationService pageServiceForVersion;
    private StudioProjectApplicationService projectService;
    private StudioVersionApplicationService versionService;

    @BeforeEach
    void setUp() {
        projectRepository = mock(StudioProjectRepository.class);
        pageRepository = mock(StudioPageRepository.class);
        versionRepository = mock(StudioVersionRepository.class);
        accessGuard = mock(StudioAccessGuard.class);
        cacheInvalidator = mock(StudioPreviewCacheInvalidator.class);
        StudioProjectApplicationService self = new StudioProjectApplicationService(projectRepository,
                null, null, null, accessGuard, null, null, null, null, null, null, null, null, null, null, null);
        projectService = self;
        pageService = new StudioPageApplicationService(pageRepository, mock(StudioEventRepository.class),
                mock(StudioVariableRepository.class), accessGuard, cacheInvalidator, projectRepository,
                mock(StudioCanvasRepository.class), mock(StudioCollabRepository.class));
        pageServiceForVersion = mock(StudioPageApplicationService.class);
        versionService = new StudioVersionApplicationService(versionRepository, pageServiceForVersion, accessGuard);
    }

    @Test
    void projectUpdateOwnedUsesExplicitUserAndReturnsNextRevision() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(projectRepository.updateWithRevision(any())).thenReturn(1);

        int revision = projectService.updateOwned(TENANT, USER, false, 7L, 4, "新名称",
                "dashboard", "新描述", null);

        assertEquals(5, revision);
        ArgumentCaptor<StudioProject> captor = ArgumentCaptor.forClass(StudioProject.class);
        verify(projectRepository).updateWithRevision(captor.capture());
        assertEquals(7L, captor.getValue().getId());
        assertEquals(4, captor.getValue().getRevision());
        assertEquals("1001", captor.getValue().getUpdateBy());
        assertEquals("新名称", captor.getValue().getProjectName());
    }

    @Test
    void projectUpdateOwnedRejectsOptimisticLockConflict() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(projectRepository.updateWithRevision(any())).thenReturn(0);

        ServiceException error = assertThrows(ServiceException.class,
                () -> projectService.updateOwned(TENANT, USER, false, 7L, 4, "新名称", null, null, null));
        assertTrue(error.getMessage().contains("已被其他会话修改"));
    }

    @Test
    void projectUpdateOwnedRejectsUnauthorizedUser() {
        doThrow(new ServiceException("无权访问该项目"))
                .when(accessGuard).assertAccessibleOwned(7L, USER, false);

        assertThrows(ServiceException.class,
                () -> projectService.updateOwned(TENANT, USER, false, 7L, 4, "新名称", null, null, null));
        verify(projectRepository, never()).updateWithRevision(any());
    }

    @Test
    void pageUpdateOwnedSanitizesRuntimeEventsAndEvictsPreviewCache() {
        StudioPage existing = new StudioPage().setId(11L).setProjectId(7L).setRevision(3)
                .setContent("{\"nodes\":[]}");
        when(pageRepository.selectById(11L)).thenReturn(existing);
        when(pageRepository.updateWithRevision(any())).thenReturn(1);

        int revision = pageService.updateOwned(TENANT, USER, false, 11L, 3, "首页", 1280, 800,
                "transparent", "{\"nodes\":[],\"events\":[{\"id\":\"e1\"}],\"variables\":[{\"id\":\"v1\"}]}");

        assertEquals(4, revision);
        ArgumentCaptor<StudioPage> captor = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository).updateWithRevision(captor.capture());
        assertFalse(captor.getValue().getContent().contains("\"events\""));
        assertFalse(captor.getValue().getContent().contains("\"variables\""));
        assertEquals("1001", captor.getValue().getUpdateBy());
        verify(cacheInvalidator).evictProject(7L);
    }

    @Test
    void pageUpdateOwnedRejectsInvalidWidthBeforeWriting() {
        StudioPage existing = new StudioPage().setId(11L).setProjectId(7L).setRevision(3);
        when(pageRepository.selectById(11L)).thenReturn(existing);

        assertThrows(ServiceException.class, () -> pageService.updateOwned(TENANT, USER, false, 11L, 3,
                null, 50, null, null, null));
        verify(pageRepository, never()).updateWithRevision(any());
    }

    @Test
    void pagePatchOwnedMergesNodeAndViewWithOptimisticLock() {
        StudioPage existing = new StudioPage().setId(11L).setProjectId(7L).setRevision(2)
                .setContent("{\"nodes\":[{\"id\":\"n1\",\"type\":\"text\",\"text\":\"旧\"}]}");
        when(pageRepository.selectById(11L)).thenReturn(existing);
        when(pageRepository.updateWithRevision(any())).thenReturn(1);

        int revision = pageService.patchOwned(TENANT, USER, false, 11L, 2,
                List.of(Map.of("id", "n1", "type", "text", "text", "新")),
                List.of("missing"),
                Map.of("x", 10, "y", 20, "zoom", 1));

        assertEquals(3, revision);
        ArgumentCaptor<StudioPage> captor = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository).updateWithRevision(captor.capture());
        String merged = captor.getValue().getContent();
        assertTrue(merged.contains("\"text\":\"新\""));
        assertTrue(merged.contains("\"zoom\":1"));
        verify(cacheInvalidator).evictProject(7L);
    }

    @Test
    void versionCreateOwnedUsesCurrentPageContent() {
        StudioPage page = new StudioPage().setId(11L).setProjectId(7L).setRevision(3)
                .setContent("{\"nodes\":[{\"id\":\"n1\"}]}");
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        doReturn(page).when(pageServiceForVersion).selectOwned(TENANT, USER, false, 11L);
        when(versionRepository.selectListByProject(7L)).thenReturn(List.of());
        when(versionRepository.insert(any())).thenAnswer(invocation -> {
            StudioVersion version = invocation.getArgument(0);
            version.setId(88L);
            return 1;
        });

        Long versionId = versionService.createSnapshotOwned(TENANT, USER, false, 7L, 11L, "改版前");

        assertEquals(88L, versionId);
        ArgumentCaptor<StudioVersion> captor = ArgumentCaptor.forClass(StudioVersion.class);
        verify(versionRepository).insert(captor.capture());
        assertEquals(7L, captor.getValue().getProjectId());
        assertEquals(11L, captor.getValue().getPageId());
        assertEquals("改版前", captor.getValue().getVersionLabel());
        assertEquals("{\"nodes\":[{\"id\":\"n1\"}]}", captor.getValue().getSnapshot());
        assertEquals("1001", captor.getValue().getCreateBy());
    }

    @Test
    void versionCreateOwnedRejectsPageNotBelongingToProject() {
        StudioPage page = new StudioPage().setId(11L).setProjectId(99L).setContent("{}");
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        doReturn(page).when(pageServiceForVersion).selectOwned(TENANT, USER, false, 11L);

        assertThrows(ServiceException.class,
                () -> versionService.createSnapshotOwned(TENANT, USER, false, 7L, 11L, null));
        verify(versionRepository, never()).insert(any());
    }

    @Test
    void versionRestoreOwnedUsesCurrentRevisionAndDomainUpdate() {
        StudioVersion version = new StudioVersion().setId(88L).setProjectId(7L).setPageId(11L)
                .setSnapshot("{\"nodes\":[{\"id\":\"n1\",\"text\":\"旧版\"}]}");
        StudioPage current = new StudioPage().setId(11L).setProjectId(7L).setRevision(5);
        when(versionRepository.selectById(88L)).thenReturn(version);
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        doReturn(current).when(pageServiceForVersion).selectOwned(TENANT, USER, false, 11L);
        when(pageServiceForVersion.updateOwned(TENANT, USER, false, 11L, 5,
                null, null, null, null, version.getSnapshot())).thenReturn(6);

        int revision = versionService.restoreOwned(TENANT, USER, false, 88L);

        assertEquals(6, revision);
        verify(pageServiceForVersion).updateOwned(TENANT, USER, false, 11L, 5,
                null, null, null, null, version.getSnapshot());
    }
}