package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileLibrary 聚合根行为锁定测试（只锁现状，不做规则收编）。
 */
@Tag("dev")
@Tag("local")
class FileLibraryTest {

    // ==================== 工厂方法默认值口径 ====================

    @Test
    void 创建文件_默认值与入参透传() {
        FileLibrary f = FileLibrary.createFile("a.docx", 100L, "file", "docx",
                "/data/a.docx", 9L, 2, "u1", "t1");
        assertEquals("a.docx", f.getFileName());
        assertEquals(100L, f.getFileSize());
        assertEquals("file", f.getFileType());
        assertEquals("docx", f.getFileSuffix());
        assertEquals("/data/a.docx", f.getFilePath());
        assertEquals(9L, f.getFileParentId());
        assertEquals(2, f.getFileFloor());
        assertEquals(1, f.getVersionNum());
        assertEquals("0", f.getDelFlag());
        assertEquals("0", f.getRecycleFlag());
        assertEquals("0", f.getIsPublic());
        assertEquals("u1", f.getCreateBy());
        assertEquals("t1", f.getTenantCode());
        assertNotNull(f.getCreateTime());
        assertNull(f.getId());
        assertNull(f.getFileMd5());
        assertNull(f.getFileParentPath());
    }

    @Test
    void 创建文件夹_默认值与入参透传() {
        FileLibrary f = FileLibrary.createFolder("dir", 9L, 1, "/root", "u1", "t1");
        assertEquals("dir", f.getFileName());
        assertEquals(FileLibrary.TYPE_FOLDER, f.getFileType());
        assertEquals(9L, f.getFileParentId());
        assertEquals(1, f.getFileFloor());
        assertEquals("/root", f.getFileParentPath());
        assertEquals(1, f.getVersionNum());
        assertEquals("0", f.getDelFlag());
        assertEquals("0", f.getRecycleFlag());
        assertEquals("0", f.getIsPublic());
        assertNotNull(f.getCreateTime());
        assertNull(f.getFileSize());
        assertNull(f.getFileSuffix());
        assertNull(f.getFilePath());
    }

    @Test
    void 全参构造器43参含fileMd5() {
        // 修复后：43 字段对 43 参，fileMd5 按字段声明顺序位于 fileSuffix 之后，可直接构造赋值。
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileLibrary f = new FileLibrary(1L, "n", 2L, "file", "docx", "md5",
                "href", "path", 3L, 1, "/p", "orig", 5, "0",
                "0", "num", "1", 8L, "lt", "1", "desc", "[]", 7,
                "cb", t, "ub", t, "tc", "rm", "cover", "title", 12,
                "tb", "bc", "bi", "layout", 2, "cat", "icon", "color", "st",
                1, t);
        assertEquals("md5", f.getFileMd5());
        assertEquals("href", f.getFileHref());
        assertEquals("orig", f.getFileOrigUrl());
        assertEquals("num", f.getFileNum());
        assertEquals(1, f.getFileExists());
        // builder 路径不受影响
        assertEquals("md5", FileLibrary.builder().fileMd5("md5").build().getFileMd5());
    }

    // ==================== 类型与标志判定（null 安全口径） ====================

    @Test
    void 类型判定_非folder一律视为文件() {
        FileLibrary f = new FileLibrary();
        assertFalse(f.isFolder());
        assertTrue(f.isFile()); // fileType 为 null 也算文件（!isFolder 口径）
        f.setFileType("folder");
        assertTrue(f.isFolder());
        assertFalse(f.isFile());
        f.setFileType("video");
        assertFalse(f.isFolder());
        assertTrue(f.isFile());
    }

    @Test
    void 标志判定_null视为否() {
        FileLibrary f = new FileLibrary();
        assertFalse(f.isDeleted());
        assertFalse(f.isInRecycleBin());
        assertFalse(f.isPublic());
        f.setDelFlag("1");
        f.setRecycleFlag("1");
        assertTrue(f.isDeleted());
        assertTrue(f.isInRecycleBin());
        f.setPublic(true);
        assertTrue(f.isPublic());
        f.setPublic(false);
        assertFalse(f.isPublic());
        assertEquals("0", f.getIsPublic());
    }

    // ==================== 状态流转 ====================

