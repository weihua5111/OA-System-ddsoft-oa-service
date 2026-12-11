package org.flowengine.home.domain.model.home.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 选择器展示名值对象单元测试。
 * 锁定昵称优先、空白回落账号的单一真源口径。
 */
@Tag("dev")
@Tag("local")
class SelectorDisplayNameTest {

    @Test
    void 展示名_昵称非空白优先() {
        assertEquals("张三", SelectorDisplayName.resolve("张三", "zhangsan"));
    }

    @Test
    void 展示名_null与空白昵称回落账号() {
        assertEquals("zhangsan", SelectorDisplayName.resolve(null, "zhangsan"));
        assertEquals("zhangsan", SelectorDisplayName.resolve("", "zhangsan"));
        assertEquals("zhangsan", SelectorDisplayName.resolve("   ", "zhangsan"));
    }

    @Test
    void 展示名_双null落null() {
        assertNull(SelectorDisplayName.resolve(null, null));
    }

    @Test
    void 展示名_昵称空白且账号null落null() {
        assertNull(SelectorDisplayName.resolve(" ", null));
    }
}