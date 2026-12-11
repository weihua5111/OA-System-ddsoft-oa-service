package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * FileManagerRepositoryAdapter 按路径反查三方法的适配器契约测试。
 *
 * <p>2026-12-12 M3 解除：三个控制器直连 FeFileManagerMapper 的查询
 * （selectByFileHrefs / selectLatestByFileHref / selectLatestByFilePath）
 * 经 FileManagerRepository 端口收口到本适配器。锁住：
 * 参数透传、PO→FileLibrary 转换覆盖控制器消费的全部字段
 * （id / fileHref / recycleFlag / filePath / createBy）、
 * 列表 null 元素与 null 结果原样保留（调用方依赖该空值语义）、
 * 单条未命中 Optional.empty（应用层 orElse(null) 还原 Mapper 空值语义）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class FileManagerRepositoryAdapterFileLookupTest {

    @Mock
    private FeFileManagerMapper fileManagerMapper;

    private FileManagerRepositoryAdapter adapter() {
        return new FileManagerRepositoryAdapter(fileManagerMapper);
    }

    private static FeFileManagerPO po(Long id, String href, String recycleFlag,
                                      String filePath, String createBy) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setId(id);
        po.setFileHref(href);
        po.setRecycleFlag(recycleFlag);
        po.setFilePath(filePath);
        po.setCreateBy(createBy);
        return po;
    }

    @Test
    void 批量按href查询透传参数并逐条转换保留顺序与null元素() {
        List<String> hrefs = List.of("/a.txt", "/b.txt");
        when(fileManagerMapper.selectByFileHrefs(hrefs)).thenReturn(Arrays.asList(
                po(11L, "/a.txt", "0", "D:/store/a.txt", "1001"),
                null,
                po(21L, "/b.txt", "1", "D:/store/b.txt", "9999")));

        List<FileLibrary> files = adapter().selectByFileHrefs(hrefs);

        verify(fileManagerMapper).selectByFileHrefs(hrefs);
        assertEquals(3, files.size());
        FileLibrary first = files.get(0);
        assertEquals(11L, first.getId());
        assertEquals("/a.txt", first.getFileHref());
        assertEquals("0", first.getRecycleFlag());
        assertEquals("D:/store/a.txt", first.getFilePath());
        assertEquals("1001", first.getCreateBy());
        assertNull(files.get(1));
        assertEquals(21L, files.get(2).getId());
        assertEquals("1", files.get(2).getRecycleFlag());
        assertEquals("9999", files.get(2).getCreateBy());
    }

    @Test
    void 批量按href查询Mapper返回null时原样返回null() {
        when(fileManagerMapper.selectByFileHrefs(List.of("/a.txt"))).thenReturn(null);
        assertNull(adapter().selectByFileHrefs(List.of("/a.txt")));
    }

    @Test
    void 按href查最新记录命中时转换全部消费字段() {
        when(fileManagerMapper.selectLatestByFileHref("/a.txt"))
                .thenReturn(po(7L, "/a.txt", "0", "D:/store/a.txt", "1001"));

        Optional<FileLibrary> file = adapter().selectLatestByFileHref("/a.txt");

        verify(fileManagerMapper).selectLatestByFileHref("/a.txt");
        assertTrue(file.isPresent());
        assertEquals(7L, file.get().getId());
        assertEquals("/a.txt", file.get().getFileHref());
        assertEquals("0", file.get().getRecycleFlag());
        assertEquals("D:/store/a.txt", file.get().getFilePath());
        assertEquals("1001", file.get().getCreateBy());
    }

    @Test
    void 按href查最新记录未命中时为空() {
        when(fileManagerMapper.selectLatestByFileHref("/a.txt")).thenReturn(null);
        assertTrue(adapter().selectLatestByFileHref("/a.txt").isEmpty());
    }

    @Test
    void 按物理路径查最新记录命中时转换归属字段() {
        when(fileManagerMapper.selectLatestByFilePath("D:/store/a.txt"))
                .thenReturn(po(7L, "/a.txt", "0", "D:/store/a.txt", "1001"));

        Optional<FileLibrary> file = adapter().selectLatestByFilePath("D:/store/a.txt");

        verify(fileManagerMapper).selectLatestByFilePath("D:/store/a.txt");
        assertTrue(file.isPresent());
        assertEquals(7L, file.get().getId());
        assertEquals("1001", file.get().getCreateBy());
        assertEquals("D:/store/a.txt", file.get().getFilePath());
    }

    @Test
    void 按物理路径查最新记录未命中时为空() {
        when(fileManagerMapper.selectLatestByFilePath("D:/store/a.txt")).thenReturn(null);
        assertTrue(adapter().selectLatestByFilePath("D:/store/a.txt").isEmpty());
    }
}