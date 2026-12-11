package org.flowengine.filemanager.web.office;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDocumentFileService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDownloadSigner;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OfficeFileDownloadController 访问判定行为锁定测试（M3 解除前先写先绿）。
 *
 * <p>锁住 checkAccess 的判定顺序与文案：签名通道优先、未登录拒绝、
 * 按物理路径反查不到记录拒绝（文件中心之外的文件不出血）、创建者本人放行、
 * 非创建者需权限码或超管。数据访问已下沉应用层，桩类型随之替换，断言逐字保留。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class OfficeFileDownloadControllerAccessBehaviorLockTest {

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

    /** sanitizeFilePath 在配置了根目录时返回归一化绝对路径，反查参数以此为准。 */
    private String safePath(String relative) {
        return tempDir.resolve(relative).toAbsolutePath().normalize().toString();
    }

    @Test
    void 空白路径返回无效的文件路径() throws Exception {
        R<OfficeFileDownloadController.FileInfo> r = controller("").getFileInfo(" ");
        assertEquals(500, r.getCode());
        assertEquals("无效的文件路径", r.getMsg());
    }

    @Test
    void 未登录返回403无权访问该文件() throws Exception {
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            R<OfficeFileDownloadController.FileInfo> r =
                    controller(tempDir.toString()).getFileInfo("a.txt");
            assertEquals(403, r.getCode());
            assertEquals("无权访问该文件", r.getMsg());
        }
    }

    @Test
    void 反查无记录返回403无权访问该文件() throws Exception {
        when(queryService.findLatestByFilePath(safePath("a.txt"))).thenReturn(null);
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            R<OfficeFileDownloadController.FileInfo> r =
                    controller(tempDir.toString()).getFileInfo("a.txt");
            assertEquals(403, r.getCode());
            assertEquals("无权访问该文件", r.getMsg());
        }
    }

    @Test
    void 创建者本人可获取文件信息() throws Exception {
        // 存量行为：配置 fileBasePath 时 Paths.get(fileBasePath, 绝对safePath) 在 Windows
        // 必抛 InvalidPathException（只报不动的存量 bug），成功路径以未配置根目录的口径锁定。
        String name = "fm1-lock-" + System.nanoTime() + ".txt";
        Path file = Path.of(System.getProperty("user.dir")).resolve(name);
        Files.writeString(file, "hello");
        try {
            when(queryService.findLatestByFilePath(name)).thenReturn(po("1001"));
            try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
                 MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
                stp.when(StpUtil::isLogin).thenReturn(true);
                login.when(LoginHelper::getUserIdStr).thenReturn("1001");
                R<OfficeFileDownloadController.FileInfo> r = controller("").getFileInfo(name);
                assertEquals(200, r.getCode());
                assertEquals(name, r.getData().getName());
                assertEquals(5L, r.getData().getSize());
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void 非创建者无权限返回403() throws Exception {
        when(queryService.findLatestByFilePath(safePath("a.txt"))).thenReturn(po("9999"));
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            stp.when(() -> StpUtil.hasPermission("file:office:download")).thenReturn(false);
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            login.when(LoginHelper::isSuperAdmin).thenReturn(false);
            R<OfficeFileDownloadController.FileInfo> r =
                    controller(tempDir.toString()).getFileInfo("a.txt");
            assertEquals(403, r.getCode());
            assertEquals("无权访问该文件", r.getMsg());
        }
    }

    @Test
    void 非创建者持权限码放行() throws Exception {
        String name = "fm1-lock-" + System.nanoTime() + ".txt";
        Path file = Path.of(System.getProperty("user.dir")).resolve(name);
        Files.writeString(file, "hello");
        try {
            when(queryService.findLatestByFilePath(name)).thenReturn(po("9999"));
            try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
                 MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
                stp.when(StpUtil::isLogin).thenReturn(true);
                stp.when(() -> StpUtil.hasPermission("file:office:download")).thenReturn(true);
                login.when(LoginHelper::getUserIdStr).thenReturn("1001");
                R<OfficeFileDownloadController.FileInfo> r = controller("").getFileInfo(name);
                assertEquals(200, r.getCode());
                assertEquals(name, r.getData().getName());
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void 记录存在但物理文件缺失返回文件不存在() throws Exception {
        String name = "fm1-missing-" + System.nanoTime() + ".txt";
        when(queryService.findLatestByFilePath(name)).thenReturn(po("1001"));
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            R<OfficeFileDownloadController.FileInfo> r = controller("").getFileInfo(name);
            assertEquals(500, r.getCode());
            assertEquals("文件不存在", r.getMsg());
        }
    }

    @Test
    void 下载签名通道验签失败返回403() throws Exception {
        when(downloadSigner.verify(safePath("a.txt"), "bad-sign", 123L)).thenReturn(false);
        ResponseEntity<?> response = controller(tempDir.toString())
                .downloadFile("a.txt", null, 1, "bad-sign", 123L);
        assertEquals(403, response.getStatusCode().value());
        verify(downloadSigner).verify(safePath("a.txt"), "bad-sign", 123L);
    }

    @Test
    void 下载未登录且无签名返回403() throws Exception {
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            ResponseEntity<?> response = controller(tempDir.toString())
                    .downloadFile("a.txt", null, 1, null, null);
            assertEquals(403, response.getStatusCode().value());
        }
    }
}