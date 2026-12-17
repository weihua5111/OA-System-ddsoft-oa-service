package org.flowengine.filemanager.web.admin;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionCreatedDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionStateDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanUploadResultDTO;
import org.flowengine.filemanager.application.filemanager.service.FeScanUploadService;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadedFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261215-chenweihua：扫码上传控制器的转发与降级口径锁定。
 *
 * <p>控制器只做三件事：把参数转给应用层、把登录用户 ID 交给应用层判归属、把业务异常降级成可读文案。
 * 手机端匿名入口额外要求：不向外透出内部异常细节。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class ScanUploadControllerTest {

    @Mock
    private FeScanUploadService scanUploadService;

    private ScanUploadController controller() {
        return new ScanUploadController(scanUploadService);
    }

    private static MockMultipartFile file(String name) {
        return new MockMultipartFile("file", name, "text/plain", "x".getBytes());
    }

    // ==================== 桌面端 ====================

    @Test
    void 创建会话把accept与上限转给应用层() {
        ScanSessionCreatedDTO created = new ScanSessionCreatedDTO("s1", "t1", 1L, 10, ".pdf");
        when(scanUploadService.createSession(".pdf", 5)).thenReturn(created);

        R<ScanSessionCreatedDTO> result = controller().createSession(Map.of("accept", ".pdf", "maxFiles", 5));

        assertEquals(R.SUCCESS, result.getCode());
        assertSame(created, result.getData());
    }

    @Test
    void 创建会话无请求体时按不限类型与默认上限处理() {
        ScanSessionCreatedDTO created = new ScanSessionCreatedDTO("s1", "t1", 1L, 10, "");
        when(scanUploadService.createSession(isNull(), isNull())).thenReturn(created);

        R<ScanSessionCreatedDTO> result = controller().createSession(null);

        assertEquals(R.SUCCESS, result.getCode());
    }

    @Test
    void 轮询把当前登录用户交给应用层判归属() {
        ScanSessionStateDTO state = new ScanSessionStateDTO("WAITING",
                List.of(new ScanUploadedFile("a.txt", 1, "/form/2026-12/a.txt", 1L)), 9);
        when(scanUploadService.getSession("s1", "1001")).thenReturn(state);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");

            R<ScanSessionStateDTO> result = controller().getSession("s1");

            assertEquals(R.SUCCESS, result.getCode());
            assertEquals(9, result.getData().getRemaining());
        }
    }

    @Test
    void 关闭会话成功返回成功码() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");

            R<Void> result = controller().closeSession("s1");

            assertEquals(R.SUCCESS, result.getCode());
            verify(scanUploadService).closeSession("s1", "1001");
        }
    }

    @Test
    void 业务异常降级为可读文案() {
        when(scanUploadService.getSession("s1", "1001")).thenThrow(new ServiceException("无权访问该扫码会话"));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");

            R<ScanSessionStateDTO> result = controller().getSession("s1");

            assertEquals(R.FAIL, result.getCode());
            assertEquals("无权访问该扫码会话", result.getMsg());
        }
    }

    // ==================== 手机端（匿名） ====================

    @Test
    void 手机端优先取file参数() {
        ScanUploadResultDTO uploaded = new ScanUploadResultDTO("a.txt", 1, "/form/2026-12/a.txt", 9);
        MockMultipartFile file = file("a.txt");
        when(scanUploadService.uploadByToken("t1", file)).thenReturn(uploaded);

        R<ScanUploadResultDTO> result = controller().upload("t1", file, file("b.txt"));

        assertEquals(R.SUCCESS, result.getCode());
        assertEquals(9, result.getData().getRemaining());
    }

    @Test
    void file为空时回退到upfile参数() {
        ScanUploadResultDTO uploaded = new ScanUploadResultDTO("b.txt", 1, "/form/2026-12/b.txt", 9);
        MockMultipartFile upfile = new MockMultipartFile("upfile", "b.txt", "text/plain", "x".getBytes());
        when(scanUploadService.uploadByToken("t1", upfile)).thenReturn(uploaded);

        R<ScanUploadResultDTO> result = controller().upload("t1", null, upfile);

        assertEquals(R.SUCCESS, result.getCode());
        verify(scanUploadService).uploadByToken(eq("t1"), any());
    }

    @Test
    void 令牌失效时回显业务文案() {
        MockMultipartFile file = file("a.txt");
        when(scanUploadService.uploadByToken("bad", file))
                .thenThrow(new ServiceException("二维码已过期或会话已关闭，请回到电脑重新生成"));

        R<ScanUploadResultDTO> result = controller().upload("bad", file, null);

        assertEquals(R.FAIL, result.getCode());
        assertEquals("二维码已过期或会话已关闭，请回到电脑重新生成", result.getMsg());
    }

    @Test
    void 匿名入口不向外透出内部异常细节() {
        MockMultipartFile file = file("a.txt");
        when(scanUploadService.uploadByToken("t1", file))
                .thenThrow(new IllegalStateException("Redis 连接失败: 10.0.0.9:6379"));

        R<ScanUploadResultDTO> result = controller().upload("t1", file, null);

        assertEquals(R.FAIL, result.getCode());
        assertEquals("上传失败，请重试", result.getMsg());
    }
}
