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
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 文件查询服务测试
 * 覆盖 20261005-P1 改造：
 *   - 分页下沉 SQL：root/children 走 selectXxxPage/selectXxxCount，total 为 SQL count 口径
 *   - 浏览计数节流：findById 缓存未命中路径同窗口内只递增一次浏览数
 *   - 缩略图地址：图片文件附加 thumbHref（走缩略图端点），非图片不附加
 *
 * @author chenweihua
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeFileQueryServiceTest {

    @Mock
    private FileManagerRepository fileManagerRepository;

    @Mock
    private FileRecycleRepository recycleRepository;

    @Mock
    private FeFileManagerCacheService cacheService;

    // 20261026-chenweihua：侧栏计数依赖的两个仓储，构造器新增参数后测试需补齐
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

    /** 构造文件夹类型的文件记录（folder 类型不触发物理文件检测，仅测分页切片逻辑） */
    private List<Map<String, Object>> buildFolderList(int count) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", (long) i);
            map.put("fileName", "folder-" + i);
            map.put("fileType", "folder");
            map.put("fileParentId", null);
            map.put("recycleFlag", "0");
            list.add(map);
        }
        return list;
    }

    // ==================== P1-1 分页下沉 SQL：findRootFiles ====================

    @Test
    void findRootFilesPaged_shouldUseSqlPageAndCount() {
        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(25);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 10, 10))
            .thenReturn(buildFolderListFrom(11, 10));

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 2, 10);

        verify(fileManagerRepository).selectRootFilesPage("1001", "0", 10, 10);
        verify(fileManagerRepository, never()).selectRootFiles("1001", "0");
        assertEquals(25, ((Number) result.get("total")).intValue());
        assertEquals(2, ((Number) result.get("pageNo")).intValue());
        assertEquals(10, ((Number) result.get("pageSize")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertEquals(10, list.size());
        assertEquals(11L, ((Number) ((Map<?, ?>) list.get(0)).get("id")).longValue());
        assertEquals(20L, ((Number) ((Map<?, ?>) list.get(9)).get("id")).longValue());
    }

    @Test
    void findRootFilesPaged_lastPageShouldReturnRemainder() {
        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(25);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 20, 10))
            .thenReturn(buildFolderListFrom(21, 5));

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 3, 10);

        assertEquals(25, ((Number) result.get("total")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertEquals(5, list.size());
        assertEquals(21L, ((Number) ((Map<?, ?>) list.get(0)).get("id")).longValue());
        assertEquals(25L, ((Number) ((Map<?, ?>) list.get(4)).get("id")).longValue());
    }

    @Test
    void findRootFilesPaged_outOfRangePageShouldReturnEmptyList() {
        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(25);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 980, 10))
            .thenReturn(new ArrayList<>());

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 99, 10);

        assertEquals(25, ((Number) result.get("total")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertTrue(list.isEmpty());
    }

    @Test
    void findRootFilesPaged_emptySourceShouldReturnEmpty() {
        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(0);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 0, 20))
            .thenReturn(new ArrayList<>());

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 1, 20);

        assertEquals(0, ((Number) result.get("total")).intValue());
        assertTrue(((List<?>) result.get("list")).isEmpty());
    }

    // ==================== P1-1 分页下沉 SQL：findChildFiles ====================

    @Test
    void findChildFilesPaged_shouldUseSqlPageAndCount() {
        when(fileManagerRepository.selectChildFilesCount(5L, "1001", "0")).thenReturn(3);
        when(fileManagerRepository.selectChildFilesPage(5L, "1001", "0", 0, 20))
            .thenReturn(buildFolderListFrom(1, 3));

        Map<String, Object> result = queryService.findChildFiles(5L, "1001", "0", 1, 20);

        verify(fileManagerRepository).selectChildFilesPage(5L, "1001", "0", 0, 20);
        verify(fileManagerRepository, never()).selectChildFiles(5L, "1001", "0");
        assertEquals(3, ((Number) result.get("total")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertEquals(3, list.size());
    }

    // ==================== P1-2 浏览计数节流：findById ====================

    private FileLibrary buildFileLibrary(Long id) {
        FileLibrary lib = new FileLibrary();
        lib.setId(id);
        lib.setFileName("file-" + id);
        lib.setFileType("file");
        lib.setFileSuffix("txt");
        lib.setRecycleFlag("0");
        lib.setDelFlag("0");
        return lib;
    }

    @Test
    void findById_cacheMissFirstAccess_shouldIncrementBrowseCount() {
        when(fileManagerRepository.findById(100L)).thenReturn(Optional.of(buildFileLibrary(100L)));
        // 窗口内首次访问：拿到节流槽，允许真实计数
        when(cacheService.tryAcquireBrowseCountSlot(100L, 600)).thenReturn(true);

        Map<String, Object> result = queryService.findById(100L);

        assertNotNull(result);
        verify(fileManagerRepository, times(1)).incrementBrowseCount(100L);
        verify(cacheService, times(1)).tryAcquireBrowseCountSlot(100L, 600);
        verify(cacheService, times(1)).cacheFileDetail(eq(100L), any());
    }

    @Test
    void findById_cacheMissThrottled_shouldSkipIncrementBrowseCount() {
        when(fileManagerRepository.findById(100L)).thenReturn(Optional.of(buildFileLibrary(100L)));
        // 窗口内已计过数：节流槽被占用，不再写库
        when(cacheService.tryAcquireBrowseCountSlot(100L, 600)).thenReturn(false);

        Map<String, Object> result = queryService.findById(100L);

        assertNotNull(result);
        verify(fileManagerRepository, never()).incrementBrowseCount(anyLong());
        verify(cacheService, times(1)).tryAcquireBrowseCountSlot(100L, 600);
        verify(cacheService, times(1)).cacheFileDetail(eq(100L), any());
    }

    @Test
    void findById_notFound_shouldNotTouchBrowseCount() {
        when(fileManagerRepository.findById(999L)).thenReturn(Optional.empty());

        Map<String, Object> result = queryService.findById(999L);

        assertNull(result);
        verify(fileManagerRepository, never()).incrementBrowseCount(anyLong());
        verify(cacheService, never()).tryAcquireBrowseCountSlot(anyLong(), anyLong());
    }

    /** 从 fromId 开始连续 count 条的文件夹记录 */
    private List<Map<String, Object>> buildFolderListFrom(int fromId, int count) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long id = fromId + i;
            Map<String, Object> map = new HashMap<>();
            map.put("id", id);
            map.put("fileName", "folder-" + id);
            map.put("fileType", "folder");
            map.put("fileParentId", null);
            map.put("recycleFlag", "0");
            list.add(map);
        }
        return list;
    }

    // ==================== P1-3 缩略图地址：thumbHref ====================

    /** 构造文件类型的记录（fileType=file 触发物理文件检测，须静态 mock FileExistsUtils） */
    private List<Map<String, Object>> buildFileRows(List<Long> ids, List<String> suffixes) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", ids.get(i));
            map.put("fileName", "file-" + ids.get(i) + "." + suffixes.get(i));
            map.put("fileType", "file");
            map.put("fileSuffix", suffixes.get(i));
            map.put("fileParentId", null);
            map.put("recycleFlag", "0");
            map.put("filePath", "/tmp/flowengine/file/" + ids.get(i) + "." + suffixes.get(i));
            map.put("fileHref", "/fe/file-manager/download/" + ids.get(i));
            list.add(map);
        }
        return list;
    }

    /** 静态 mock FileExistsUtils：仅替换 physicalFileExists，其余静态方法保持真实调用 */
    private MockedStatic<FileExistsUtils> mockFileExistsUtils(boolean exists) {
        MockedStatic<FileExistsUtils> mocked = mockStatic(FileExistsUtils.class);
        mocked.when(() -> FileExistsUtils.physicalFileExists(anyString(), anyString())).thenReturn(exists);
        // fieldValue/resolvePhysicalPath 等保持原实现，避免 mockStatic 默认值污染字段读取
        mocked.when(() -> FileExistsUtils.fieldValue(any(), any(), any())).thenCallRealMethod();
        mocked.when(() -> FileExistsUtils.resolvePhysicalPath(any(), any())).thenCallRealMethod();
        return mocked;
    }

    @Test
    void findRootFilesPaged_imageFile_shouldAttachThumbHref() {
        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(1);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 0, 20))
            .thenReturn(buildFileRows(List.of(301L), List.of("jpg")));

        try (MockedStatic<FileExistsUtils> mocked = mockFileExistsUtils(true)) {
            Map<String, Object> result = queryService.findRootFiles("1001", "0", 1, 20);

            List<?> list = (List<?>) result.get("list");
            assertEquals(1, list.size());
            Map<?, ?> row = (Map<?, ?>) list.get(0);
            // 图片文件必须带缩略图 URL（P1-3：列表缩略展示不拉原图）
            assertEquals("/fe/file-manager/thumbnail/301", row.get("thumbHref"));
            assertEquals(Boolean.TRUE, row.get("fileExists"));
        }
        verify(fileManagerRepository, times(1)).selectRootFilesPage("1001", "0", 0, 20);
    }

    @Test
    void findRootFilesPaged_nonImageFile_shouldNotAttachThumbHref() {
        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(1);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 0, 20))
            .thenReturn(buildFileRows(List.of(302L), List.of("pdf")));

        try (MockedStatic<FileExistsUtils> mocked = mockFileExistsUtils(true)) {
            Map<String, Object> result = queryService.findRootFiles("1001", "0", 1, 20);

            List<?> list = (List<?>) result.get("list");
            assertEquals(1, list.size());
            Map<?, ?> row = (Map<?, ?>) list.get(0);
            assertNull(row.get("thumbHref"));
            assertEquals(Boolean.TRUE, row.get("fileExists"));
        }
    }

    @Test
    void findRootFilesPaged_mixedImageAndDir_shouldOnlyAttachImageThumbHref() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(buildFolderListFrom(401, 1).get(0)); // folder 不检测物理文件
        rows.add(buildFileRows(List.of(402L), List.of("png")).get(0));

        when(fileManagerRepository.selectRootFilesCount("1001", "0")).thenReturn(2);
        when(fileManagerRepository.selectRootFilesPage("1001", "0", 0, 20)).thenReturn(rows);

        try (MockedStatic<FileExistsUtils> mocked = mockFileExistsUtils(true)) {
            Map<String, Object> result = queryService.findRootFiles("1001", "0", 1, 20);

            List<?> list = (List<?>) result.get("list");
            assertEquals(2, list.size());
            // 文件夹不附加 thumbHref
            assertNull(((Map<?, ?>) list.get(0)).get("thumbHref"));
            // 图片文件附加 thumbHref
            assertEquals("/fe/file-manager/thumbnail/402", ((Map<?, ?>) list.get(1)).get("thumbHref"));
        }
    }
}