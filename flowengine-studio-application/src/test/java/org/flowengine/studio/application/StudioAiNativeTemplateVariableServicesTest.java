package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioTemplateRepository;
import org.flowengine.studio.domain.repository.StudioTokenCollectionRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio S3b 模板/变量集合/变量/事件显式身份写入口验收。 */
@Tag("local")
class StudioAiNativeTemplateVariableServicesTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;

    private StudioTemplateRepository templateRepository;
    private StudioTokenCollectionRepository tokenRepository;
    private StudioVariableRepository variableRepository;
    private StudioProjectRepository projectRepository;
    private StudioEventRepository eventRepository;
    private StudioPageRepository pageRepository;
    private StudioAccessGuard accessGuard;
    private StudioTemplateApplicationService templateService;
    private StudioTokenCollectionApplicationService tokenService;
    private StudioVariableApplicationService variableService;
    private StudioEventApplicationService eventService;

    @BeforeEach
    void setUp() {
        templateRepository = mock(StudioTemplateRepository.class);
        tokenRepository = mock(StudioTokenCollectionRepository.class);
        variableRepository = mock(StudioVariableRepository.class);
        projectRepository = mock(StudioProjectRepository.class);
        eventRepository = mock(StudioEventRepository.class);
        pageRepository = mock(StudioPageRepository.class);
        accessGuard = mock(StudioAccessGuard.class);
        templateService = new StudioTemplateApplicationService(templateRepository);
        tokenService = new StudioTokenCollectionApplicationService(tokenRepository, accessGuard);
        variableService = new StudioVariableApplicationService(variableRepository, projectRepository,
                pageRepository, accessGuard);
        eventService = new StudioEventApplicationService(eventRepository, pageRepository, accessGuard);
    }

    @Test
    void templateCreateOwnedWritesLocalTemplateWithExplicitIdentity() {
        when(templateRepository.insert(any())).thenAnswer(invocation -> {
            StudioTemplate template = invocation.getArgument(0);
            template.setId(61L);
            return 1;
        });

        StudioTemplate saved = templateService.createOwned(TENANT, USER, false, " 首页模板 ", "page",
                "描述", null, "{\"nodes\":[]}");

        assertEquals(61L, saved.getId());
        assertEquals("首页模板", saved.getName());
        assertEquals("local", saved.getSource());
        assertEquals("active", saved.getStatus());
        assertEquals("", saved.getCover());
        assertEquals("", saved.getItemId());
        assertEquals("1001", saved.getCreateBy());
    }

    @Test
    void templateDeleteOwnedRequiresAllTemplatesExistBeforeDelete() {
        when(templateRepository.selectByIds(List.of(61L)))
                .thenReturn(List.of(new StudioTemplate().setId(61L)));
        when(templateRepository.deleteByIds(List.of(61L))).thenReturn(1);

        assertEquals(1, templateService.deleteOwned(TENANT, USER, false, List.of(61L, 61L)));

        when(templateRepository.selectByIds(List.of(61L, 62L)))
                .thenReturn(List.of(new StudioTemplate().setId(61L)));
        assertThrows(ServiceException.class,
                () -> templateService.deleteOwned(TENANT, USER, false, List.of(61L, 62L)));
    }

    @Test
    void tokenCollectionCreateUpdateAndDeleteOwnedUseExplicitIdentity() {
        when(tokenRepository.insert(any())).thenAnswer(invocation -> {
            StudioTokenCollection c = invocation.getArgument(0);
            c.setId(71L);
            return 1;
        });

        StudioTokenCollection created = tokenService.createOwned(TENANT, USER, false, 7L,
                " 主题 ", "[{\"id\":\"light\"}]", "[]");

        assertEquals(71L, created.getId());
        assertEquals("主题", created.getCollectionName());
        assertEquals("0", created.getIsReadonly());
        assertEquals("1001", created.getCreateBy());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);

        StudioTokenCollection existing = new StudioTokenCollection().setId(71L).setProjectId(7L)
                .setCollectionName("主题").setIsReadonly("0");
        when(tokenRepository.selectById(71L)).thenReturn(existing);
        when(tokenRepository.updateById(any())).thenReturn(1);
        tokenService.updateOwned(TENANT, USER, false, 71L, "深色", "[]", "[{\"name\":\"c\"}]");
        ArgumentCaptor<StudioTokenCollection> captor = ArgumentCaptor.forClass(StudioTokenCollection.class);
        verify(tokenRepository).updateById(captor.capture());
        assertEquals("深色", captor.getValue().getCollectionName());
        assertEquals("1001", captor.getValue().getUpdateBy());

        when(tokenRepository.deleteByIds(List.of(71L))).thenReturn(1);
        assertEquals(1, tokenService.deleteOwned(TENANT, USER, false, List.of(71L, 71L)));
        verify(tokenRepository).deleteByIds(List.of(71L));
    }

    @Test
    void tokenCollectionDeleteRejectsReadonlyAndFixesLegacyDelete() {
        StudioTokenCollection readonly = new StudioTokenCollection().setId(71L).setProjectId(7L)
                .setIsReadonly("1");
        when(tokenRepository.selectById(71L)).thenReturn(readonly);

        assertThrows(ServiceException.class,
                () -> tokenService.deleteOwned(TENANT, USER, false, List.of(71L)));
        verify(tokenRepository, never()).deleteByIds(anyList());

        StudioTokenCollection normal = new StudioTokenCollection().setId(72L).setProjectId(7L)
                .setIsReadonly("0");
        when(tokenRepository.selectById(72L)).thenReturn(normal);
        when(tokenRepository.deleteByIds(List.of(72L))).thenReturn(1);
        tokenService.deleteByIds(List.of(72L));
        verify(tokenRepository).deleteByIds(List.of(72L));
    }

    @Test
    void variableBatchSaveOwnedUsesExplicitIdentity() {
        when(projectRepository.selectOwnersByIds(List.of(7L))).thenReturn(Map.of(7L, "1001"));
        when(variableRepository.insertBatch(anyList())).thenReturn(1);

        StudioVariableBatchRequest req = new StudioVariableBatchRequest();
        req.setProjectId("7");
        StudioVariableBatchRequest.StudioVariableUpsertItem item =
                new StudioVariableBatchRequest.StudioVariableUpsertItem();
        item.setScope("global");
        item.setName("primaryColor");
        item.setValue("#1677ff");
        item.setValueType("color");
        item.setSortNo(0);
        req.setUpserts(List.of(item));

        List<StudioVariable> saved = variableService.batchSaveOwned(TENANT, USER, false, req);

        assertEquals(1, saved.size());
        assertEquals("1001", saved.get(0).getCreateBy());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);
        verify(variableRepository).insertBatch(anyList());
    }

    @Test
    void variableBatchSaveOwnedRejectsUnauthorizedProject() {
        when(projectRepository.selectOwnersByIds(List.of(7L))).thenReturn(Map.of(7L, "1001"));
        doThrow(new ServiceException("无权访问该项目"))
                .when(accessGuard).assertAccessibleOwned(7L, USER, false);
        StudioVariableBatchRequest req = new StudioVariableBatchRequest();
        req.setProjectId("7");
        req.setDeleteIds(List.of("91"));

        assertThrows(ServiceException.class, () -> variableService.batchSaveOwned(TENANT, USER, false, req));
        verify(variableRepository, never()).deleteByIds(anyList());
    }

    @Test
    void eventBatchSaveOwnedUsesExplicitIdentityAndChecksPageOwnership() {
        StudioPage page = new StudioPage().setId(11L).setProjectId(7L);
        when(pageRepository.selectById(11L)).thenReturn(page);
        when(eventRepository.insertBatch(anyList())).thenReturn(1);

        StudioEventBatchRequest req = new StudioEventBatchRequest();
        req.setProjectId("7");
        req.setPageId("11");
        StudioEventBatchRequest.StudioEventUpsertItem item = new StudioEventBatchRequest.StudioEventUpsertItem();
        item.setScope("page");
        item.setTrigger("click");
        item.setActions("[]");
        item.setSortNo(0);
        req.setUpserts(List.of(item));

        List<StudioEvent> saved = eventService.batchSaveOwned(TENANT, USER, false, req);

        assertEquals(1, saved.size());
        assertEquals("1001", saved.get(0).getCreateBy());
        assertEquals(11L, saved.get(0).getPageId());
        verify(accessGuard).assertAccessibleOwned(7L, USER, false);
    }

    @Test
    void eventBatchSaveOwnedRejectsPageFromAnotherProject() {
        when(pageRepository.selectById(11L)).thenReturn(new StudioPage().setId(11L).setProjectId(99L));
        StudioEventBatchRequest req = new StudioEventBatchRequest();
        req.setProjectId("7");
        req.setPageId("11");

        ServiceException error = assertThrows(ServiceException.class,
                () -> eventService.batchSaveOwned(TENANT, USER, false, req));
        assertTrue(error.getMessage().contains("页面不属于该项目"));
        verify(eventRepository, never()).insertBatch(anyList());
    }
}