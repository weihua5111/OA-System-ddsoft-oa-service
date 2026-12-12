package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UserBrowse 聚合行为锁定测试（纯数据 + 浏览/设备类型常量）。
 */
@Tag("dev")
@Tag("local")
class UserBrowseTest {

    @Test
    void builder与setter_字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        UserBrowse b = UserBrowse.builder()
                .id(1L).userId("u1").browseType(UserBrowse.BROWSE_TYPE_FILE).browseId(2L)
                .browseTime(t).ipAddress("1.2.3.4").deviceType(UserBrowse.DEVICE_TYPE_PC)
                .userAgent("ua").browseDuration(30)
                .createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, b.getId());
        assertEquals("u1", b.getUserId());
        assertEquals("file", b.getBrowseType());
        assertEquals(2L, b.getBrowseId());
        assertEquals(t, b.getBrowseTime());
        assertEquals("1.2.3.4", b.getIpAddress());
        assertEquals("pc", b.getDeviceType());
        assertEquals("ua", b.getUserAgent());
        assertEquals(30, b.getBrowseDuration());
        assertEquals("cb", b.getCreateBy());
        assertEquals("ub", b.getUpdateBy());
        assertEquals("0", b.getDelFlag());
        assertEquals("t1", b.getTenantCode());
        b.setBrowseType(UserBrowse.BROWSE_TYPE_LIBRARY);
        assertEquals("library", b.getBrowseType());
    }

    @Test
    void 无参构造器_默认值全null() {
        UserBrowse b = new UserBrowse();
        assertNull(b.getId());
        assertNull(b.getUserId());
        assertNull(b.getBrowseType());
        assertNull(b.getBrowseDuration());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        UserBrowse a = UserBrowse.builder().id(1L).userId("u").build();
        UserBrowse b = UserBrowse.builder().id(1L).userId("u").build();
        UserBrowse c = UserBrowse.builder().id(1L).userId("v").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("userId=u"));
    }

    @Test
    void 浏览与设备类型常量口径() {
        assertEquals("file", UserBrowse.BROWSE_TYPE_FILE);
        assertEquals("folder", UserBrowse.BROWSE_TYPE_FOLDER);
        assertEquals("library", UserBrowse.BROWSE_TYPE_LIBRARY);
        assertEquals("pc", UserBrowse.DEVICE_TYPE_PC);
        assertEquals("mobile", UserBrowse.DEVICE_TYPE_MOBILE);
        assertEquals("tablet", UserBrowse.DEVICE_TYPE_TABLET);
    }
}