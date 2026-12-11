package org.flowengine.note.domain.model.note.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 操作记录实体单元测试。
 * 锁定浏览记录的类型与固定说明、操作记录的全字段透传与创建时间。
 */
@Tag("dev")
@Tag("local")
class NoteRecordTest {

    @Test
    void 浏览记录_类型2与固定说明() {
        NoteRecord record = new NoteRecord();
        record.initForView(9L, 1L, "127.0.0.1", "pc");
        assertEquals("2", record.getRecordType());
        assertEquals("View note", record.getRecordInfo());
        assertNotNull(record.getCreateTime());
    }

    @Test
    void 浏览记录_ip与驱动透传() {
        NoteRecord record = new NoteRecord();
        record.initForView(9L, 1L, "127.0.0.1", "app");
        assertEquals(9L, record.getNoteId());
        assertEquals(1L, record.getUserId());
        assertEquals("127.0.0.1", record.getAccIp());
        assertEquals("app", record.getAccDriver());
    }

    @Test
    void 操作记录_全字段透传() {
        NoteRecord record = new NoteRecord();
        record.initForOperation(9L, 1L, "5", "改了标题", "127.0.0.1", "web");
        assertEquals(9L, record.getNoteId());
        assertEquals(1L, record.getUserId());
        assertEquals("5", record.getRecordType());
        assertEquals("改了标题", record.getRecordInfo());
        assertEquals("127.0.0.1", record.getAccIp());
        assertEquals("web", record.getAccDriver());
        assertNotNull(record.getCreateTime());
    }

    @Test
    void 操作记录_null字段原样保留() {
        NoteRecord record = new NoteRecord();
        record.initForOperation(9L, 1L, null, null, null, null);
        assertNull(record.getRecordType());
        assertNull(record.getRecordInfo());
        assertNull(record.getAccIp());
        assertNull(record.getAccDriver());
    }
}