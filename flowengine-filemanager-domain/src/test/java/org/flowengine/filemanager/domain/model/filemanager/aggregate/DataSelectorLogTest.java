package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DataSelectorLog 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class DataSelectorLogTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        DataSelectorLog l = DataSelectorLog.builder()
                .id(1L).queryUserId("u1").queryUserName("张三").queryTime(t)
                .queryKeyword("k").queryResult("[]").orderId(2L).selectorName("s")
                .remark("r").createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, l.getId());
        assertEquals("u1", l.getQueryUserId());
        assertEquals("张三", l.getQueryUserName());
        assertEquals(t, l.getQueryTime());
        assertEquals("k", l.getQueryKeyword());
        assertEquals("[]", l.getQueryResult());
        assertEquals(2L, l.getOrderId());
        assertEquals("s", l.getSelectorName());
        assertEquals("r", l.getRemark());
        assertEquals("cb", l.getCreateBy());
        assertEquals(t, l.getCreateTime());
        assertEquals("ub", l.getUpdateBy());
        assertEquals(t, l.getUpdateTime());
        assertEquals("0", l.getDelFlag());
        assertEquals("t1", l.getTenantCode());
        l.setQueryKeyword("k2");
        assertEquals("k2", l.getQueryKeyword());
    }

    @Test
    void 无参构造器_默认值全null() {
        DataSelectorLog l = new DataSelectorLog();
        assertNull(l.getId());
        assertNull(l.getQueryUserId());
        assertNull(l.getOrderId());
        assertNull(l.getDelFlag());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        DataSelectorLog a = DataSelectorLog.builder().id(1L).queryKeyword("k").build();
        DataSelectorLog b = DataSelectorLog.builder().id(1L).queryKeyword("k").build();
        DataSelectorLog c = DataSelectorLog.builder().id(1L).queryKeyword("x").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("queryKeyword=k"));
    }
}