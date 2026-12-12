package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileComment 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileCommentTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileComment c = FileComment.builder()
                .id(1L).fileId(2L).parentId(3L).content("好").atUsers("u1,u2")
                .createBy("cb").createTime(t).updateTime(t).delFlag("0").tenantId("t1")
                .build();
        assertEquals(1L, c.getId());
        assertEquals(2L, c.getFileId());
        assertEquals(3L, c.getParentId());
        assertEquals("好", c.getContent());
        assertEquals("u1,u2", c.getAtUsers());
        assertEquals("cb", c.getCreateBy());
        assertEquals(t, c.getCreateTime());
        assertEquals(t, c.getUpdateTime());
        assertEquals("0", c.getDelFlag());
        assertEquals("t1", c.getTenantId()); // 现状：本聚合用 tenantId 而非 tenantCode
        c.setContent("改");
        assertEquals("改", c.getContent());
    }

    @Test
    void 无参构造器_默认值全null() {
        FileComment c = new FileComment();
        assertNull(c.getId());
        assertNull(c.getParentId());
        assertNull(c.getContent());
        assertNull(c.getTenantId());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileComment a = FileComment.builder().id(1L).content("x").build();
        FileComment b = FileComment.builder().id(1L).content("x").build();
        FileComment c = FileComment.builder().id(1L).content("y").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("content=x"));
    }
}