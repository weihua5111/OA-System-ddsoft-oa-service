package org.flowengine.form.application.form.service;

import org.flowengine.form.domain.model.aggregate.App;
import org.flowengine.form.domain.repository.AppRepository;
import org.flowengine.form.domain.repository.AppClassifyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 应用应用服务测试
 * 测试应用业务流程：查询、分页、角标统计等
 *
 * @author 陈伟华
 * @since 2026-09-07
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AppApplicationServiceTest {

    @Mock
    private AppRepository appRepository;

    @Mock
    private AppClassifyRepository appClassifyRepository;

    @InjectMocks
    private AppApplicationService appApplicationService;

    private App testApp;

    @BeforeEach
    void setUp() {
        // 创建测试应用对象
        testApp = new App();
        testApp.setId("app001");
        testApp.setAppName("测试应用");
        testApp.setAppGroup("OA");
        testApp.setAppShowStatus(1);
        testApp.setLinkType("bussProcess");
        testApp.setBusFlowId("flow001");
    }

    /**
     * 测试根据ID列表查询应用
     */
    @Test
    void testFindByIds_Success() {
        // Arrange
        List<String> ids = Arrays.asList("app001", "app002");
        when(appRepository.findByIds(ids)).thenReturn(Arrays.asList(testApp));

        // Act
        List<Map<String, Object>> result = appApplicationService.findByIds(ids);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("测试应用", result.get(0).get("appName"));
        verify(appRepository, times(1)).findByIds(ids);
    }

    /**
     * 测试根据空ID列表查询应用
     */
    @Test
    void testFindByIds_EmptyIds() {
        // Act
        List<Map<String, Object>> result = appApplicationService.findByIds(null);

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(appRepository, never()).findByIds(any());
    }

    /**
     * 测试查询应用列表
     */
    @Test
    void testFindList_Success() {
        // Arrange
        when(appRepository.findByCondition("测试应用", "OA", 1, "createTime"))
                .thenReturn(Arrays.asList(testApp));

        // Act
        List<Map<String, Object>> result = appApplicationService.findList(
                "测试应用", "OA", 1, "createTime");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(appRepository, times(1)).findByCondition(
                "测试应用", "OA", 1, "createTime");
    }

    /**
     * 测试分页查询应用
     */
    @Test
    void testFindPage_Success() {
        // Arrange
        when(appRepository.findPage(anyString(), anyString(), anyInt(),
                anyString(), anyString(), isNull(), isNull(), isNull(), isNull(),
                anyString(), anyInt(), anyInt()))
                .thenReturn(Arrays.asList(testApp));
        when(appRepository.countByCondition(anyString(), anyString(), anyInt(),
                anyString(), anyString(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);

        // Act
        Map<String, Object> result = appApplicationService.findPage(
                "测试应用", "OA", 1, "portal", "enterprise", 1, 10, "createTime");

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.get("totalCount"));
        assertEquals(1, result.get("pageNo"));
        assertEquals(10, result.get("pageSize"));
        assertNotNull(result.get("data"));
    }

    /**
     * 测试获取带角标的应用列表
     */
    @Test
    void testFindSubscriptAppList_Success() {
        // Arrange
        testApp.setNum(0);
        when(appRepository.findByCondition(anyString(), anyString(), eq(1), anyString()))
                .thenReturn(Arrays.asList(testApp));

        // Act
        Map<String, Object> result = appApplicationService.findSubscriptAppList(
                "app001", "测试应用", "OA", "portal", "createTime", "user001");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.get("totalCount"));
        assertNotNull(result.get("data"));
    }

    /**
     * 测试获取批量角标数量
     */
    @Test
    void testGetBatchBadgeCount_Success() {
        // Arrange
        when(appRepository.findByIds(anyList())).thenReturn(Arrays.asList(testApp));

        // Act
        Map<String, Integer> result = appApplicationService.getBatchBadgeCount(
                "app001,app002", "user001");

        // Assert
        assertNotNull(result);
        verify(appRepository, times(1)).findByIds(anyList());
    }

    /**
     * 测试获取批量角标数量 - 空应用ID
     */
    @Test
    void testGetBatchBadgeCount_EmptyAppIds() {
        // Act
        Map<String, Integer> result = appApplicationService.getBatchBadgeCount("", "user001");

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(appRepository, never()).findByIds(anyList());
    }
}