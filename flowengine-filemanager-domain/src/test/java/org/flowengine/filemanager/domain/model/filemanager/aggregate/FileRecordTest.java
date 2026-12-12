package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileRecord 聚合根行为锁定测试（只锁现状）。
 */
@Tag("dev")
@Tag("local")
class FileRecordTest {

    @Test
    void 访问记录工厂_字段口径() {
        FileRecord r = FileRecord.createAccessRecord(1L, "a.txt", "file",
                "u1", "张三", "1.2.3.4", "pc", "t1");
        assertEquals(1L, r.getFileId());
        assertEquals("a.txt", r.getFileName());
        assertEquals("file", r.getFileType());
        assertEquals("1", r.getRecordType());
        assertEquals("1", r.getOpenLogType());
        assertEquals("u1", r.getOperationUserId());
        assertEquals("张三", r.getOperationUserName());
        assertEquals("1.2.3.4", r.getIp());
        assertEquals("pc", r.getDevice());
        assertEquals("0", r.getReadFlag());
        assertEquals("t1", r.getTenantCode());
        assertNotNull(r.getCreateTime());
        assertNull(r.getEditLogType());
        assertNull(r.getId());
    }

    @Test
    void 下载记录工厂_不带设备与日志标记() {
        FileRecord r = FileRecord.createDownloadRecord(1L, "a.txt", "file",
                "u1", "张三", "1.2.3.4", "t1");
        assertEquals("2", r.getRecordType());
        assertEquals("0", r.getReadFlag());
        assertNotNull(r.getCreateTime());
        assertNull(r.getDevice());
        assertNull(r.getOpenLogType());
    }

    @Test
    void 编辑记录工厂_字段口径() {
        FileRecord r = FileRecord.createEditRecord(1L, "a.txt", "u1", "张三", "改了内容", "t1");
        assertEquals("4", r.getRecordType());
        assertEquals("改了内容", r.getRecordInfo());
        assertEquals("1", r.getEditLogType());
        assertEquals("0", r.getReadFlag());
        assertNotNull(r.getCreateTime());
        assertNull(r.getFileType());
    }

    @Test
    void 权限更新记录工厂_字段口径() {
        FileRecord r = FileRecord.createAuthUpdateRecord(1L, "a.txt", "u1", "张三", "授权", "t1");
        assertEquals("5", r.getRecordType());
        assertEquals("授权", r.getRecordInfo());
        assertEquals("0", r.getReadFlag());
        assertNotNull(r.getCreateTime());
        assertNull(r.getEditLogType());
    }

    @Test
    void 删除记录工厂_字段口径() {
        FileRecord r = FileRecord.createDeleteRecord(1L, "a.txt", 9L, "u1", "张三", "t1");
        assertEquals("7", r.getRecordType());
        assertEquals(9L, r.getFileParentId());
        assertEquals("1", r.getDelLogType());
        assertEquals("0", r.getReadFlag());
        assertNotNull(r.getCreateTime());
    }

    @Test
    void 已读未读流转() {
        FileRecord r = new FileRecord();
        assertFalse(r.isRead()); // readFlag null 视为未读
        r.markAsRead();
        assertEquals("1", r.getReadFlag());
        assertNotNull(r.getReadTime());
        assertTrue(r.isRead());
        r.markAsUnread();
        assertEquals("0", r.getReadFlag());
        assertNull(r.getReadTime());
        assertFalse(r.isRead());
    }

    @Test
    void 记录类型判定_null安全() {
        FileRecord r = new FileRecord();
        assertFalse(r.isAccessRecord());
        assertFalse(r.isDownloadRecord());
        r.setRecordType("1");
        assertTrue(r.isAccessRecord());
        assertFalse(r.isDownloadRecord());
        r.setRecordType("2");
        assertTrue(r.isDownloadRecord());
        assertFalse(r.isAccessRecord());
    }

