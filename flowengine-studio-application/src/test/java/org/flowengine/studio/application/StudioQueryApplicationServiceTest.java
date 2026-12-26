package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioAssetRepository;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioComponentRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioTemplateRepository;
import org.flowengine.studio.domain.repository.StudioTokenCollectionRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio S2 只读能力领域化：显式身份、成员权限入口、条数上限与项目归属校验。 */
@Tag("local")
class StudioQueryApplicationServiceTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;

    private StudioProjectRepository projectRepository;
    private StudioPageRepository pageRepository;
    private StudioComponentRepository componentRepository;
    private StudioAssetRepository assetRepository;
    private StudioVersionRepository versionRepository;
    private StudioTemplateRepository templateRepository;
    private StudioTokenCollectionRepository tokenCollectionRepository;
    private StudioVariableRepository variableRepository;
    private StudioEventRepository eventRepository;
    private StudioAccessGuard accessGuard;
    private StudioQueryApplicationService queryService;

    @BeforeEach
    void setUp() {
        projectRepository = mock(StudioProjectRepository.class);
        pageRepository = mock(StudioPageRepository.class);
        componentRepository = mock(StudioComponentRepository.class);
        assetRepository = mock(StudioAssetRepository.class);
        versionRepository = mock(StudioVersionRepository.class);
        templateRepository = mock(StudioTemplateRepository.class);
        tokenCollectionRepository = mock(StudioTokenCollectionRepository.class);
        variableRepository = mock(StudioVariableRepository.class);
        eventRepository = mock(StudioEventRepository.class);
        accessGuard = mock(StudioAccessGuard.class);
        queryService = new StudioQueryApplicationService(projectRepository, mock(StudioCanvasRepository.class),
                pageRepository, componentRepository, assetRepository, versionRepository,
                templateRepository, tokenCollectionRepository, variableRepository, eventRepository, accessGuard);
    }

    @Test
    void listProjectsUsesExplicitUserAndKeyword() {
        when(projectRepository.selectAccessibleList("改版", USER, 10))
                .thenReturn(List.of(new StudioProject().setId(7L).setProjectName("改版")));

        List<StudioProject> rows = queryService.listProjects(TENANT, USER, "改版", 10);

        assertEquals(1, rows.size());
        assertEquals("改版", rows.get(0).getProjectName());
    }

    @Test
    void listProjectsRejectsMissingTenant() {
        assertThrows(ServiceException.class, () -> queryService.listProjects("", USER, null, 10));
        verify(projectRepository, never()).selectAccessibleList(null, USER, 10);
    }

    @Test
    void projectDetailChecksOwnedAccessBeforeReading() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(projectRepository.selectById(7L)).thenReturn(new StudioProject().setId(7L).setProjectName("P"));

        StudioProject project = queryService.getProjectDetail(TENANT, USER, false, 7L);

        assertEquals(7L, project.getId());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);
    }

    @Test
    void projectDetailRejectsUnauthorizedBeforeReading() {
        doThrow(new ServiceException("无权访问该项目"))
                .when(accessGuard).assertAccessibleOwned(7L, USER, false);

        assertThrows(ServiceException.class, () -> queryService.getProjectDetail(TENANT, USER, false, 7L));
        verify(projectRepository, never()).selectById(7L);
    }

    @Test
    void pageDetailRejectsPageFromAnotherProject() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(pageRepository.selectById(11L)).thenReturn(new StudioPage().setId(11L).setProjectId(8L));

        ServiceException error = assertThrows(ServiceException.class,
                () -> queryService.getPageDetail(TENANT, USER, false, 7L, 11L));
        assertEquals(true, error.getMessage().contains("页面不存在或无权访问"));
    }

    @Test
    void listPagesAppliesLimitAndChecksProjectAccess() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(pageRepository.selectListByProject(7L)).thenReturn(List.of(
                new StudioPage().setId(1L), new StudioPage().setId(2L), new StudioPage().setId(3L)));

        List<StudioPage> rows = queryService.listPages(TENANT, USER, false, 7L, 2);

        assertEquals(2, rows.size());
        assertEquals(1L, rows.get(0).getId());
    }

    @Test
    void listComponentsAssetsVersionsShareOwnedAccessAndLimit() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(componentRepository.selectListByProject(7L))
                .thenReturn(List.of(new StudioComponent().setId(1L), new StudioComponent().setId(2L)));
        when(assetRepository.selectListByProject(7L, null)).thenReturn(List.of(new StudioAsset().setId(3L)));
        when(versionRepository.selectListByProject(7L)).thenReturn(List.of(new StudioVersion().setId(4L)));

        assertEquals(1, queryService.listComponents(TENANT, USER, false, 7L, 1).size());
        assertEquals(1, queryService.listAssets(TENANT, USER, false, 7L, 5).size());
        assertEquals(1, queryService.listVersions(TENANT, USER, false, 7L, 5).size());
        verify(accessGuard, org.mockito.Mockito.times(3)).assertAccessibleOwned(7L, USER, false);
    }

    @Test
    void listTemplatesFiltersByScopeKeywordAndLimit() {
        when(templateRepository.selectList("page", "首页")).thenReturn(List.of(
                new StudioTemplate().setId(1L).setScope("page"),
                new StudioTemplate().setId(2L).setScope("page"),
                new StudioTemplate().setId(3L).setScope("page")));

        assertEquals(2, queryService.listTemplates(TENANT, USER, " page ", " 首页 ", 2).size());
        assertThrows(ServiceException.class,
                () -> queryService.listTemplates(TENANT, USER, "invalid", null, 2));
    }

    @Test
    void listTokenCollectionsChecksOwnedAccessAndLimit() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(tokenCollectionRepository.selectListByProject(7L)).thenReturn(List.of(
                new StudioTokenCollection().setId(71L), new StudioTokenCollection().setId(72L)));

        assertEquals(1, queryService.listTokenCollections(TENANT, USER, false, 7L, 1).size());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);
    }

    @Test
    void listVariablesSupportsGlobalAndPageScopes() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(variableRepository.selectGlobalByProject(7L)).thenReturn(List.of(
                new StudioVariable().setId(81L).setScope("global").setSortNo(2),
                new StudioVariable().setId(82L).setScope("global").setSortNo(1)));
        when(pageRepository.selectById(11L)).thenReturn(new StudioPage().setId(11L).setProjectId(7L));
        when(variableRepository.selectByPageId(11L)).thenReturn(List.of(
                new StudioVariable().setId(83L).setScope("page").setSortNo(0)));

        List<StudioVariable> globals = queryService.listVariables(TENANT, USER, false, 7L, null, 10);
        assertEquals(82L, globals.get(0).getId());
        assertEquals(1, queryService.listVariables(TENANT, USER, false, 7L, 11L, 10).size());
    }

    @Test
    void listVariablesRejectsPageFromAnotherProject() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(pageRepository.selectById(11L)).thenReturn(new StudioPage().setId(11L).setProjectId(8L));

        assertThrows(ServiceException.class,
                () -> queryService.listVariables(TENANT, USER, false, 7L, 11L, 10));
        verify(variableRepository, never()).selectByPageId(11L);
    }

    @Test
    void listEventsSupportsProjectAndPageScopes() {
        doNothing().when(accessGuard).assertAccessibleOwned(7L, USER, false);
        when(eventRepository.selectByProjectId(7L)).thenReturn(List.of(
                new StudioEvent().setId(101L).setPageId(11L).setSortNo(0)));
        when(pageRepository.selectById(11L)).thenReturn(new StudioPage().setId(11L).setProjectId(7L));
        when(eventRepository.selectByPageId(11L)).thenReturn(List.of(
                new StudioEvent().setId(102L).setPageId(11L).setSortNo(1)));

        assertEquals(101L, queryService.listEvents(TENANT, USER, false, 7L, null, 10).get(0).getId());
        assertEquals(102L, queryService.listEvents(TENANT, USER, false, 7L, 11L, 10).get(0).getId());
    }
}