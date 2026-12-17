package org.flowengine.filemanager.domain.model.filemanager.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261215-chenweihua：扫码上传会话的业务规则锁定。
 */
@Tag("dev")
class ScanUploadSessionTest {

    private static final long NOW = 1_700_000_000_000L;

    private static ScanUploadSession session(String accept, int maxFiles) {
        return ScanUploadSession.create("1001", "张三", "000000", accept, maxFiles, NOW, 600);
    }

    @Test
    void 令牌与会话号每次都不同() {
        ScanUploadSession first = session("", 10);
        ScanUploadSession second = session("", 10);
        assertNotEquals(first.getToken(), second.getToken());
        assertNotEquals(first.getSessionId(), second.getSessionId());
        assertEquals(NOW + 600_000L, first.getExpireAt());
    }

    @Test
    void 状态按关闭过期与上限分派() {
        ScanUploadSession session = session("", 2);
        assertEquals(ScanUploadSession.STATUS_WAITING, session.status(NOW, 0));
        assertEquals(ScanUploadSession.STATUS_DONE, session.status(NOW, 2));
        assertEquals(ScanUploadSession.STATUS_EXPIRED, session.status(NOW + 600_000L, 0));
        session.close();
        assertEquals(ScanUploadSession.STATUS_CLOSED, session.status(NOW, 0));
    }

    @Test
    void 关闭或过期后不可再上传() {
        ScanUploadSession session = session("", 10);
        assertTrue(session.canUpload(NOW));
        assertFalse(session.canUpload(NOW + 600_000L));
        session.close();
        assertFalse(session.canUpload(NOW));
    }

    @Test
    void 剩余数量不为负() {
        ScanUploadSession session = session("", 2);
        assertEquals(2, session.remaining(0));
        assertEquals(0, session.remaining(2));
        assertEquals(0, session.remaining(5));
    }

    @Test
    void accept三种写法都认() {
        ScanUploadSession session = session(".pdf,image/*,application/msword", 10);
        assertTrue(session.accepts("合同.PDF", "application/pdf"));
        assertTrue(session.accepts("照片.jpg", "image/jpeg"));
        assertTrue(session.accepts("旧文档.doc", "application/msword"));
        assertFalse(session.accepts("脚本.exe", "application/octet-stream"));
    }

    @Test
    void accept为空表示不限制() {
        assertTrue(session("", 10).accepts("任意.zip", "application/zip"));
        assertTrue(session(null, 10).accepts("任意.zip", null));
    }
}
