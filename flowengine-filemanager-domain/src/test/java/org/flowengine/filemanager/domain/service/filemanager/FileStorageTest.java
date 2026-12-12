package org.flowengine.filemanager.domain.service.filemanager;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileStorage 存储端口锁定测试。
 *
 * <p>口径：FileStorage 是纯接口（存储抽象端口），无领域行为可锁；
 * 实现（LocalFileStorage 等）在 infrastructure 层测试。此处仅锁命名空间常量，
 * 该常量是跨层落盘路径约定的一部分，改动会破坏存量文件寻址。</p>
 */
@Tag("dev")
@Tag("local")
class FileStorageTest {

    @Test
    void 存储命名空间常量口径() {
        assertEquals("filemanager", FileStorage.MODULE_FILEMANAGER);
    }

    @Test
    void 端口为接口_不承载实现() {
        assertTrue(FileStorage.class.isInterface());
    }
}