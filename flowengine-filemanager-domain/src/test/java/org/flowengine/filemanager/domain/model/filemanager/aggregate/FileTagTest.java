package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileTag 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileTagTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileTag tag = FileTag.builder()
                .id(1L).tagName("重要").color("#ff0000")
                .createBy("u1").createTime(t).tenantId("t1")
                .build();
        assertEquals(1L, tag.getId());
        assertEquals("重要", tag.getTagName());
        assertEquals("#ff0000", tag.getColor());
        assertEquals("u1", tag.getCreateBy());
        assertEquals(t, tag.getCreateTime());
        assertEquals("t1", tag.getTenantId()); // 现状：本聚合用 tenantId 而非 tenantCode
        tag.setColor("#00ff00");
        assertEquals("#00ff00", tag.getColor());
    }

    @Test
    void 无参与全参构造器_默认值口径() {
        FileTag tag = new FileTag();
        assertNull(tag.getId());
        assertNull(tag.getTagName());
        assertNull(tag.getColor());
        FileTag full = new FileTag(1L, "n", "c", "cb", null, "t");
        assertEquals("n", full.getTagName());
        assertEquals("c", full.getColor());
        assertEquals("t", full.getTenantId());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileTag a = FileTag.builder().id(1L).tagName("n").build();
        FileTag b = FileTag.builder().id(1L).tagName("n").build();
        FileTag c = FileTag.builder().id(1L).tagName("m").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("tagName=n"));
    }
}