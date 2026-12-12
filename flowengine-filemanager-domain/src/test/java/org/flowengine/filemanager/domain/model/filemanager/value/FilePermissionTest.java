package org.flowengine.filemanager.domain.model.filemanager.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FilePermission 值对象行为锁定测试（位移撞位/级别全局扫描两处 quirk 已按裁决修复，锁新行为）。
 */
@Tag("dev")
@Tag("local")
class FilePermissionTest {

    @Test
    void 按编码查找_大小写敏感() {
        assertEquals(FilePermission.READ, FilePermission.fromCode("read"));
        assertEquals(FilePermission.DOWNLOAD, FilePermission.fromCode("download"));
        assertEquals(FilePermission.EDIT, FilePermission.fromCode("edit"));
        assertEquals(FilePermission.DELETE, FilePermission.fromCode("delete"));
        assertEquals(FilePermission.CREATE, FilePermission.fromCode("create"));
        assertEquals(FilePermission.OWNER, FilePermission.fromCode("owner"));
        assertEquals(FilePermission.LOGGER, FilePermission.fromCode("logger"));
        assertNull(FilePermission.fromCode(null));
        assertNull(FilePermission.fromCode("unknown"));
        assertNull(FilePermission.fromCode("READ")); // 大小写敏感
    }

    @Test
    void 权限标志判定_仅字面1为有权限() {
        assertTrue(FilePermission.hasPermission("1"));
        assertFalse(FilePermission.hasPermission("0"));
        assertFalse(FilePermission.hasPermission(null));
        assertFalse(FilePermission.hasPermission(""));
        assertFalse(FilePermission.hasPermission("2"));
        assertFalse(FilePermission.hasPermission("true"));
    }

    @Test
    void 各能力判定_全部委托同一标志口径() {
        assertTrue(FilePermission.isOwner("1"));
        assertTrue(FilePermission.canRead("1"));
        assertTrue(FilePermission.canDownload("1"));
        assertTrue(FilePermission.canEdit("1"));
        assertTrue(FilePermission.canDelete("1"));
        assertTrue(FilePermission.canCreate("1"));
        assertTrue(FilePermission.canReadLogger("1"));
        assertFalse(FilePermission.isOwner("0"));
        assertFalse(FilePermission.canRead(null));
        assertFalse(FilePermission.canDownload("0"));
        assertFalse(FilePermission.canEdit(null));
        assertFalse(FilePermission.canDelete("0"));
        assertFalse(FilePermission.canCreate(null));
        assertFalse(FilePermission.canReadLogger("0"));
    }

    @Test
    void 级别判定_按具体权限位而非全局扫描() {
        // 修复后：hasLevel 必须指明具体权限，flag=1 且该权限 level>=要求才 true。
        // 旧 quirk（flag=1 时 <=6 恒 true、>=7 恒 false，不区分权限）已消除。
        assertTrue(FilePermission.hasLevel(FilePermission.READ, "1", 1));
        assertFalse(FilePermission.hasLevel(FilePermission.READ, "1", 2));
        assertTrue(FilePermission.hasLevel(FilePermission.EDIT, "1", 3));
        assertFalse(FilePermission.hasLevel(FilePermission.EDIT, "1", 4));
        assertTrue(FilePermission.hasLevel(FilePermission.LOGGER, "1", 6));
        assertTrue(FilePermission.hasLevel(FilePermission.OWNER, "1", 7));
        assertTrue(FilePermission.hasLevel(FilePermission.OWNER, "1", 1));
        assertFalse(FilePermission.hasLevel(FilePermission.LOGGER, "1", 7));
        // 标志为 0/null/非法 或权限为 null 一律 false
        assertFalse(FilePermission.hasLevel(FilePermission.OWNER, "0", 1));
        assertFalse(FilePermission.hasLevel(FilePermission.READ, null, 1));
        assertFalse(FilePermission.hasLevel(FilePermission.READ, "2", 1));
        assertFalse(FilePermission.hasLevel(null, "1", 1));
    }

    @Test
    void 权限掩码_按level位移() {
        assertEquals(0, FilePermission.getPermissionMask(null, null, null, null, null, null));
        assertEquals(0, FilePermission.getPermissionMask("0", "0", "0", "0", "0", "0"));
        assertEquals(1 << 1, FilePermission.getPermissionMask("1", "0", "0", "0", "0", "0")); // read=2
        assertEquals(1 << 2, FilePermission.getPermissionMask("0", "1", "0", "0", "0", "0")); // download=4
        assertEquals(1 << 3, FilePermission.getPermissionMask("0", "0", "1", "0", "0", "0")); // edit=8
        assertEquals(1 << 4, FilePermission.getPermissionMask("0", "0", "0", "1", "0", "0")); // delete=16
        assertEquals(1 << 5, FilePermission.getPermissionMask("0", "0", "0", "0", "1", "0")); // create=32
    }

    @Test
    void 权限掩码_OWNER独立位7不再与edit撞位() {
        // 修复后：OWNER.level=7，1<<7=128 为独立位，不再被 mod 32 折叠到 EDIT(level=3) 的 8。
        int ownerOnly = FilePermission.getPermissionMask("0", "0", "0", "0", "0", "1");
        int editOnly = FilePermission.getPermissionMask("0", "0", "1", "0", "0", "0");
        assertEquals(1 << 7, ownerOnly);
        assertNotEquals(editOnly, ownerOnly);
        // 全开掩码 = 2|4|8|16|32|128 = 190（owner 贡献独立位）
        assertEquals(190, FilePermission.getPermissionMask("1", "1", "1", "1", "1", "1"));
        // owner+edit 组合两位齐全
        assertEquals((1 << 3) | (1 << 7), FilePermission.getPermissionMask("0", "0", "1", "0", "0", "1"));
    }

    @Test
    void 全权限判定_五项与运算() {
        assertTrue(FilePermission.hasAllPermissions("1", "1", "1", "1", "1"));
        assertFalse(FilePermission.hasAllPermissions("0", "1", "1", "1", "1"));
        assertFalse(FilePermission.hasAllPermissions("1", "1", "1", "1", "0"));
        assertFalse(FilePermission.hasAllPermissions(null, "1", "1", "1", "1"));
    }

    @Test
    void 默认标志数组_所有者全1非所有者全0() {
        assertArrayEquals(new String[]{"1", "1", "1", "1", "1", "1", "1"},
                FilePermission.getDefaultFlags(true));
        assertArrayEquals(new String[]{"0", "0", "0", "0", "0", "0", "0"},
                FilePermission.getDefaultFlags(false));
    }

    @Test
    void 枚举编码名称级别口径() {
        assertEquals("read", FilePermission.READ.getCode());
        assertEquals("读取", FilePermission.READ.getName());
        assertEquals(1, FilePermission.READ.getLevel());
        assertEquals(2, FilePermission.DOWNLOAD.getLevel());
        assertEquals(3, FilePermission.EDIT.getLevel());
        assertEquals(4, FilePermission.DELETE.getLevel());
        assertEquals(5, FilePermission.CREATE.getLevel());
        assertEquals(6, FilePermission.LOGGER.getLevel());
        assertEquals(7, FilePermission.OWNER.getLevel());
        assertEquals("日志读取", FilePermission.LOGGER.getName());
        assertEquals(7, FilePermission.values().length);
    }
}