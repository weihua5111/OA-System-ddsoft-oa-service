package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 文件查询服务测试
 * 测试文件查询业务流程：查询、列表、分页等
 *
 * 开发时间：2026-09-09
 * 作者：chenweihua
 */
@ExtendWith(MockitoExtension.class)
class FeFileQueryServiceTest {

    @Mock
    private FileManagerRepository fileManagerRepository;

    @Mock
    private FileRecycleRepository recycleRepository;

    @Mock
    private FeFileManagerCacheService cacheService;

    @InjectMocks
    private FeFileQueryService feFileQueryService;

    private FileLibrary testFile;

    @BeforeEach
    void setUp() {
        // 创建测试文件对象
        testFile = FileLibrary.builder()
                .id(1L)
                .fileName("test.txt")
                .fileSize(1024L)
                .fileType("txt")
                .fileSuffix("txt")
                .fileHref("/test/test.txt")
                .filePath("/data/test.txt")
                .fileParentId(0L)
                .fileFloor(0)
                .versionNum(1)
                .recycleFlag("0")
                .fileNum("FILE001")
                .libraryFlag("0")
                .delFlag("0")
                .createBy("user001")
                .createTime(LocalDateTime.now())
                .updateBy("user001")
                .updateTime(LocalDateTime.now())
                .build();
    }

    /**
     * 测试根据ID查询文件（缓存命中）
     */
    @Test
    void testFindByIdCacheHit() {
        // Given
        Long fileId = 1L;
        Map<String, Object> cachedData = new HashMap<>();
        cachedData.put("id", 1L);
        cachedData.put("fileName", "test.txt");

        when(cacheService.getCachedFileDetail(fileId)).thenReturn(cachedData);

        // When
        Map<String, Object> result = feFileQueryService.findById(fileId);

        // Then
        assertNotNull(result);
        assertEquals(1L, result.get("id"));
        assertEquals("test.txt", result.get("fileName"));
        verify(cacheService, times(1)).getCachedFileDetail(fileId);
        verify(fileManagerRepository, never()).findById(anyLong());
    }

    /**
     * 测试根据ID查询文件（缓存未命中）
     */
    @Test
    void testFindByIdCacheMiss() {
        // Given
        Long fileId = 1L;
        when(cacheService.getCachedFileDetail(fileId)).thenReturn(null);
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.of(testFile));

        // When
        Map<String, Object> result = feFileQueryService.findById(fileId);

