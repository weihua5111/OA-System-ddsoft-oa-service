package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DataSelectorUser 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class DataSelectorUserTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        DataSelectorUser u = DataSelectorUser.builder()
                .id(1L).selectorId(2L).userId("u1").userName("张三")
                .deptId("d1").deptName("研发").autoAssign("1").remark("r")
                .createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, u.getId());
        assertEquals(2L, u.getSelectorId());
        assertEquals("u1", u.getUserId());
        assertEquals("张三", u.getUserName());
        assertEquals("d1", u.getDeptId());
        assertEquals("研发", u.getDeptName());
        assertEquals("1", u.getAutoAssign());
        assertEquals("r", u.getRemark());
        assertEquals("cb", u.getCreateBy());
        assertEquals(t, u.getCreateTime());
        assertEquals("ub", u.getUpdateBy());
        assertEquals(t, u.getUpdateTime());
        assertEquals("0", u.getDelFlag());
        assertEquals("t1", u.getTenantCode());
        u.setAutoAssign("0");
        assertEquals("0", u.getAutoAssign());
    }

    @Test
    void 无参构造器_默认值全null() {
        DataSelectorUser u = new DataSelectorUser();
        assertNull(u.getId());
        assertNull(u.getSelectorId());
        assertNull(u.getAutoAssign());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        DataSelectorUser a = DataSelectorUser.builder().id(1L).userId("u").build();
        DataSelectorUser b = DataSelectorUser.builder().id(1L).userId("u").build();
        DataSelectorUser c = DataSelectorUser.builder().id(1L).userId("v").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("userId=u"));
    }
}