package org.flowengine.filemanager.domain.model.filemanager.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ShareStatus 值对象行为锁定测试（只锁现状）。
 */
@Tag("dev")
@Tag("local")
class ShareStatusTest {

    @Test
    void 按编码查找() {
        assertEquals(ShareStatus.VALID, ShareStatus.fromCode("valid"));
        assertEquals(ShareStatus.EXPIRED, ShareStatus.fromCode("expired"));
        assertEquals(ShareStatus.NOT_EFFECTIVE, ShareStatus.fromCode("not_effective"));
        assertEquals(ShareStatus.DELETED, ShareStatus.fromCode("deleted"));
        assertEquals(ShareStatus.CANCELLED, ShareStatus.fromCode("cancelled"));
        assertNull(ShareStatus.fromCode(null));
        assertNull(ShareStatus.fromCode("VALID")); // 大小写敏感
        assertNull(ShareStatus.fromCode("unknown"));
    }

    @Test
    void 可用与失效判定_未知编码两边都不算() {
        assertTrue(ShareStatus.isAvailable("valid"));
        assertFalse(ShareStatus.isAvailable("expired"));
        assertFalse(ShareStatus.isAvailable(null));
        assertFalse(ShareStatus.isAvailable("unknown"));

        assertTrue(ShareStatus.isUnavailable("expired"));
        assertTrue(ShareStatus.isUnavailable("not_effective"));
        assertTrue(ShareStatus.isUnavailable("deleted"));
        assertTrue(ShareStatus.isUnavailable("cancelled"));
        assertFalse(ShareStatus.isUnavailable("valid"));
        assertFalse(ShareStatus.isUnavailable(null));
        assertFalse(ShareStatus.isUnavailable("unknown"));
    }

    @Test
    void 实例判定() {
        assertTrue(ShareStatus.VALID.isValid());
        assertFalse(ShareStatus.EXPIRED.isValid());
        assertTrue(ShareStatus.EXPIRED.isExpired());
        assertFalse(ShareStatus.VALID.isExpired());
        assertTrue(ShareStatus.DELETED.isDeleted());
        assertFalse(ShareStatus.CANCELLED.isDeleted());
    }

    @Test
    void 状态推导_优先级删除大于未生效大于过期() {
        LocalDateTime past = LocalDateTime.now().minusDays(1);
        LocalDateTime future = LocalDateTime.now().plusDays(1);
        // 全空 → 有效
        assertEquals(ShareStatus.VALID, ShareStatus.determineStatus(null, null, null));
        assertEquals(ShareStatus.VALID, ShareStatus.determineStatus("0", null, null));
        // 已删除优先于一切
        assertEquals(ShareStatus.DELETED, ShareStatus.determineStatus("1", future, past));
        // 未生效优先于已过期
        assertEquals(ShareStatus.NOT_EFFECTIVE, ShareStatus.determineStatus("0", future, past));
        // 已过期
        assertEquals(ShareStatus.EXPIRED, ShareStatus.determineStatus("0", past, past));
        // 生效且未过期
        assertEquals(ShareStatus.VALID, ShareStatus.determineStatus("0", past, future));
        // delFlag 非 1 均按未删除处理
        assertEquals(ShareStatus.VALID, ShareStatus.determineStatus("2", null, null));
    }

    @Test
    void 编码与描述口径() {
        assertEquals("valid", ShareStatus.VALID.getCode());
        assertEquals("有效", ShareStatus.VALID.getDescription());
        assertEquals("expired", ShareStatus.EXPIRED.getCode());
        assertEquals("已过期", ShareStatus.EXPIRED.getDescription());
        assertEquals("not_effective", ShareStatus.NOT_EFFECTIVE.getCode());
        assertEquals("未生效", ShareStatus.NOT_EFFECTIVE.getDescription());
        assertEquals("deleted", ShareStatus.DELETED.getCode());
        assertEquals("已删除", ShareStatus.DELETED.getDescription());
        assertEquals("cancelled", ShareStatus.CANCELLED.getCode());
        assertEquals("已取消", ShareStatus.CANCELLED.getDescription());
        assertEquals(5, ShareStatus.values().length);
    }
}