    @Test
    void 记录类型描述_全分支含未知() {
        FileRecord r = new FileRecord();
        assertEquals("未知", r.getRecordTypeDesc());
        String[][] cases = {
                {"1", "访问"}, {"2", "下载"}, {"3", "创建"}, {"4", "编辑"},
                {"5", "权限更新"}, {"6", "移动"}, {"7", "删除"}, {"9", "未知"}, {"", "未知"}
        };
        for (String[] c : cases) {
            r.setRecordType(c[0]);
            assertEquals(c[1], r.getRecordTypeDesc());
        }
    }

    @Test
    void 需要通知的类型_仅创建删除权限更新() {
        FileRecord r = new FileRecord();
        assertFalse(r.needsNotification()); // null
        for (String t : new String[]{"3", "5", "7"}) {
            r.setRecordType(t);
            assertTrue(r.needsNotification(), t);
        }
        for (String t : new String[]{"1", "2", "4", "6", "9"}) {
            r.setRecordType(t);
            assertFalse(r.needsNotification(), t);
        }
    }

    @Test
    void 版本号getter_null兜底为1() {
        FileRecord r = new FileRecord();
        assertEquals(1, r.getVersionNum()); // 现状：与 FileLibrary 不同，null 兜底为 1
        r.setVersionNum(null);
        assertEquals(1, r.getVersionNum());
        r.setVersionNum(5);
        assertEquals(5, r.getVersionNum());
        assertEquals(1, FileRecord.builder().build().getVersionNum());
        assertEquals(3, FileRecord.builder().versionNum(3).build().getVersionNum());
    }

    @Test
    void builder与全参构造器_字段往返抽样() {
        FileRecord r = FileRecord.builder()
                .id(1L).fileId(2L).fileName("n").fileType("file")
                .fileFullPath("/a/n").recordType("6").recordInfo("i")
                .ip("ip").device("pc").operationUserId("u").operationUserName("名")
                .fileParentId(3L).logFloor(2).logParentId(4L)
                .openLogType("1").editLogType("1").pasteLogType("1").delLogType("1")
                .readFlag("1").tenantCode("t").delFlag("0")
                .createBy("cb").updateBy("ub").fileExtension("txt").fileUrl("url")
                .versionNum(7)
                .build();
        assertEquals("/a/n", r.getFileFullPath());
        assertEquals("6", r.getRecordType());
        assertEquals(3L, r.getFileParentId());
        assertEquals(2, r.getLogFloor());
        assertEquals(4L, r.getLogParentId());
        assertEquals("1", r.getPasteLogType());
        assertEquals("txt", r.getFileExtension());
        assertEquals("url", r.getFileUrl());
        assertEquals(7, r.getVersionNum());
        assertEquals("cb", r.getCreateBy());
        assertEquals("ub", r.getUpdateBy());
    }

    @Test
    void equals与hashCode_仅按id且null永不相等() {
        FileRecord a = FileRecord.builder().id(1L).fileName("x").build();
        FileRecord b = FileRecord.builder().id(1L).fileName("y").build();
        FileRecord c = FileRecord.builder().id(2L).build();
        assertEquals(a, b);
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertNotEquals(new FileRecord(), new FileRecord());
        assertEquals(a.hashCode(), c.hashCode());
    }

    @Test
    void toString_形状锁定() {
        FileRecord r = FileRecord.builder().id(1L).fileId(2L).fileName("a.txt").recordType("1").build();
        assertEquals("FileRecord{id=1, fileId=2, fileName='a.txt', recordType='1'}", r.toString());
    }

    @Test
    void 记录类型常量口径() {
        assertEquals("1", FileRecord.RECORD_TYPE_ACCESS);
        assertEquals("2", FileRecord.RECORD_TYPE_DOWNLOAD);
        assertEquals("3", FileRecord.RECORD_TYPE_CREATE);
        assertEquals("4", FileRecord.RECORD_TYPE_EDIT);
        assertEquals("5", FileRecord.RECORD_TYPE_AUTH_UPDATE);
        assertEquals("6", FileRecord.RECORD_TYPE_MOVE);
        assertEquals("7", FileRecord.RECORD_TYPE_DELETE);
    }
}