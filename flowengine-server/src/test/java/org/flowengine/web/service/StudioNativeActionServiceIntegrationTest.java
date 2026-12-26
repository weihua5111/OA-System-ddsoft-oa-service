package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.dev33.satoken.stp.StpUtil;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** 第一批 Studio 写 Action 跨层服务闭环：Action 网关 → 应用服务 → 仓储边界。 */
@Tag("local")
class StudioNativeActionServiceIntegrationTest {

    private static final String TENANT = "t1";
    private static final Long USER_ID = 1001L;

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private StudioProjectRepository projectRepository;
    private StudioPageRepository pageRepository;
    private StudioVersionRepository versionRepository;
    private StudioPreviewCacheInvalidator cacheInvalidator;
    private OaActionGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        stp = mockStatic(StpUtil.class);
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn(String.valueOf(USER_ID));
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        tenant.when(() -> TenantHelper.dynamic(anyString(), org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isAdmin).thenReturn(false);

        projectRepository = mock(StudioProjectRepository.class);
        pageRepository = mock(StudioPageRepository.class);
        versionRepository = mock(StudioVersionRepository.class);
        cacheInvalidator = mock(StudioPreviewCacheInvalidator.class);
        when(projectRepository.selectOwnersByIds(List.of(7L))).thenReturn(Map.of(7L, String.valueOf(USER_ID)));

        StudioAccessGuard guard = new StudioAccessGuard(projectRepository, null, null);
        StudioProjectApplicationService projectService = new StudioProjectApplicationService(
                projectRepository, null, null, null, guard, null, null, null, null, null, null, null,
                null, null, null, null);
        StudioPageApplicationService pageService = new StudioPageApplicationService(pageRepository,
                null, null, guard, cacheInvalidator, projectRepository, mock(StudioCanvasRepository.class),
                mock(StudioCollabRepository.class));
        StudioVersionApplicationService versionService = new StudioVersionApplicationService(
                versionRepository, pageService, guard);
        gateway = new OaActionGatewayImpl(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null,
                projectService, pageService, versionService,
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
        stp.close();
    }

    @Test
    void projectPagePatchAndVersionRestoreRunThroughRealApplicationServices() {
        when(projectRepository.updateWithRevision(any())).thenReturn(1);

        Map<String, Object> projectResult = gateway.updateStudioProject(TENANT, USER_ID, false, 7L, 4,
                "改版项目", null, "描述", null);
        assertEquals(5, projectResult.get("revision"));
        ArgumentCaptor<StudioProject> projectCaptor = ArgumentCaptor.forClass(StudioProject.class);
        verify(projectRepository).updateWithRevision(projectCaptor.capture());
        assertEquals("1001", projectCaptor.getValue().getUpdateBy());

        StudioPage page = new StudioPage().setId(11L).setProjectId(7L).setRevision(3)
                .setContent("{\"nodes\":[{\"id\":\"n1\",\"type\":\"text\",\"text\":\"旧\"}]}");
        when(pageRepository.selectById(11L)).thenReturn(page);
        when(pageRepository.updateWithRevision(any())).thenReturn(1);

        Map<String, Object> patchResult = gateway.patchStudioPage(TENANT, USER_ID, false, 11L, 3,
                List.of(Map.of("id", "n1", "type", "text", "text", "新")),
                List.of(), Map.of("x", 0, "y", 0, "zoom", 1));
        assertEquals(4, patchResult.get("revision"));
        ArgumentCaptor<StudioPage> pageCaptor = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository).updateWithRevision(pageCaptor.capture());
        assertTrue(pageCaptor.getValue().getContent().contains("\"text\":\"新\""));
        assertFalse(pageCaptor.getValue().getContent().contains("events"));
        verify(cacheInvalidator).evictProject(7L);

        when(pageRepository.updateWithRevision(any())).thenReturn(1);
        when(pageRepository.selectById(11L)).thenReturn(page);
        when(versionRepository.selectListByProject(7L)).thenReturn(List.of());
        when(versionRepository.insert(any())).thenAnswer(invocation -> {
            StudioVersion version = invocation.getArgument(0);
            version.setId(88L);
            return 1;
        });
        Map<String, Object> created = gateway.createStudioVersion(TENANT, USER_ID, false, 7L, 11L, "改版前");
        assertEquals("88", created.get("versionId"));

        StudioVersion version = new StudioVersion().setId(88L).setProjectId(7L).setPageId(11L)
                .setSnapshot("{\"nodes\":[{\"id\":\"n1\",\"type\":\"text\",\"text\":\"旧版\"}]}");
        when(versionRepository.selectById(88L)).thenReturn(version);
        Map<String, Object> restored = gateway.restoreStudioVersion(TENANT, USER_ID, false, 88L);
        assertEquals(4, restored.get("revision"));
        ArgumentCaptor<StudioPage> restoreCaptor = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository, org.mockito.Mockito.atLeast(2)).updateWithRevision(restoreCaptor.capture());
        assertEquals(version.getSnapshot(),
                restoreCaptor.getAllValues().get(restoreCaptor.getAllValues().size() - 1).getContent());
    }
}