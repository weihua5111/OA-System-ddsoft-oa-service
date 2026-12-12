package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileShareUser 聚合行为锁定测试（纯数据；@Data+@Builder 无公开无参构造器）。
 */
@Tag("dev")
@Tag("local")
class FileShareUserTest {

    @Test
    void builder_字段往返() {
        FileShareUser u = FileShareUser.builder()
                .id(1L).shareId(2L).shareCode("c12").userId("u1").userName("张三")
                .userType("user").readFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, u.getId());
        assertEquals(2L, u.getShareId());
        assertEquals("c12", u.getShareCode());
        assertEquals("u1", u.getUserId());
        assertEquals("张三", u.getUserName());
        assertEquals("user", u.getUserType());
        assertEquals("0", u.getReadFlag());
        assertEquals("t1", u.getTenantCode());
    }

    @Test
    void setter往返_已读流转仅字段赋值无行为() {
        FileShareUser u = FileShareUser.builder().readFlag("0").build();
        u.setReadFlag("1");
        assertEquals("1", u.getReadFlag());
        u.setUserType("dept");
        u.setShareCode("nc");
        assertEquals("dept", u.getUserType());
        assertEquals("nc", u.getShareCode());
    }

    @Test
    void builder默认值_全null() {
        FileShareUser u = FileShareUser.builder().build();
        assertNull(u.getId());
        assertNull(u.getShareId());
        assertNull(u.getShareCode());
        assertNull(u.getUserId());
        assertNull(u.getUserName());
        assertNull(u.getUserType());
        assertNull(u.getReadFlag());
        assertNull(u.getTenantCode());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileShareUser a = FileShareUser.builder().id(1L).userId("u").build();
        FileShareUser b = FileShareUser.builder().id(1L).userId("u").build();
        FileShareUser c = FileShareUser.builder().id(1L).userId("v").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertTrue(a.toString().contains("userId=u"));
    }
}