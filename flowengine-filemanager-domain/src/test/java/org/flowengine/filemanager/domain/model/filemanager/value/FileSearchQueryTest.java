package org.flowengine.filemanager.domain.model.filemanager.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileSearchQuery 查询对象行为锁定测试（纯数据，锁默认值与访问器往返）。
 */
@Tag("dev")
@Tag("local")
class FileSearchQueryTest {

    @Test
    void 默认值口径_引用字段全null分页全0() {
        FileSearchQuery q = new FileSearchQuery();
        assertNull(q.getKeyword());
        assertNull(q.getFileType());
        assertNull(q.getUserId());
        assertNull(q.getCreateTimeStart());
        assertNull(q.getCreateTimeEnd());
        assertNull(q.getSizeMin());
        assertNull(q.getSizeMax());
        assertNull(q.getSortField());
        assertNull(q.getSortOrder());
        assertEquals(0, q.getOffset());
        assertEquals(0, q.getLimit());
    }

    @Test
    void 访问器往返_全字段() {
        FileSearchQuery q = new FileSearchQuery();
        q.setKeyword("合同");
        q.setFileType("pdf");
        q.setUserId("u1");
        q.setCreateTimeStart("2026-01-01 00:00:00");
        q.setCreateTimeEnd("2026-12-31 23:59:59");
        q.setSizeMin(10L);
        q.setSizeMax(1024L);
        q.setSortField("size");
        q.setSortOrder("asc");
        q.setOffset(20);
        q.setLimit(10);
        assertEquals("合同", q.getKeyword());
        assertEquals("pdf", q.getFileType());
        assertEquals("u1", q.getUserId());
        assertEquals("2026-01-01 00:00:00", q.getCreateTimeStart());
        assertEquals("2026-12-31 23:59:59", q.getCreateTimeEnd());
        assertEquals(10L, q.getSizeMin());
        assertEquals(1024L, q.getSizeMax());
        assertEquals("size", q.getSortField());
        assertEquals("asc", q.getSortOrder());
        assertEquals(20, q.getOffset());
        assertEquals(10, q.getLimit());
    }

    @Test
    void 白名单字段_对象层不做归一化_现状锁定() {
        // 口径：sortField/sortOrder 非法值的归一化由应用层负责，查询对象原样透传
        FileSearchQuery q = new FileSearchQuery();
        q.setSortField("drop table");
        q.setSortOrder("sideways");
        assertEquals("drop table", q.getSortField());
        assertEquals("sideways", q.getSortOrder());
    }

    @Test
    void equals现状_未重写即引用相等() {
        FileSearchQuery a = new FileSearchQuery();
        FileSearchQuery b = new FileSearchQuery();
        a.setKeyword("k");
        b.setKeyword("k");
        assertNotEquals(a, b); // 未重写 equals，同值不同实例不相等
        assertEquals(a, a);
    }
}