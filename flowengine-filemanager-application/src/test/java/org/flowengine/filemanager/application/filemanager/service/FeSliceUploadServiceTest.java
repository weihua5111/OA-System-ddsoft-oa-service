package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.application.filemanager.helper.FileOperationHelper;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 分片上传服务测试
 * 覆盖：秒传校验（P1-2 修复：md5 按 file_md5 + create_by 精确查询，不再误传 fileType 参数位）
 *
 * 开发时间：2026-10-05
 * 作者：chenweihua
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeSliceUploadServiceTest {

    private static final String TEST_MD5 = "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4";
    private static final String TEST_USER_ID = "user_001";

    @Mock
    private FileManagerRepository fileManagerRepository;

    @Mock
    private FileUploadSliceRepository sliceRepository;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private SetOperations<String, Object> setOperations;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private PlatformTransactionManager transactionManager;

    @Mock
    private FileStorage fileStorage;

    @Mock
    private FileOperationHelper fileOperationHelper;

    @Mock
    private FeFileCoverService fileCoverService;

    @Mock
    private org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository authRepository;

    @Mock
    private FileQuotaService fileQuotaService;

    @Mock
    private StorageDedupService storageDedupService;

    @Mock
    private DlpScanService dlpScanService;

    @InjectMocks
    private FeSliceUploadService feSliceUploadService;

    private List<Map<String, Object>> buildHitRow(Long fileId) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", fileId);
        row.put("fileName", "same.bin");
        row.put("fileSize", 1024L);
        row.put("filePath", "/tmp/flowengine/file/existing.bin");
        row.put("fileMd5", TEST_MD5);
        return new ArrayList<>(List.of(row));
    }

    @BeforeEach
    void setUp() {
        feSliceUploadService = new FeSliceUploadService(
                fileManagerRepository, sliceRepository, redisTemplate, transactionManager, fileStorage, fileOperationHelper, fileCoverService,
                authRepository, fileQuotaService, storageDedupService, dlpScanService);
    }

    /**
     * RedisTemplate 的 opsForSet/opsForValue 返回类型为接口（K/V 泛型），默认 mock 返回 null，
     * 链式调用会 NPE。在真正使用 Redis 的测试内按需绑定，避免全局 stub 触发 UnnecessaryStubbing。
     */
    private void bindRedisSetOps() {
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
    }

    private void bindRedisValueOps() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void checkQuickUpload_whenMd5Matches_shouldReturnQuickUpload() {
        // 命中：同 md5 且同创建者的文件存在
        when(fileManagerRepository.selectFileByMd5(TEST_MD5, TEST_USER_ID))
                .thenReturn(buildHitRow(42L));

        FeSliceUploadService.QuickUploadResult result =
                feSliceUploadService.checkQuickUpload("same.bin", 1024L, TEST_MD5, 9L, TEST_USER_ID);

        assertTrue(result.quickUpload);
        assertTrue(result.success);
        assertTrue(result.fileId == 42L);
        // 关键断言：秒传查询必须走新的 md5 专用查询，而不是把 md5 误传 fileType 的旧查询
        verify(fileManagerRepository).selectFileByMd5(TEST_MD5, TEST_USER_ID);
        verify(fileManagerRepository, never()).selectFileList(
                any(), any(), any(), any(), any(), any(), anyInt(), anyInt());
    }

    @Test
    void checkQuickUpload_whenMd5NotExists_shouldRequireSliceUpload() {
        when(fileManagerRepository.selectFileByMd5(TEST_MD5, TEST_USER_ID))
                .thenReturn(new ArrayList<>());

        FeSliceUploadService.QuickUploadResult result =
                feSliceUploadService.checkQuickUpload("new.bin", 2048L, TEST_MD5, null, TEST_USER_ID);

        assertFalse(result.quickUpload);
        assertTrue(result.success);
        verify(fileManagerRepository).selectFileByMd5(TEST_MD5, TEST_USER_ID);
    }

    @Test
    void checkQuickUpload_whenNoRow_shouldNotReturnNull() {
        when(fileManagerRepository.selectFileByMd5(TEST_MD5, TEST_USER_ID))
                .thenReturn(null);

        FeSliceUploadService.QuickUploadResult result =
                feSliceUploadService.checkQuickUpload("new.bin", 2048L, TEST_MD5, null, TEST_USER_ID);

        assertFalse(result.quickUpload);
        verify(fileManagerRepository).selectFileByMd5(TEST_MD5, TEST_USER_ID);
    }

    // ==================== Redis Set 分片集合（20261005-chenweihua 原子化改造） ====================

    @Test
    void getUploadedSlices_whenRedisSetNotEmpty_shouldReadAtomically() {
        // SMEMBERS 命中：直接从 Redis Set 原子返回，不触碰 DB
        String uploadId = "upload-001";
        bindRedisSetOps();
        when(setOperations.members("file:slice:set:" + uploadId)).thenReturn(
                (Set) new HashSet<>(Set.of(1, 3, 5)));

        Set<Integer> result = feSliceUploadService.getUploadedSlices(uploadId);

        assertEquals(Set.of(1, 3, 5), result);
        verify(setOperations).members("file:slice:set:" + uploadId);
        verify(sliceRepository, never()).findByUploadId(anyString());
    }

    @Test
    void getUploadedSlices_whenRedisSetEmpty_shouldFallbackDbFilterActiveAndBackfill() {
        // Set 为空/丢失 → 回退 DB 只取 status=1 的有效分片，并回填 Set 供后续 SMEMBERS 直达
        String uploadId = "upload-002";
        bindRedisSetOps();
        when(setOperations.members("file:slice:set:" + uploadId)).thenReturn(new HashSet<>());

        List<FileUploadSlice> dbSlices = new ArrayList<>();
        dbSlices.add(buildSlice(0, "1"));
        dbSlices.add(buildSlice(1, "2")); // 已合并/取消（status!=1），不应计入
        dbSlices.add(buildSlice(2, "1"));
        when(sliceRepository.findByUploadId(uploadId)).thenReturn(dbSlices);
        when(setOperations.add(eq("file:slice:set:" + uploadId), any()))
                .thenReturn(1L);

        Set<Integer> result = feSliceUploadService.getUploadedSlices(uploadId);

        assertEquals(Set.of(0, 2), result);
        // 回填 Set：只回填有效分片
        verify(setOperations).add("file:slice:set:" + uploadId, 0);
        verify(setOperations).add("file:slice:set:" + uploadId, 2);
        verify(setOperations, never()).add(eq("file:slice:set:" + uploadId), eq(1));
    }

    @Test
    void getUploadedSlices_whenDbEmpty_shouldReturnEmptySet() {
        String uploadId = "upload-003";
        bindRedisSetOps();
        when(setOperations.members("file:slice:set:" + uploadId)).thenReturn(new HashSet<>());
        when(sliceRepository.findByUploadId(uploadId)).thenReturn(null);

        Set<Integer> result = feSliceUploadService.getUploadedSlices(uploadId);

        assertTrue(result.isEmpty());
    }

    @Test
    void uploadSlice_shouldRecordToRedisSetAtomically() throws IOException {
        // 核心回归：分片记录改为 SADD 原子写入 + SCARD 实时统计，杜绝 read-modify-write 覆盖竞态
        String uploadId = "upload-004";
        String cacheKey = "file:slice:" + uploadId;
        Map<String, Object> uploadContext = new HashMap<>();
        uploadContext.put("totalSlices", 4);
        bindRedisSetOps();
        bindRedisValueOps();
        when(valueOperations.get(cacheKey)).thenReturn(uploadContext);
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(setOperations.size("file:slice:set:" + uploadId)).thenReturn(3L);

        FeSliceUploadService.SliceUploadResult result =
                feSliceUploadService.uploadSlice(uploadId, 2, "slice-data".getBytes(), TEST_USER_ID);

        assertEquals(true, result.success);
        assertEquals(3, result.uploadedCount);
        assertEquals(75, result.progress);
        // 原子计数：SADD 后 SCARD 得出 3/4
        verify(fileStorage).writeBytes(any(byte[].class), startsWith(
                System.getProperty("java.io.tmpdir") + "/flowengine/slice/"));
        verify(setOperations).add("file:slice:set:" + uploadId, 2);
        verify(setOperations).size("file:slice:set:" + uploadId);
        verify(sliceRepository).save(any(FileUploadSlice.class));
        verify(transactionManager).commit(any(TransactionStatus.class));
    }

    private FileUploadSlice buildSlice(int index, String status) {
        return FileUploadSlice.builder()
                .uploadId("u")
                .sliceIndex(index)
                .sliceSize(1024L)
                .sliceHash("h" + index)
                .slicePath("/p" + index)
                .status(status)
                .createBy(TEST_USER_ID)
                .build();
    }
}