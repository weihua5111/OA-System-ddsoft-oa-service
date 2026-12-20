package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioProjectPreference;
import org.flowengine.studio.domain.model.entity.StudioUserPreference;
import org.flowengine.studio.domain.repository.StudioProjectPreferenceRepository;
import org.flowengine.studio.domain.repository.StudioUserPreferenceRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Studio 偏好应用服务单测
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioPreferenceApplicationServiceTest {

    @Mock
    private StudioUserPreferenceRepository userRepo;
    @Mock
    private StudioProjectPreferenceRepository projectRepo;
    @Mock
    private StudioAccessGuard studioAccessGuard;

    private StudioPreferenceApplicationService service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(1001L);
        service = new StudioPreferenceApplicationService(userRepo, projectRepo, studioAccessGuard);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    void listUserPreferencesMapsRowsToKeyValue() {
        StudioUserPreference row = new StudioUserPreference()
                .setPreferenceKey("theme").setPreferenceValue("{\"mode\":\"dark\"}");
        when(userRepo.selectListByUser(1001L)).thenReturn(List.of(row));

        Map<String, String> map = service.listUserPreferences();

        assertEquals(1, map.size());
        assertEquals("{\"mode\":\"dark\"}", map.get("theme"));
        verify(userRepo).selectListByUser(1001L);
    }

    @Test
    void batchSaveSavesNewPref() {
        // 原子 upsert：无论键是否存在，一律一次批量 save 完成插/更
        service.batchSaveUserPreferences(Map.of("theme", "dark"));

        verify(userRepo).saveBatch(argThat(rows -> {
            if (rows.size() != 1) {
                return false;
            }
            StudioUserPreference e = rows.get(0);
            return e.getUserId() == 1001L && "theme".equals(e.getPreferenceKey())
                    && "dark".equals(e.getPreferenceValue())
                    && "0".equals(e.getDelFlag())
                    && "1001".equals(e.getCreateBy())
                    && "1001".equals(e.getUpdateBy());
        }));
    }

    @Test
    void batchSaveDeletesWhenValueNull() {
        // Map.of 不允许 null 值，删除语义必须用 HashMap 承载 value=null 的入参
        Map<String, String> payload = new HashMap<>();
        payload.put("theme", null);
        service.batchSaveUserPreferences(payload);

        verify(userRepo).deleteByUserAndKey(1001L, "theme");
        verify(userRepo, never()).saveBatch(any());
    }

    @Test
    void batchSaveRejectsOversizedValue() {
        String big = "x".repeat(16 * 1024 + 1);
        assertThrows(ServiceException.class,
                () -> service.batchSaveUserPreferences(Map.of("theme", big)));
        verify(userRepo, never()).saveBatch(any());
    }

    @Test
    void batchSaveRejectsTooManyKeys() {
        Map<String, String> payload = new HashMap<>();
        for (int i = 0; i <= 100; i++) {
            payload.put("key" + i, "v");
        }
        assertThrows(ServiceException.class,
                () -> service.batchSaveUserPreferences(payload));
        verify(userRepo, never()).saveBatch(any());
        verify(userRepo, never()).deleteByUserAndKey(anyLong(), anyString());
    }

    @Test
    void batchSaveRejectsBlankKeyBeforeTouchingOtherKeys() {
        // 先全量校验再落库：非法键不能让同批其他键的删除/写入先发生
        Map<String, String> payload = new HashMap<>();
        payload.put("theme", null);
        payload.put(" ", "v");
        assertThrows(ServiceException.class,
                () -> service.batchSaveUserPreferences(payload));
        verify(userRepo, never()).deleteByUserAndKey(anyLong(), anyString());
        verify(userRepo, never()).saveBatch(any());
    }

    @Test
    void batchSaveCollapsesDuplicateNormalizedKeys() {
        // "theme" 与 " theme " 归一化后同键：多值 upsert 不允许同批重复键，必须只写一行。
        // 胜出值取决于入参 Map 的迭代顺序（与改动前逐键覆盖的口径一致），这里只断言不变量。
        Map<String, String> payload = new HashMap<>();
        payload.put("theme", "first");
        payload.put(" theme ", "second");
        service.batchSaveUserPreferences(payload);

        verify(userRepo).saveBatch(argThat(rows ->
                rows.size() == 1 && "theme".equals(rows.get(0).getPreferenceKey())));
    }

    @Test
    void deleteUserPreferenceDelegates() {
        service.deleteUserPreference("theme");
        verify(userRepo).deleteByUserAndKey(1001L, "theme");
    }

    @Test
    void listProjectPreferencesMapsRows() {
        StudioProjectPreference row = new StudioProjectPreference()
                .setPreferenceKey("gridSize").setPreferenceValue("8");
        when(projectRepo.selectListByProject(55L)).thenReturn(List.of(row));

        Map<String, String> map = service.listProjectPreferences(55L);

        assertEquals("8", map.get("gridSize"));
        verify(projectRepo).selectListByProject(55L);
    }

    @Test
    void batchSaveProjectSavesPref() {
        service.batchSaveProjectPreferences(55L, Map.of("gridSize", "8"));

        verify(projectRepo).saveBatch(argThat(rows -> {
            if (rows.size() != 1) {
                return false;
            }
            StudioProjectPreference e = rows.get(0);
            return e.getProjectId() == 55L && "gridSize".equals(e.getPreferenceKey())
                    && "8".equals(e.getPreferenceValue())
                    && "0".equals(e.getDelFlag());
        }));
    }

    @Test
    void batchSaveProjectDeletesWhenValueNull() {
        // Map.of 不允许 null 值，删除语义必须用 HashMap 承载 value=null 的入参
        Map<String, String> payload = new HashMap<>();
        payload.put("gridSize", null);
        service.batchSaveProjectPreferences(55L, payload);
        verify(projectRepo).deleteByProjectAndKey(55L, "gridSize");
    }

    @Test
    void batchSaveProjectRejectsOversizedValue() {
        String big = "x".repeat(16 * 1024 + 1);
        assertThrows(ServiceException.class,
                () -> service.batchSaveProjectPreferences(55L, Map.of("gridSize", big)));
        verify(projectRepo, never()).saveBatch(any());
    }

    @Test
    void listProjectRejectsNullProjectId() {
        assertThrows(ServiceException.class, () -> service.listProjectPreferences(null));
    }

    @Test
    void blankKeyRejected() {
        assertThrows(ServiceException.class, () -> service.batchSaveUserPreferences(Map.of(" ", "v")));
    }
}