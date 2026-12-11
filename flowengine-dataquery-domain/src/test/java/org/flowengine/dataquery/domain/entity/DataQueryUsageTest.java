package org.flowengine.dataquery.domain.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 查询次数计数实体单元测试：剩余判定（limit<=0 视为不限，null 计数按 0）。
 */
@Tag("dev")
@Tag("local")
class DataQueryUsageTest {

    @Test
    void 剩余_不限次数恒有余() {
        assertTrue(new DataQueryUsage().setUsedCount(999).hasRemaining(0));
        assertTrue(new DataQueryUsage().setUsedCount(999).hasRemaining(-1));
    }

    @Test
    void 剩余_null计数按0() {
        assertTrue(new DataQueryUsage().hasRemaining(1));
    }

    @Test
    void 剩余_用到上限即无余() {
        assertFalse(new DataQueryUsage().setUsedCount(5).hasRemaining(5));
        assertTrue(new DataQueryUsage().setUsedCount(4).hasRemaining(5));
        assertFalse(new DataQueryUsage().setUsedCount(6).hasRemaining(5));
    }
}