package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileReadingRecord 聚合行为锁定测试（纯数据 + 状态常量）。
 */
@Tag("dev")
@Tag("local")
class FileReadingRecordTest {

    @Test
    void builder与setter_字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileReadingRecord r = FileReadingRecord.builder()
                .id(1L).fileId(2L).fileName("a.pdf").fileType("file")
                .userId("u1").userName("张三")
                .readStartTime(t).readEndTime(t.plusMinutes(10)).readDuration(600)
                .ipAddress("1.2.3.4").deviceType("pc")
                .readStatus(FileReadingRecord.STATUS_START)
                .createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, r.getId());
        assertEquals(2L, r.getFileId());
        assertEquals("a.pdf", r.getFileName());
        assertEquals("file", r.getFileType());
        assertEquals("u1", r.getUserId());
        assertEquals("张三", r.getUserName());
        assertEquals(t, r.getReadStartTime());
        assertEquals(t.plusMinutes(10), r.getReadEndTime());
        assertEquals(600, r.getReadDuration());
        assertEquals("1.2.3.4", r.getIpAddress());
        assertEquals("pc", r.getDeviceType());
        assertEquals("1", r.getReadStatus());
        assertEquals("cb", r.getCreateBy());
        assertEquals("ub", r.getUpdateBy());
        assertEquals("0", r.getDelFlag());
        assertEquals("t1", r.getTenantCode());
        r.setReadStatus(FileReadingRecord.STATUS_COMPLETE);
        assertEquals("3", r.getReadStatus());
    }

    @Test
    void 无参与全参构造器_默认值口径() {
        FileReadingRecord r = new FileReadingRecord();
        assertNull(r.getId());
        assertNull(r.getReadStatus());
        assertNull(r.getReadDuration());
        FileReadingRecord full = new FileReadingRecord(1L, 2L, "n", "file", "u", "名",
                null, null, 5, "ip", "pc", "2", "cb", null, "ub", null, "0", "t");
        assertEquals("2", full.getReadStatus());
        assertEquals(5, full.getReadDuration());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileReadingRecord a = FileReadingRecord.builder().id(1L).userId("u").build();
        FileReadingRecord b = FileReadingRecord.builder().id(1L).userId("u").build();
        FileReadingRecord c = FileReadingRecord.builder().id(1L).userId("v").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("userId=u"));
    }

    @Test
    void 阅读状态常量口径() {
        assertEquals("1", FileReadingRecord.STATUS_START);
        assertEquals("2", FileReadingRecord.STATUS_PAUSE);
        assertEquals("3", FileReadingRecord.STATUS_COMPLETE);
    }
}