package org.flowengine.notice.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261212-chenweihua
 * 用户选项新增判定：null 与空串都视为新增，非空 id 走更新。
 */
@Tag("dev")
class SysNoticeOptionsTest {

    @Test
    void 无id视为新增() {
        assertTrue(new SysNoticeOptions().isNew());
        assertTrue(new SysNoticeOptions().setId("").isNew());
    }

    @Test
    void 有id视为更新() {
        assertFalse(new SysNoticeOptions().setId("opt-1").isNew());
    }
}