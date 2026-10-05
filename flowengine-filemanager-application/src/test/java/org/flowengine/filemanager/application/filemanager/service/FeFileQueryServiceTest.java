package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 文件查询服务测试
 * 覆盖 20261005-P1 分页改造：root/children 过滤后内存分页的 total/list 行为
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

    private FeFileQueryService queryService;

    @BeforeEach
    void setUp() {
        queryService = new FeFileQueryService(fileManagerRepository, recycleRepository, cacheService);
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

    @Test
    void findRootFilesPaged_shouldSliceByPageAndReturnTotal() {
        when(fileManagerRepository.selectRootFiles("1001", "0"))
            .thenReturn(buildFolderList(25));

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 2, 10);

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
        when(fileManagerRepository.selectRootFiles("1001", "0"))
            .thenReturn(buildFolderList(25));

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 3, 10);

        assertEquals(25, ((Number) result.get("total")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertEquals(5, list.size());
        assertEquals(21L, ((Number) ((Map<?, ?>) list.get(0)).get("id")).longValue());
        assertEquals(25L, ((Number) ((Map<?, ?>) list.get(4)).get("id")).longValue());
    }

    @Test
    void findRootFilesPaged_outOfRangePageShouldReturnEmptyList() {
        when(fileManagerRepository.selectRootFiles("1001", "0"))
            .thenReturn(buildFolderList(25));

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 99, 10);

        assertEquals(25, ((Number) result.get("total")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertTrue(list.isEmpty());
    }

    @Test
    void findChildFilesPaged_nullParentShouldMapToRootLikeBehavior() {
        // 子目录查询走 selectChildFiles，分页逻辑应与 root 一致
        when(fileManagerRepository.selectChildFiles(5L, "1001", "0"))
            .thenReturn(buildFolderList(3));

        Map<String, Object> result = queryService.findChildFiles(5L, "1001", "0", 1, 20);

        assertEquals(3, ((Number) result.get("total")).intValue());
        List<?> list = (List<?>) result.get("list");
        assertEquals(3, list.size());
    }

    @Test
    void findRootFilesPaged_emptySourceShouldReturnEmpty() {
        when(fileManagerRepository.selectRootFiles("1001", "0"))
            .thenReturn(new ArrayList<>());

        Map<String, Object> result = queryService.findRootFiles("1001", "0", 1, 20);

        assertEquals(0, ((Number) result.get("total")).intValue());
        assertTrue(((List<?>) result.get("list")).isEmpty());
    }
}