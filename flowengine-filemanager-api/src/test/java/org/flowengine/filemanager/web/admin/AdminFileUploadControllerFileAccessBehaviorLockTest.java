package org.flowengine.filemanager.web.admin;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileTempStateService;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * AdminFileUploadController 预览/下载行为锁定测试（M3 解除前先写先绿）。
 *
 * <p>锁住按 fileHref 反查记录的口径（URL 解码、带/不带前导斜杠双口径回退）、
 * 404/403 状态码分派、响应头与字节内容。数据访问下沉应用层后，
 * 数据访问已下沉应用层，本类把原 Mapper 桩换为应用服务桩，断言逐字保留。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class AdminFileUploadControllerFileAccessBehaviorLockTest {

    @Mock
    private FeFileOperationService operationService;
    @Mock
    private FeFileQueryService queryService;
    @Mock
    private FeFileAuthShareService authShareService;
    @Mock
    private FileStorage fileStorage;
    @Mock
    private FeFileTempStateService tempStateService;

    @TempDir
    Path tempDir;

    private AdminFileUploadController controller() {
        return new AdminFileUploadController(operationService, queryService,
                authShareService, fileStorage, tempStateService);
    }

    private static FileLibrary po(Long id, String filePath) {
        FileLibrary po = new FileLibrary();
        po.setId(id);
        po.setFilePath(filePath);
        return po;
    }

    // ==================== preview ====================

    @Test
    void 预览记录不存在返回404() throws Exception {
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller().preview("/a.txt", response);
        assertEquals(404, response.getStatus());
    }

    @Test
    void 预览记录物理路径为空返回404() throws Exception {
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(po(1L, null));
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller().preview("/a.txt", response);
        assertEquals(404, response.getStatus());
    }

    @Test
    void 预览路径先URL解码再反查() throws Exception {
        when(queryService.findLatestByFileHref("/my file.txt")).thenReturn(null);
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller().preview("/my%20file.txt", response);
        assertEquals(404, response.getStatus());
        org.mockito.Mockito.verify(queryService).findLatestByFileHref("/my file.txt");
    }

    @Test
    void 预览越权返回403() throws Exception {
        Path file = Files.writeString(tempDir.resolve("a.txt"), "hello");
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(po(7L, file.toString()));
        when(authShareService.canDownload(7L, "1001")).thenReturn(false);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller().preview("/a.txt", response);
            assertEquals(403, response.getStatus());
        }
    }

    @Test
    void 预览成功输出字节与响应头() throws Exception {
        Path file = Files.writeString(tempDir.resolve("a.txt"), "hello");
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(po(7L, file.toString()));
        when(authShareService.canDownload(7L, "1001")).thenReturn(true);
        when(fileStorage.exists(file.toString())).thenReturn(true);
        when(fileStorage.size(file.toString())).thenReturn(5L);
        when(fileStorage.open(file.toString()))
                .thenReturn(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller().preview("/a.txt", response);
            assertEquals(200, response.getStatus());
            assertEquals("hello", response.getContentAsString());
            assertEquals(5L, response.getContentLengthLong());
            assertNotNull(response.getContentType());
            assertEquals("inline; filename*=UTF-8''a.txt", response.getHeader("Content-Disposition"));
        }
    }

    @Test
    void 预览物理文件缺失返回404() throws Exception {
        Path file = tempDir.resolve("gone.txt");
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(po(7L, file.toString()));
        when(authShareService.canDownload(7L, "1001")).thenReturn(true);
        when(fileStorage.exists(file.toString())).thenReturn(false);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller().preview("/a.txt", response);
            assertEquals(404, response.getStatus());
        }
    }

    // ==================== download ====================

    @Test
    void 下载带前导斜杠未命中时回退相对路径() throws Exception {
        Path file = Files.writeString(tempDir.resolve("a.txt"), "hello");
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(null);
        when(queryService.findLatestByFileHref("a.txt")).thenReturn(po(7L, file.toString()));
        when(authShareService.canDownload(7L, "1001")).thenReturn(true);
        when(fileStorage.basePath()).thenReturn(tempDir.toString());
        when(fileStorage.exists(file.toString())).thenReturn(true);
        when(fileStorage.size(file.toString())).thenReturn(5L);
        when(fileStorage.open(file.toString()))
                .thenReturn(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller().download("/a.txt", response);
            assertEquals(200, response.getStatus());
            assertEquals("hello", response.getContentAsString());
            assertEquals("application/octet-stream", response.getContentType());
            assertEquals("attachment;filename*=utf-8''a.txt", response.getHeader("Content-Disposition"));
            assertEquals("5", response.getHeader("Content-Length"));
            org.mockito.InOrder order = inOrder(queryService);
            order.verify(queryService).findLatestByFileHref("/a.txt");
            order.verify(queryService).findLatestByFileHref("a.txt");
        }
    }

    @Test
    void 下载双口径均未命中返回404() throws Exception {
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(null);
        when(queryService.findLatestByFileHref("a.txt")).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller().download("/a.txt", response);
            assertEquals(404, response.getStatus());
        }
    }

    @Test
    void 下载越权返回403() throws Exception {
        Path file = Files.writeString(tempDir.resolve("a.txt"), "hello");
        when(queryService.findLatestByFileHref("/a.txt")).thenReturn(po(7L, file.toString()));
        when(authShareService.canDownload(7L, "1001")).thenReturn(false);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller().download("/a.txt", response);
            assertEquals(403, response.getStatus());
        }
    }
}