package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 「路径→文件ID」解析与按路径反查的行为锁定测试。
 *
 * <p>2026-12-12 M3 解除：AdminFileDeleteController.delToRecycle 的解析块与
 * AdminFileUploadController / OfficeFileDownloadController 的按路径反查
 * 原样下沉本服务（form 9ab1b4a62 口径）。解析语义断言自
 * AdminFileDeleteControllerBehaviorLockTest 逐字迁入：
 * 同 href 取首条（putIfAbsent，与单条 LIMIT 1 一致）、结果按入参路径顺序、
 * 回收站（recycleFlag=1）跳过、null 记录/null href 忽略、null 结果安全。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class FeFileQueryServiceFileLookupTest {

    @Mock
    private FileManagerRepository fileManagerRepository;
    @Mock
    private FileRecycleRepository recycleRepository;
    @Mock
    private FeFileManagerCacheService cacheService;
    @Mock
    private FileUserRecordRepository userRecordRepository;
    @Mock
    private FileShareRepository shareRepository;

    private FeFileQueryService queryService;

    @BeforeEach
    void setUp() {
        queryService = new FeFileQueryService(
                fileManagerRepository, recycleRepository, cacheService, userRecordRepository, shareRepository);
    }

    private static FileLibrary file(Long id, String href, String recycleFlag) {
        FileLibrary file = new FileLibrary();
        file.setId(id);
        file.setFileHref(href);
        file.setRecycleFlag(recycleFlag);
        return file;
    }

    // ==================== findDeletableIdsByHrefs ====================

    @Test
    void 路径转ID按入参顺序且同href取首条并跳过回收站() {
        when(fileManagerRepository.selectByFileHrefs(
                List.of("/c.txt", "/a.txt", "/b.txt", "/missing.txt"))).thenReturn(Arrays.asList(
                file(11L, "/a.txt", "0"),
                file(12L, "/a.txt", "0"),   // 同 href 第二条必须被忽略
                file(21L, "/b.txt", "1"),   // 已在回收站必须被跳过
                file(31L, "/c.txt", null),  // recycleFlag 为 null 视为可删
                null,                        // null 记录忽略
                file(41L, null, "0")));      // null href 忽略

        List<Long> ids = queryService.findDeletableIdsByHrefs(
                List.of("/c.txt", "/a.txt", "/b.txt", "/missing.txt"));

        assertEquals(List.of(31L, 11L), ids);
    }

    @Test
    void 仓储返回null时得到空列表() {
        when(fileManagerRepository.selectByFileHrefs(List.of("/a.txt"))).thenReturn(null);
        assertTrue(queryService.findDeletableIdsByHrefs(List.of("/a.txt")).isEmpty());
    }

    @Test
    void 仓储返回空列表时得到空列表() {
        when(fileManagerRepository.selectByFileHrefs(List.of("/a.txt"))).thenReturn(List.of());
        assertTrue(queryService.findDeletableIdsByHrefs(List.of("/a.txt")).isEmpty());
    }

    @Test
    void 全部在回收站时得到空列表() {
        when(fileManagerRepository.selectByFileHrefs(List.of("/b.txt")))
                .thenReturn(List.of(file(21L, "/b.txt", "1")));
        assertTrue(queryService.findDeletableIdsByHrefs(List.of("/b.txt")).isEmpty());
    }

    @Test
    void 仓储异常原样上抛由控制器统一接住() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(fileManagerRepository.selectByFileHrefs(List.of("/a.txt"))).thenThrow(boom);
        assertSame(boom, assertThrows(IllegalStateException.class,
                () -> queryService.findDeletableIdsByHrefs(List.of("/a.txt"))));
    }

    // ==================== findLatestByFileHref / findLatestByFilePath ====================

    @Test
    void 按href反查最新记录透传参数与结果() {
        FileLibrary file = file(7L, "/a.txt", "0");
        when(fileManagerRepository.selectLatestByFileHref("/a.txt")).thenReturn(Optional.of(file));
        assertSame(file, queryService.findLatestByFileHref("/a.txt"));
        verify(fileManagerRepository).selectLatestByFileHref("/a.txt");
    }

    @Test
    void 按href反查未命中返回null保持Mapper空值语义() {
        when(fileManagerRepository.selectLatestByFileHref("/a.txt")).thenReturn(Optional.empty());
        assertNull(queryService.findLatestByFileHref("/a.txt"));
    }

    @Test
    void 按物理路径反查最新记录透传参数与结果() {
        FileLibrary file = file(7L, "/a.txt", "0");
        when(fileManagerRepository.selectLatestByFilePath("D:/store/a.txt")).thenReturn(Optional.of(file));
        assertSame(file, queryService.findLatestByFilePath("D:/store/a.txt"));
        verify(fileManagerRepository).selectLatestByFilePath("D:/store/a.txt");
    }

    @Test
    void 按物理路径反查未命中返回null保持Mapper空值语义() {
        when(fileManagerRepository.selectLatestByFilePath("D:/store/a.txt")).thenReturn(Optional.empty());
        assertNull(queryService.findLatestByFilePath("D:/store/a.txt"));
    }
}