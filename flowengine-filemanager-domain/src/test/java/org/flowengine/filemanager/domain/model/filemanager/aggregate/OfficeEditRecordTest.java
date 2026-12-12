package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * OfficeEditRecord 纯数据聚合行为锁定测试（@Data，无 builder）。
 */
@Tag("dev")
@Tag("local")
class OfficeEditRecordTest {

    @Test
    void setter与getter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        OfficeEditRecord r = new OfficeEditRecord();
        r.setFileId(1L);
        r.setFileName("a.docx");
        r.setFileExtension("docx");
        r.setDocumentKey("key1");
        r.setEditMode("edit");
        r.setEditorType("onlyoffice");
        r.setEditStartTime(t);
        r.setEditEndTime(t.plusHours(1));
        r.setUserId(2L); // 现状：本聚合 userId 为 Long（多数聚合为 String）
        r.setUserName("张三");
        r.setEditStatus("editing");
        r.setSaveStatus(1);
        r.setCallbackStatus(2);
        r.setErrorMsg("e");
        assertEquals(1L, r.getFileId());
        assertEquals("a.docx", r.getFileName());
        assertEquals("docx", r.getFileExtension());
        assertEquals("key1", r.getDocumentKey());
        assertEquals("edit", r.getEditMode());
        assertEquals("onlyoffice", r.getEditorType());
        assertEquals(t, r.getEditStartTime());
        assertEquals(t.plusHours(1), r.getEditEndTime());
        assertEquals(2L, r.getUserId());
        assertEquals("张三", r.getUserName());
        assertEquals("editing", r.getEditStatus());
        assertEquals(1, r.getSaveStatus());
        assertEquals(2, r.getCallbackStatus());
        assertEquals("e", r.getErrorMsg());
    }

    @Test
    void 默认值_全null() {
        OfficeEditRecord r = new OfficeEditRecord();
        assertNull(r.getFileId());
        assertNull(r.getDocumentKey());
        assertNull(r.getSaveStatus());
        assertNull(r.getCallbackStatus());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        OfficeEditRecord a = new OfficeEditRecord();
        a.setFileId(1L);
        a.setDocumentKey("k");
        OfficeEditRecord b = new OfficeEditRecord();
        b.setFileId(1L);
        b.setDocumentKey("k");
        OfficeEditRecord c = new OfficeEditRecord();
        c.setFileId(1L);
        c.setDocumentKey("x");
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertTrue(a.toString().contains("documentKey=k"));
    }
}