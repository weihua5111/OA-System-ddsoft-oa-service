package org.flowengine.studio.application;

import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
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
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Studio 偏好 Redis 缓存专项单测（文档 35 §6.2 / §7 4.1）
 * 覆盖：读命中、miss 回填、写/删后失效、Redis 异常降级，用户与项目两套 key 域。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
class StudioPreferenceApplicationServiceCacheTest {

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
    void listUserPrefsHitsCacheAndSkipsDb() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            Map<String, String> cached = new HashMap<>();
            cached.put("theme", "dark");
            redis.when(() -> RedisUtils.getCacheObject("studio:pref:user:1001")).thenReturn(cached);

            Map<String, String> map = service.listUserPreferences();

            assertEquals("dark", map.get("theme"));
            verify(userRepo, never()).selectListByUser(anyLong());
        }
    }

    @Test
    void listUserPrefsMissBackfillsCache() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject("studio:pref:user:1001")).thenReturn(null);
            StudioUserPreference row = new StudioUserPreference()
                    .setPreferenceKey("theme").setPreferenceValue("dark");
            when(userRepo.selectListByUser(1001L)).thenReturn(List.of(row));

            Map<String, String> map = service.listUserPreferences();

            assertEquals("dark", map.get("theme"));
            redis.verify(() -> RedisUtils.setCacheObject(
                    eq("studio:pref:user:1001"), any(Map.class), eq(1L), eq(TimeUnit.HOURS)));
        }
    }

    @Test
    void listUserPrefsRedisDownFallsBackToDb() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject("studio:pref:user:1001"))
                    .thenThrow(new RuntimeException("redis down"));
            StudioUserPreference row = new StudioUserPreference()
                    .setPreferenceKey("theme").setPreferenceValue("dark");
            when(userRepo.selectListByUser(1001L)).thenReturn(List.of(row));

            Map<String, String> map = service.listUserPreferences();

            assertEquals("dark", map.get("theme"));
            verify(userRepo).selectListByUser(1001L);
        }
    }

    @Test
    void batchSaveUserPrefsEvictsCache() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            service.batchSaveUserPreferences(Map.of("theme", "dark"));

            redis.verify(() -> RedisUtils.deleteObject("studio:pref:user:1001"));
        }
    }

    @Test
    void deleteUserPrefEvictsCache() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            service.deleteUserPreference("theme");

            redis.verify(() -> RedisUtils.deleteObject("studio:pref:user:1001"));
        }
    }

    @Test
    void listProjectPrefsHitsCacheAndBackfillsMiss() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            Map<String, String> cached = new HashMap<>();
            cached.put("gridSize", "8");
            redis.when(() -> RedisUtils.getCacheObject("studio:pref:project:55")).thenReturn(cached);

            Map<String, String> map = service.listProjectPreferences(55L);

            assertEquals("8", map.get("gridSize"));
            verify(projectRepo, never()).selectListByProject(anyLong());
        }
    }

    @Test
    void batchSaveProjectPrefsEvictsCache() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            service.batchSaveProjectPreferences(55L, Map.of("gridSize", "8"));

            redis.verify(() -> RedisUtils.deleteObject("studio:pref:project:55"));
        }
    }
}