    @Test
    void 删除与回收站流转_均刷新更新时间() {
        FileLibrary f = new FileLibrary();
        f.markDeleted();
        assertEquals("1", f.getDelFlag());
        assertNotNull(f.getUpdateTime());

        f.setUpdateTime(null);
        f.moveToRecycleBin();
        assertEquals("1", f.getRecycleFlag());
        assertNotNull(f.getUpdateTime());

        f.setUpdateTime(null);
        f.restoreFromRecycleBin();
        assertEquals("0", f.getRecycleFlag());
        assertNotNull(f.getUpdateTime());

        FileLibrary g = new FileLibrary();
        g.permanentDelete();
        assertEquals("1", g.getDelFlag());
        assertNotNull(g.getUpdateTime());
        // 现状：permanentDelete 不清 recycleFlag
        assertNull(g.getRecycleFlag());
    }

    @Test
    void 重命名_空与null静默忽略() {
        FileLibrary f = new FileLibrary();
        f.setFileName("old");
        f.rename(null);
        assertEquals("old", f.getFileName());
        assertNull(f.getUpdateTime());
        f.rename("");
        assertEquals("old", f.getFileName());
        assertNull(f.getUpdateTime());
        f.rename("new");
        assertEquals("new", f.getFileName());
        assertNotNull(f.getUpdateTime());
    }

    @Test
    void 移动_三字段齐更新() {
        FileLibrary f = new FileLibrary();
        f.moveTo(5L, 3, "/a/b");
        assertEquals(5L, f.getFileParentId());
        assertEquals(3, f.getFileFloor());
        assertEquals("/a/b", f.getFileParentPath());
        assertNotNull(f.getUpdateTime());
        // 现状：允许 null 目标（回根目录口径）
        f.moveTo(null, null, null);
        assertNull(f.getFileParentId());
        assertNull(f.getFileFloor());
        assertNull(f.getFileParentPath());
    }

    @Test
    void 版本号自增_null起步为1() {
        FileLibrary f = new FileLibrary();
        f.incrementVersion();
        assertEquals(1, f.getVersionNum());
        f.incrementVersion();
        assertEquals(2, f.getVersionNum());
        assertNotNull(f.getUpdateTime());
        // 现状对比：FileLibrary 的 getVersionNum 不做 null 兜底（FileRecord 才兜底为 1）
        assertNull(new FileLibrary().getVersionNum());
    }

    @Test
    void 更新大小_描述_标签_URL() {
        FileLibrary f = new FileLibrary();
        f.updateSize(9L);
        assertEquals(9L, f.getFileSize());
        f.setDescription("d");
        assertEquals("d", f.getDescription());
        f.setTags("[1]");
        assertEquals("[1]", f.getTags());
        f.setFileUrls("h", "o");
        assertEquals("h", f.getFileHref());
        assertEquals("o", f.getFileOrigUrl());
        assertNotNull(f.getUpdateTime());
    }

    // ==================== 派生属性 ====================

    @Test
    void 扩展名_去点口径() {
        FileLibrary f = new FileLibrary();
        assertEquals("", f.getExtension());
        f.setFileSuffix("");
        assertEquals("", f.getExtension());
        f.setFileSuffix(".docx");
        assertEquals("docx", f.getExtension());
        f.setFileSuffix("docx");
        assertEquals("docx", f.getExtension());
        f.setFileSuffix(".");
        assertEquals("", f.getExtension());
    }

    @Test
    void 可读大小_边界与单位() {
        FileLibrary f = new FileLibrary();
        assertEquals("0 B", f.getReadableSize());
        f.setFileSize(0L);
        assertEquals("0 B", f.getReadableSize());
        f.setFileSize(-5L);
        assertEquals("0 B", f.getReadableSize());
        f.setFileSize(512L);
        assertEquals("512.00 B", f.getReadableSize());
        f.setFileSize(1024L);
        assertEquals("1.00 KB", f.getReadableSize());
        f.setFileSize(1536L);
        assertEquals("1.50 KB", f.getReadableSize());
        f.setFileSize(1024L * 1024);
        assertEquals("1.00 MB", f.getReadableSize());
        f.setFileSize(1024L * 1024 * 1024);
        assertEquals("1.00 GB", f.getReadableSize());
        f.setFileSize(1024L * 1024 * 1024 * 1024);
        assertEquals("1.00 TB", f.getReadableSize());
        // 超过 TB 不再进位，封顶 TB
        f.setFileSize(1024L * 1024 * 1024 * 1024 * 1024);
        assertEquals("1024.00 TB", f.getReadableSize());
    }

