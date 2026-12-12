package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileAuth 聚合根行为锁定测试（只锁现状）。
 */
@Tag("dev")
@Tag("local")
class FileAuthTest {

    @Test
    void 用户权限工厂_默认全零() {
        FileAuth a = FileAuth.createUserAuth(1L, "u1", "张三", "admin", "t1");
        assertEquals(1L, a.getFileId());
        assertEquals("user", a.getAuthType());
        assertEquals("u1", a.getAuthObjId());
        assertEquals("张三", a.getAuthObjName());
        assertEquals("user", a.getAuthObjType());
        assertEquals("0", a.getReadAuth());
        assertEquals("0", a.getDownAuth());
        assertEquals("0", a.getEditAuth());
        assertEquals("0", a.getDelAuth());
        assertEquals("0", a.getCreateAuth());
        assertEquals("0", a.getOwnerAuth());
        assertEquals("0", a.getLoggerAuth());
        assertEquals("0", a.getInheritFlag());
        assertEquals("admin", a.getCreateBy());
        assertEquals("t1", a.getTenantCode());
        assertNotNull(a.getCreateTime());
        assertNull(a.getId());
        assertNull(a.getVersion());
    }

    @Test
    void 权限判定_null视为无权限() {
        FileAuth a = new FileAuth();
        assertFalse(a.hasReadAuth());
        assertFalse(a.hasDownAuth());
        assertFalse(a.hasEditAuth());
        assertFalse(a.hasDelAuth());
        assertFalse(a.hasCreateAuth());
        assertFalse(a.isOwner());
        assertFalse(a.hasLoggerAuth());
        assertFalse(a.isInherited());
    }

    @Test
    void 逐项授予与回收_均刷新更新时间() {
        FileAuth a = new FileAuth();
        a.grantReadAuth();
        assertTrue(a.hasReadAuth());
        assertNotNull(a.getUpdateTime());
        a.setUpdateTime(null);
        a.revokeReadAuth();
        assertFalse(a.hasReadAuth());
        assertEquals("0", a.getReadAuth());
        assertNotNull(a.getUpdateTime());

        a.grantDownAuth();
        assertTrue(a.hasDownAuth());
        a.revokeDownAuth();
        assertFalse(a.hasDownAuth());
        a.grantEditAuth();
        assertTrue(a.hasEditAuth());
        a.revokeEditAuth();
        assertFalse(a.hasEditAuth());
        a.grantDelAuth();
        assertTrue(a.hasDelAuth());
        a.revokeDelAuth();
        assertFalse(a.hasDelAuth());
        a.grantCreateAuth();
        assertTrue(a.hasCreateAuth());
        a.revokeCreateAuth();
        assertFalse(a.hasCreateAuth());
        a.grantOwnerAuth();
        assertTrue(a.isOwner());
        a.revokeOwnerAuth();
        assertFalse(a.isOwner());
        a.grantLoggerAuth();
        assertTrue(a.hasLoggerAuth());
        a.revokeLoggerAuth();
        assertFalse(a.hasLoggerAuth());
    }

    @Test
    void 继承标记流转() {
        FileAuth a = new FileAuth();
        a.markAsInherited();
        assertTrue(a.isInherited());
        assertEquals("1", a.getInheritFlag());
        assertNotNull(a.getUpdateTime());
        a.markAsNotInherited();
        assertFalse(a.isInherited());
        assertEquals("0", a.getInheritFlag());
    }

    @Test
    void 全量授予_不含继承标记() {
        FileAuth a = new FileAuth();
        a.grantAllAuth();
        assertTrue(a.hasReadAuth());
        assertTrue(a.hasDownAuth());
        assertTrue(a.hasEditAuth());
        assertTrue(a.hasDelAuth());
        assertTrue(a.hasCreateAuth());
        assertTrue(a.isOwner());
        assertTrue(a.hasLoggerAuth());
        // 现状：grantAllAuth 不动 inheritFlag
        assertNull(a.getInheritFlag());
        assertNotNull(a.getUpdateTime());
    }

    @Test
    void 全量回收_不含继承标记() {
        FileAuth a = FileAuth.builder()
                .readAuth("1").downAuth("1").editAuth("1").delAuth("1")
                .createAuth("1").ownerAuth("1").loggerAuth("1").inheritFlag("1")
                .build();
        a.revokeAllAuth();
        assertEquals("0", a.getReadAuth());
        assertEquals("0", a.getDownAuth());
        assertEquals("0", a.getEditAuth());
        assertEquals("0", a.getDelAuth());
        assertEquals("0", a.getCreateAuth());
        assertEquals("0", a.getOwnerAuth());
        assertEquals("0", a.getLoggerAuth());
        // 现状：revokeAllAuth 不动 inheritFlag
        assertEquals("1", a.getInheritFlag());
        assertNotNull(a.getUpdateTime());
    }

    @Test
    void builder与setter_字段往返抽样() {
        FileAuth a = FileAuth.builder()
                .id(1L).fileId(2L).authType("role").authObjId("r1").authObjName("角色")
                .authObjType("role").inheritFlag("1").tenantCode("t")
                .createBy("cb").updateBy("ub").version(3)
                .build();
        assertEquals(1L, a.getId());
        assertEquals("role", a.getAuthType());
        assertEquals("r1", a.getAuthObjId());
        assertEquals("角色", a.getAuthObjName());
        assertEquals(3, a.getVersion());
        a.setAuthType("dept");
        a.setAuthObjId("d1");
        a.setVersion(4);
        assertEquals("dept", a.getAuthType());
        assertEquals("d1", a.getAuthObjId());
        assertEquals(4, a.getVersion());
    }

    @Test
    void equals与hashCode_仅按id且null永不相等() {
        FileAuth a = FileAuth.builder().id(1L).authType("user").build();
        FileAuth b = FileAuth.builder().id(1L).authType("role").build();
        FileAuth c = FileAuth.builder().id(2L).build();
        assertEquals(a, b);
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertNotEquals(new FileAuth(), new FileAuth());
        assertEquals(a.hashCode(), c.hashCode());
    }

    @Test
    void toString_形状锁定() {
        FileAuth a = FileAuth.builder().id(1L).fileId(2L).authType("user").build();
        assertEquals("FileAuth{id=1, fileId=2, authType='user'}", a.toString());
    }

    @Test
    void 权限类型常量口径() {
        assertEquals("user", FileAuth.AUTH_TYPE_USER);
        assertEquals("role", FileAuth.AUTH_TYPE_ROLE);
        assertEquals("dept", FileAuth.AUTH_TYPE_DEPT);
        assertEquals("userGrade", FileAuth.AUTH_TYPE_USER_GRADE);
        assertEquals("deptGrade", FileAuth.AUTH_TYPE_DEPT_GRADE);
        assertEquals("companyGrade", FileAuth.AUTH_TYPE_COMPANY_GRADE);
        assertEquals("owner", FileAuth.AUTH_TYPE_OWNER);
        assertEquals("1", FileAuth.FLAG_YES);
        assertEquals("0", FileAuth.FLAG_NO);
    }
}