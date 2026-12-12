package org.flowengine.filemanager.web.office;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDocumentFileService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDownloadSigner;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * #9 行为锁定：配置 fileBasePath 时物理路径解析必须落在根目录内且只拼一次。
 *
 * <p>修复前 sanitizeFilePath 在配置根目录时已返回「根内归一化绝对路径」，
 * 下载与信息两处又做 Paths.get(fileBasePath, safePath) 二次拼接：
 * Windows 必抛 InvalidPathException（接口 500），Linux 拼出双路径恒 404。
 * 本类锁定修复后的新行为：配置根目录 + 绝对 safePath 正确解析到根内单份路径；
 * 穿越尝试（../ 上跳、根外绝对路径）仍被拒；未配置根目录口径不变
 * （成功路径由既有 OfficeFileDownloadControllerAccessBehaviorLockTest 锁定）。
 *
 * <p>全部路径经 @TempDir 与 Path API 构造，不写死盘符或分隔符，Windows/Linux 同绿。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class OfficeFileDownloadControllerBasePathResolutionTest {

    @Mock
    private FeFileQueryService queryService;
    @Mock
    private OfficeDocumentFileService documentFileService;
    @Mock
    private OfficeDownloadSigner downloadSigner;

    @TempDir
    Path tempDir;

    private OfficeFileDownloadController controller(String fileBasePath) throws Exception {
        OfficeFileDownloadController controller = new OfficeFileDownloadController(
                queryService, documentFileService, downloadSigner);
        setField(controller, "fileBasePath", fileBasePath);
        setField(controller, "signSecret", "test-secret");
        return controller;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static FileLibrary po(String createBy) {
        FileLibrary po = new FileLibrary();
        po.setCreateBy(createBy);
        return po;
    }

    /** sanitizeFilePath 配置根目录时的产出口径：根内归一化绝对路径。 */
    private String safePath(String relative) {
        return tempDir.resolve(relative).toAbsolutePath().normalize().toString();
    }

    @Test
    void 配置根目录时相对路径下载成功且只拼一次() throws Exception {
        Files.writeString(tempDir.resolve("a.txt"), "hello");
        when(downloadSigner.verify(safePath("a.txt"), "ok-sign", 123L)).thenReturn(true);
        ResponseEntity<Resource> response = controller(tempDir.toString())
                .downloadFile("a.txt", null, 1, "ok-sign", 123L);
        assertEquals(200, response.getStatusCode().value());
        assertEquals(5L, response.getHeaders().getContentLength());
        assertEquals("a.txt", response.getBody().getFilename());
    }

    @Test
    void 配置根目录时绝对路径入参下载成功() throws Exception {
        Files.writeString(tempDir.resolve("abs.docx"), "hello");
        when(downloadSigner.verify(safePath("abs.docx"), "ok-sign", 123L)).thenReturn(true);
        ResponseEntity<Resource> response = controller(tempDir.toString())
                .downloadFile(safePath("abs.docx"), null, 1, "ok-sign", 123L);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("abs.docx", response.getBody().getFilename());
    }

    @Test
    void 配置根目录时文件信息解析为根内单份路径() throws Exception {
        Files.writeString(tempDir.resolve("a.txt"), "hello");
        when(queryService.findLatestByFilePath(safePath("a.txt"))).thenReturn(po("1001"));
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<OfficeFileDownloadController.FileInfo> r =
                    controller(tempDir.toString()).getFileInfo("a.txt");
            assertEquals(200, r.getCode());
            assertEquals("a.txt", r.getData().getName());
            assertEquals(5L, r.getData().getSize());
            // 关键断言：结果路径必须是根内单份路径，而非「根/根/...」双路径
            assertEquals(safePath("a.txt"), r.getData().getPath());
            assertTrue(Path.of(r.getData().getPath()).startsWith(tempDir.toAbsolutePath().normalize()));
        }
    }

    @Test
    void 配置根目录时子目录路径正确解析() throws Exception {
        Files.createDirectories(tempDir.resolve("sub"));
        Files.writeString(tempDir.resolve("sub").resolve("b.txt"), "hello");
        when(queryService.findLatestByFilePath(safePath("sub/b.txt"))).thenReturn(po("1001"));
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<OfficeFileDownloadController.FileInfo> r =
                    controller(tempDir.toString()).getFileInfo("sub/b.txt");
            assertEquals(200, r.getCode());
            assertEquals("b.txt", r.getData().getName());
            assertEquals(safePath("sub/b.txt"), r.getData().getPath());
        }
    }

    @Test
    void 配置根目录时上跳穿越获取信息仍被拒() throws Exception {
        R<OfficeFileDownloadController.FileInfo> r =
                controller(tempDir.toString()).getFileInfo("../fm9-outside.txt");
        assertEquals(500, r.getCode());
        assertEquals("无效的文件路径", r.getMsg());
    }

    @Test
    void 配置根目录时根外绝对路径仍被拒() throws Exception {
        String outside = tempDir.getParent().resolve("fm9-outside.txt").toAbsolutePath().normalize().toString();
        R<OfficeFileDownloadController.FileInfo> r =
                controller(tempDir.toString()).getFileInfo(outside);
        assertEquals(500, r.getCode());
        assertEquals("无效的文件路径", r.getMsg());
    }

    @Test
    void 配置根目录时穿越下载返回400() throws Exception {
        ResponseEntity<Resource> response = controller(tempDir.toString())
                .downloadFile("../fm9-outside.txt", null, 1, "any-sign", 123L);
        assertEquals(400, response.getStatusCode().value());
    }

    @Test
    void 未配置根目录时绝对路径仍被拒() throws Exception {
        R<OfficeFileDownloadController.FileInfo> r =
                controller("").getFileInfo(safePath("a.txt"));
        assertEquals(500, r.getCode());
        assertEquals("无效的文件路径", r.getMsg());
    }

    @Test
    void 未配置根目录时穿越路径仍被拒() throws Exception {
        R<OfficeFileDownloadController.FileInfo> r =
                controller("").getFileInfo("../fm9-outside.txt");
        assertEquals(500, r.getCode());
        assertEquals("无效的文件路径", r.getMsg());
    }
}