        // Then
        assertNotNull(result);
        assertEquals(1L, result.get("id"));
        assertEquals("test.txt", result.get("fileName"));
        verify(cacheService, times(1)).getCachedFileDetail(fileId);
        verify(fileManagerRepository, times(1)).findById(fileId);
        verify(cacheService, times(1)).cacheFileDetail(eq(fileId), any());
    }

    /**
     * 测试根据ID查询文件（文件不存在）
     */
    @Test
    void testFindByIdFileNotExists() {
        // Given
        Long fileId = 999L;
        when(cacheService.getCachedFileDetail(fileId)).thenReturn(null);
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.empty());

        // When
        Map<String, Object> result = feFileQueryService.findById(fileId);

        // Then
        assertNull(result);
        verify(cacheService, times(1)).getCachedFileDetail(fileId);
        verify(fileManagerRepository, times(1)).findById(fileId);
        verify(cacheService, never()).cacheFileDetail(anyLong(), any());
    }

    /**
     * 测试查询根目录文件列表
     */
    @Test
    void testQueryRootDirectoryFiles() {
        // Given
        List<FileLibrary> files = List.of(testFile);
        when(fileManagerRepository.findByParentId(0L)).thenReturn(files);

        // When
        List<Map<String, Object>> result = feFileQueryService.queryByParentId(0L);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("test.txt", result.get(0).get("fileName"));
        verify(fileManagerRepository, times(1)).findByParentId(0L);
    }

    /**
     * 测试查询子目录文件列表
     */
    @Test
    void testQuerySubDirectoryFiles() {
        // Given
        Long parentId = 2L;
        List<FileLibrary> files = List.of(testFile);
        when(fileManagerRepository.findByParentId(parentId)).thenReturn(files);

        // When
        List<Map<String, Object>> result = feFileQueryService.queryByParentId(parentId);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(fileManagerRepository, times(1)).findByParentId(parentId);
    }

    /**
     * 测试查询空目录
     */
    @Test
    void testQueryEmptyDirectory() {
        // Given
        Long parentId = 3L;
        when(fileManagerRepository.findByParentId(parentId)).thenReturn(List.of());

        // When
        List<Map<String, Object>> result = feFileQueryService.queryByParentId(parentId);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(fileManagerRepository, times(1)).findByParentId(parentId);
    }

    /**
     * 测试查询回收站文件列表
     */
    @Test
    void testQueryRecycleFiles() {
        // Given
        String userId = "user001";
        List<Map<String, Object>> recycleFiles = List.of(
                Map.of("fileId", 1L, "fileName", "deleted.txt")
        );
        when(recycleRepository.selectRecycleListByUser(userId, 0, 20)).thenReturn(recycleFiles);

        // When
        List<Map<String, Object>> result = feFileQueryService.queryRecycleList(userId, 0, 20);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("deleted.txt", result.get(0).get("fileName"));
        verify(recycleRepository, times(1)).selectRecycleListByUser(userId, 0, 20);
    }

    /**
     * 测试查询回收站文件列表（分页）
     */
    @Test
    void testQueryRecycleFilesWithPagination() {
        // Given
        String userId = "user001";
        int page = 1;
        int pageSize = 10;
        List<Map<String, Object>> recycleFiles = List.of(
                Map.of("fileId", 1L, "fileName", "deleted1.txt"),
                Map.of("fileId", 2L, "fileName", "deleted2.txt")
        );
        when(recycleRepository.selectRecycleListByUser(userId, page, pageSize)).thenReturn(recycleFiles);

        // When
        List<Map<String, Object>> result = feFileQueryService.queryRecycleList(userId, page, pageSize);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        verify(recycleRepository, times(1)).selectRecycleListByUser(userId, page, pageSize);
    }

    /**
     * 测试搜索文件
     */
    @Test
    void testSearchFiles() {
        // Given
        String keyword = "test";
        String userId = "user001";
        List<FileLibrary> files = List.of(testFile);
        when(fileManagerRepository.searchByKeyword(keyword, userId)).thenReturn(files);

        // When
        List<Map<String, Object>> result = feFileQueryService.searchFiles(keyword, userId);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("test.txt", result.get(0).get("fileName"));
        verify(fileManagerRepository, times(1)).searchByKeyword(keyword, userId);
    }

    /**
     * 测试搜索文件（无结果）
     */
    @Test
    void testSearchFilesNoResults() {
        // Given
        String keyword = "nonexistent";
        String userId = "user001";
        when(fileManagerRepository.searchByKeyword(keyword, userId)).thenReturn(List.of());

        // When
        List<Map<String, Object>> result = feFileQueryService.searchFiles(keyword, userId);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(fileManagerRepository, times(1)).searchByKeyword(keyword, userId);
    }

    /**
     * 测试检查文件是否存在
     */
    @Test
    void testCheckFileExists() {
        // Given
        Long fileId = 1L;
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.of(testFile));

        // When
        boolean result = feFileQueryService.fileExists(fileId);

        // Then
        assertTrue(result);
        verify(fileManagerRepository, times(1)).findById(fileId);
    }

    /**
     * 测试检查文件不存在
     */
    @Test
    void testCheckFileNotExists() {
        // Given
        Long fileId = 999L;
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.empty());

        // When
        boolean result = feFileQueryService.fileExists(fileId);

        // Then
        assertFalse(result);
        verify(fileManagerRepository, times(1)).findById(fileId);
    }
}