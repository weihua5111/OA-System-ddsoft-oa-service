package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.application.filemanager.helper.FileOperationHelper;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.AsyncTaskRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 文件操作服务测试
 * 测试文件操作业务流程：创建、删除、移动、重命名等
 *
 * 开发时间：2026-09-09
 * 作者：chenweihua
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeFileOperationServiceTest {

    @Mock
    private FileManagerRepository fileManagerRepository;

    @Mock
    private FileAuthRepository authRepository;

    @Mock
    private FileRecycleRepository recycleRepository;

    @Mock
    private AsyncTaskRepository asyncTaskRepository;

    @Mock
    private FileOperationHelper fileOperationHelper;

    @Mock
    private FeFileManagerCacheService cacheService;

    // 20261005-chenweihua：P3-22 存储抽象——FeFileOperationService 新增文件存储端口依赖
    @Mock
    private FileStorage fileStorage;

    // 20261005-chenweihua：P3-23 领域事件——FeFileOperationService 新增事件发布器依赖
    @Mock
    private ApplicationEventPublisher eventPublisher;

    // 20261115-chenweihua：补齐构造器新增依赖（封面异步生成 + 物理去重引用释放）
    @Mock
    private FeFileCoverService fileCoverService;

    @Mock
    private StorageDedupService storageDedupService;

    @InjectMocks
    private FeFileOperationService feFileOperationService;

    private FileLibrary testFile;
    private FileAuth testAuth;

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

        // 创建测试权限对象（对齐当前 FileAuth：authObjId/authType + 细粒度权限位）
        testAuth = FileAuth.builder()
                .id(1L)
                .fileId(1L)
                .authType("user")
                .authObjId("user001")
                .authObjName("测试用户")
                .authObjType("user")
                .readAuth("1")
                .downAuth("1")
                .editAuth("1")
                .delAuth("1")
                .createAuth("1")
                .ownerAuth("1")
                .loggerAuth("1")
                .inheritFlag("0")
                .build();
    }

    /**
     * 测试创建文件夹
     */
    @Test
    void testCreateFolder() {
        // Given
        String folderName = "测试文件夹";
        Long parentId = 0L;
        String userId = "user001";
        String userName = "测试用户";

        when(fileOperationHelper.createFolder(folderName, parentId, userId, userName))
                .thenReturn(2L);

        // When
        Long result = feFileOperationService.createFolder(folderName, parentId, userId, userName);

        // Then
        assertEquals(2L, result);
        verify(fileOperationHelper, times(1)).createFolder(folderName, parentId, userId, userName);
    }

    /**
     * 测试保存文件
     */
    @Test
    void testSaveFile() {
        // Given
        FeFileUploadDTO dto = new FeFileUploadDTO(
                "local", "test.txt", 1024L, "txt", "txt",
                0L, null, "0", null, null, null);

        when(fileManagerRepository.save(any(FileLibrary.class))).thenReturn(testFile);
        when(fileOperationHelper.createOwnerAuth(anyLong(), anyString(), anyString())).thenReturn(testAuth);
        when(authRepository.save(any(FileAuth.class))).thenReturn(testAuth);

        // When
        Long result = feFileOperationService.saveFile(dto, "/test/test.txt", "/data/test.txt", "user001", "测试用户");

        // Then
        assertEquals(1L, result);
        verify(fileManagerRepository, times(1)).save(any(FileLibrary.class));
        verify(authRepository, times(1)).save(any(FileAuth.class));
        verify(cacheService, times(1)).cacheFileDetail(anyLong(), any());
    }

    /**
     * 测试移动文件到回收站
     */
    @Test
    void testMoveToRecycle() {
        // Given
        List<Long> fileIds = List.of(1L, 2L);
        when(fileManagerRepository.findById(1L)).thenReturn(Optional.of(testFile));
        when(fileManagerRepository.findById(2L)).thenReturn(Optional.of(testFile));

        // When
        boolean result = feFileOperationService.moveToRecycle(fileIds, "user001");

        // Then
        assertTrue(result);
        verify(fileManagerRepository, times(1)).batchUpdateRecycleFlag(fileIds, "1");
        verify(recycleRepository, times(2)).insert(any());
        verify(cacheService, times(2)).evictCache(anyLong());
    }

    /**
     * 测试从回收站还原文件
     */
    @Test
    void testRestoreFromRecycle() {
        // Given
        List<Long> fileIds = List.of(1L, 2L);

        // When
        boolean result = feFileOperationService.restoreFromRecycle(fileIds, "user001");

        // Then
        assertTrue(result);
        verify(fileManagerRepository, times(1)).batchUpdateRecycleFlag(fileIds, "0");
        verify(recycleRepository, times(2)).deleteByFileId(anyLong());
        verify(cacheService, times(2)).evictCache(anyLong());
    }

    /**
     * 测试彻底删除文件
     */
    @Test
    void testPermanentDelete() {
        // Given
        List<Long> fileIds = List.of(1L);
        when(fileManagerRepository.findById(1L)).thenReturn(Optional.of(testFile));

        // When
        boolean result = feFileOperationService.permanentDelete(fileIds, "user001");

        // Then
        assertTrue(result);
        verify(fileManagerRepository, times(1)).deleteById(1L);
        verify(recycleRepository, times(1)).deleteByFileId(1L);
        verify(cacheService, times(1)).evictCache(1L);
    }

    /**
     * 测试移动文件
     */
    @Test
    void testMoveFile() {
        // Given
        Long fileId = 1L;
        Long targetParentId = 2L;
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.of(testFile));
        // 20261115-chenweihua：P0-07 防环校验要求目标目录存在且为文件夹
        FileLibrary targetFolder = FileLibrary.builder()
                .id(targetParentId).fileName("target").fileType("folder").fileParentId(null).build();
        when(fileManagerRepository.findById(targetParentId)).thenReturn(Optional.of(targetFolder));

        // When
        boolean result = feFileOperationService.moveFile(fileId, targetParentId, "user001");

        // Then
        assertTrue(result);
        verify(fileManagerRepository, times(1)).update(any(FileLibrary.class));
        verify(cacheService, times(1)).evictCache(fileId);
    }

    /**
     * 测试重命名文件
     */
    @Test
    void testRenameFile() {
        // Given
        Long fileId = 1L;
        String newName = "new_test.txt";
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.of(testFile));

        // When
        boolean result = feFileOperationService.renameFile(fileId, newName, "user001");

        // Then
        assertTrue(result);
        verify(fileManagerRepository, times(1)).update(any(FileLibrary.class));
        verify(cacheService, times(1)).evictCache(fileId);
    }

    /**
     * 测试文件不存在时移动文件
     */
    @Test
    void testMoveFileWhenFileNotExists() {
        // Given
        Long fileId = 999L;
        Long targetParentId = 2L;
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.empty());

        // When
        boolean result = feFileOperationService.moveFile(fileId, targetParentId, "user001");

        // Then
        assertFalse(result);
        verify(fileManagerRepository, never()).update(any(FileLibrary.class));
        verify(cacheService, never()).evictCache(anyLong());
    }

    /**
     * 测试文件不存在时重命名文件
     */
    @Test
    void testRenameFileWhenFileNotExists() {
        // Given
        Long fileId = 999L;
        String newName = "new_test.txt";
        when(fileManagerRepository.findById(fileId)).thenReturn(Optional.empty());

        // When
        boolean result = feFileOperationService.renameFile(fileId, newName, "user001");

        // Then
        assertFalse(result);
        verify(fileManagerRepository, never()).update(any(FileLibrary.class));
        verify(cacheService, never()).evictCache(anyLong());
    }
}