    @Test
    void 完整路径_拼接现状() {
        FileLibrary f = new FileLibrary();
        f.setFileName("a.txt");
        assertEquals("/a.txt", f.getFullPath());
        f.setFileParentPath("");
        assertEquals("/a.txt", f.getFullPath());
        f.setFileParentPath("/root");
        assertEquals("/root/a.txt", f.getFullPath());
        // 现状：父路径为 "/" 时会产生双斜杠，不做归一化
        f.setFileParentPath("/");
        assertEquals("//a.txt", f.getFullPath());
    }

    // ==================== 移动/删除许可 ====================

    @Test
    void 可移动判定_仅拦截自身() {
        FileLibrary f = new FileLibrary();
        f.setId(1L);
        f.setFileType("folder");
        assertFalse(f.canMoveTo(1L));
        // 聚合内只拦自身；子孙环检测在服务层 FileManagerDomainService.canMoveTo 经仓储完成
        assertTrue(f.canMoveTo(2L));
        f.setFileType("file");
        assertTrue(f.canMoveTo(2L));
        // null 目标视为回根目录，允许
        assertTrue(f.canMoveTo(null));
    }

    @Test
    void 可移动判定_id为null视为可移动() {
        // 修复后：未落库实体（id=null）不再 NPE，视为可移动。
        FileLibrary f = new FileLibrary();
        assertTrue(f.canMoveTo(2L));
        assertTrue(f.canMoveTo(null));
    }

    @Test
    void 可删除判定_所有者或私有() {
        FileLibrary f = new FileLibrary();
        f.setDelFlag("1");
        assertFalse(f.canBeDeletedBy("u1", true)); // 已删除一律 false
        f.setDelFlag("0");
        assertTrue(f.canBeDeletedBy("u1", true)); // 所有者
        // 现状：isPublic 无普通 setter，只能经 setPublic(boolean)/builder 赋值
        f.setPublic(false);
        assertTrue(f.canBeDeletedBy("u2", false)); // 非所有者但私有
        f.setPublic(true);
        assertFalse(f.canBeDeletedBy("u2", false)); // 公开且非所有者
        FileLibrary nullPublic = FileLibrary.builder().delFlag("0").isPublic(null).build();
        assertFalse(nullPublic.canBeDeletedBy("u2", false)); // isPublic 为 null 视为不可删（非所有者）
        assertTrue(nullPublic.canBeDeletedBy("u1", true));
    }

    // ==================== equals/hashCode/toString 现状 ====================

    @Test
    void equals与hashCode_仅按id且null永不相等() {
        FileLibrary a = FileLibrary.builder().id(1L).fileName("x").build();
        FileLibrary b = FileLibrary.builder().id(1L).fileName("y").build();
        FileLibrary c = FileLibrary.builder().id(2L).build();
        assertEquals(a, b);
        assertNotEquals(a, c);
        assertEquals(a, a);
        assertNotEquals(a, null);
        assertNotEquals(a, "str");
        // 现状：id 为 null 的两个实例互不相等
        assertNotEquals(new FileLibrary(), new FileLibrary());
        // 现状：hashCode 为类常量，与字段无关
        assertEquals(a.hashCode(), c.hashCode());
        assertEquals(new FileLibrary().hashCode(), a.hashCode());
    }

    @Test
    void toString_形状锁定() {
        FileLibrary f = FileLibrary.builder().id(1L).fileName("a.txt").fileType("file").build();
        assertEquals("FileLibrary{id=1, fileName='a.txt', fileType='file'}", f.toString());
    }

    @Test
    void 常量口径() {
        assertEquals("file", FileLibrary.TYPE_FILE);
        assertEquals("folder", FileLibrary.TYPE_FOLDER);
        assertEquals("1", FileLibrary.FLAG_YES);
        assertEquals("0", FileLibrary.FLAG_NO);
    }
}