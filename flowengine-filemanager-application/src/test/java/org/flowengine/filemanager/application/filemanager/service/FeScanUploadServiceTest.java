package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionCreatedDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionStateDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanUploadResultDTO;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadSession;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadedFile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261215-chenweihua：扫码上传编排的规则锁定（令牌、限流、上限、归属、租户）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class FeScanUploadServiceTest {

    @Mock
    private FeScanUploadSessionStore sessionStore;
    @Mock
    private FeFileOperationService operationService;
    @Mock
    private FeFileTempStateService tempStateService;

    private FeScanUploadService service() {
        return new FeScanUploadService(sessionStore, operationService, tempStateService);
    }

    private static ScanUploadSession ownedSession() {
        return ScanUploadSession.create("1001", "张三", "000000", "", 10,
                System.currentTimeMillis(), 600);
    }

    @Test
    void 创建会话归属当前登录用户与租户() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("1001");
            login.when(LoginHelper::getUsername).thenReturn("张三");
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            ScanSessionCreatedDTO created = service().createSession(".pdf", null);

            assertEquals(10, created.getMaxFiles());
            assertEquals(".pdf", created.getAccept());
            verify(sessionStore).save(any(ScanUploadSession.class), any());
        }
    }

    @Test
    void 他人不能读取会话() {
        when(sessionStore.findById("s1")).thenReturn(ownedSession());
        ServiceException e = assertThrows(ServiceException.class, () -> service().getSession("s1", "9999"));
        assertEquals("无权访问该扫码会话", e.getMessage());
    }

    @Test
    void 创建者轮询拿到文件与剩余数量() {
        ScanUploadSession session = ownedSession();
        when(sessionStore.findById(session.getSessionId())).thenReturn(session);
        when(sessionStore.listFiles(session.getSessionId()))
                .thenReturn(List.of(new ScanUploadedFile("a.txt", 3, "/form/2026-12/a.txt", 1L)));

        ScanSessionStateDTO state = service().getSession(session.getSessionId(), "1001");

        assertEquals(ScanUploadSession.STATUS_WAITING, state.getStatus());
        assertEquals(1, state.getFiles().size());
        assertEquals(9, state.getRemaining());
    }

    @Test
    void 令牌无效或已关闭时拒绝上传() {
        when(sessionStore.findByToken("bad")).thenReturn(null);
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        ServiceException e = assertThrows(ServiceException.class, () -> service().uploadByToken("bad", file));
        assertEquals("二维码已过期或会话已关闭，请回到电脑重新生成", e.getMessage());

        ScanUploadSession closed = ownedSession();
        closed.close();
        when(sessionStore.findByToken("closed")).thenReturn(closed);
        assertThrows(ServiceException.class, () -> service().uploadByToken("closed", file));
    }

    @Test
    void 超过每分钟限流时拒绝() {
        when(sessionStore.findByToken("t")).thenReturn(ownedSession());
        when(sessionStore.tryAcquireRate(eq("t"), anyInt(), any())).thenReturn(false);
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        ServiceException e = assertThrows(ServiceException.class, () -> service().uploadByToken("t", file));
        assertEquals("上传过于频繁，请稍后再试", e.getMessage());
        verify(sessionStore, never()).tryReserveSlot(anyString(), anyInt(), any());
    }

    @Test
    void 文件数超限时拒绝且不落盘() {
        when(sessionStore.findByToken("t")).thenReturn(ownedSession());
        when(sessionStore.tryAcquireRate(eq("t"), anyInt(), any())).thenReturn(true);
        when(sessionStore.tryReserveSlot(anyString(), anyInt(), any())).thenReturn(false);
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        ServiceException e = assertThrows(ServiceException.class, () -> service().uploadByToken("t", file));
        assertEquals("已达到上传数量上限（10 个）", e.getMessage());
    }

    @Test
    void accept不匹配时拒绝() {
        ScanUploadSession session = ScanUploadSession.create("1001", "张三", "000000", ".pdf", 10,
                System.currentTimeMillis(), 600);
        when(sessionStore.findByToken("t")).thenReturn(session);
        when(sessionStore.tryAcquireRate(eq("t"), anyInt(), any())).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        ServiceException e = assertThrows(ServiceException.class, () -> service().uploadByToken("t", file));
        assertEquals("不支持的文件类型，请上传：.pdf", e.getMessage());
        verify(sessionStore, never()).tryReserveSlot(anyString(), anyInt(), any());
    }

    @Test
    void 落库失败时归还占位() {
        ScanUploadSession session = ownedSession();
        when(sessionStore.findByToken("t")).thenReturn(session);
        when(sessionStore.tryAcquireRate(eq("t"), anyInt(), any())).thenReturn(true);
        when(sessionStore.tryReserveSlot(anyString(), anyInt(), any())).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        try (MockedStatic<FileStorageUtils> storage = mockStatic(FileStorageUtils.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            storage.when(() -> FileStorageUtils.save(any(), anyString())).thenReturn(mock(FileStorageUtils.StoredFile.class));
            storage.when(() -> FileStorageUtils.guessFileType(any())).thenReturn("text");
            tenant.when(() -> TenantHelper.dynamic(anyString(), any(Supplier.class)))
                    .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(1)).get());
            when(operationService.saveUploadedFile(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                    .thenThrow(new ServiceException("落库失败"));

            assertThrows(ServiceException.class, () -> service().uploadByToken("t", file));
            verify(sessionStore).releaseSlot(session.getSessionId());
        }
    }

    @Test
    void 上传成功写会话并返回剩余数量() {
        ScanUploadSession session = ownedSession();
        when(sessionStore.findByToken("t")).thenReturn(session);
        when(sessionStore.tryAcquireRate(eq("t"), anyInt(), any())).thenReturn(true);
        when(sessionStore.tryReserveSlot(anyString(), anyInt(), any())).thenReturn(true);
        when(sessionStore.listFiles(session.getSessionId()))
                .thenReturn(List.of(new ScanUploadedFile("a.txt", 1, "/form/2026-12/a.txt", 1L)));
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());

        try (MockedStatic<FileStorageUtils> storage = mockStatic(FileStorageUtils.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            FileStorageUtils.StoredFile stored = mock(FileStorageUtils.StoredFile.class);
            when(stored.getOriginalName()).thenReturn("a.txt");
            when(stored.getSize()).thenReturn(1L);
            when(stored.getSuffix()).thenReturn("txt");
            when(stored.getUrl()).thenReturn("/form/2026-12/a.txt");
            when(stored.getPhysicalPath()).thenReturn("D:/uploads/form/2026-12/a.txt");
            storage.when(() -> FileStorageUtils.save(any(), eq(FileStorageUtils.MODULE_FORM))).thenReturn(stored);
            storage.when(() -> FileStorageUtils.guessFileType(any())).thenReturn("text");
            tenant.when(() -> TenantHelper.dynamic(anyString(), any(Supplier.class)))
                    .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(1)).get());
            when(operationService.saveUploadedFile(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                    .thenReturn(88L);

            ScanUploadResultDTO result = service().uploadByToken("t", file);

            assertEquals("a.txt", result.getFileName());
            assertEquals("/form/2026-12/a.txt", result.getFileHref());
            assertEquals(9, result.getRemaining());
            verify(tempStateService).markTemp(88L);
            verify(sessionStore).appendFile(eq(session.getSessionId()), any(ScanUploadedFile.class), any());
        }
    }
}
