package org.flowengine.studio.application;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-S6 双轨回归：传统 UI 保存入口（updateByPatch）与 AI Action 入口（patchOwned）
 * 对同一页面、同一补丁执行结果、落库内容、操作者与版本递增保持一致。
 */
@Tag("local")
class StudioS6DualTrackTest {

    private static final String TENANT = "000001";

    private StudioPageRepository pageRepository;
    private StudioPageApplicationService service;
    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;

    @BeforeEach
    void setUp() {
        pageRepository = mock(StudioPageRepository.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioPreviewCacheInvalidator invalidator = mock(StudioPreviewCacheInvalidator.class);
        service = new StudioPageApplicationService(pageRepository, mock(StudioEventRepository.class),
                mock(StudioVariableRepository.class), guard, invalidator, mock(StudioProjectRepository.class),
                mock(StudioCanvasRepository.class), mock(StudioCollabRepository.class));
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::isAdmin).thenReturn(false);

        StudioPage existing = new StudioPage().setId(11L).setProjectId(7L).setRevision(3)
                .setContent("{\"nodes\":[{\"id\":\"n1\",\"type\":\"TEXT\",\"name\":\"原节点\","
                        + "\"left\":0,\"top\":0,\"width\":100,\"height\":32,\"rotate\":0,\"props\":{\"text\":\"旧\"}}]}");
        when(pageRepository.selectById(11L)).thenReturn(existing);
        when(pageRepository.updateWithRevision(any(StudioPage.class))).thenReturn(1);
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
    }

    @Test
    void legacyPagePatchAndAiActionPatchProduceIdenticalWrite() {
        String upsert = "{\"id\":\"n1\",\"type\":\"TEXT\",\"name\":\"新节点\",\"left\":10,\"top\":20,"
                + "\"width\":120,\"height\":40,\"rotate\":0,\"props\":{\"text\":\"新\"}}";
        Map<String, Object> upsertMap = Map.of("id", "n1", "type", "TEXT", "name", "新节点", "left", 10,
                "top", 20, "width", 120, "height", 40, "rotate", 0, "props", Map.of("text", "新"));
        Map<String, Object> view = Map.of("x", 1, "y", 2, "zoom", 1);

        int legacyRevision = service.updateByPatch(11L, 3, List.of(upsert), Set.of(), "{\"x\":1,\"y\":2,\"zoom\":1}");
        int aiRevision = service.patchOwned(TENANT, 1001L, false, 11L, 3, List.of(upsertMap), List.of(), view);

        assertEquals(4, legacyRevision);
        assertEquals(legacyRevision, aiRevision);
        ArgumentCaptor<StudioPage> captor = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository, times(2)).updateWithRevision(captor.capture());
        StudioPage legacyWrite = captor.getAllValues().get(0);
        StudioPage aiWrite = captor.getAllValues().get(1);
        assertEquals(legacyWrite.getId(), aiWrite.getId());
        assertEquals(legacyWrite.getRevision(), aiWrite.getRevision());
        try {
            com.fasterxml.jackson.databind.ObjectMapper json = new com.fasterxml.jackson.databind.ObjectMapper();
            assertEquals(json.readTree(legacyWrite.getContent()), json.readTree(aiWrite.getContent()));
        } catch (Exception e) {
            throw new AssertionError("双轨保存内容不是合法 JSON", e);
        }
        assertEquals("1001", legacyWrite.getUpdateBy());
        assertEquals(legacyWrite.getUpdateBy(), aiWrite.getUpdateBy());
        assertEquals(true, aiWrite.getContent().contains("新节点"));
    }
}