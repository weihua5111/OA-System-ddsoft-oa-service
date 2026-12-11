package org.flowengine.reservation.domain.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 时段例外实体的覆盖与资源匹配测试。
 *
 * <p>规则原在 SlotInventoryApplicationService 的静态私有方法里。
 * 覆盖判定必须是「相交」而非「完全包含」——有一半停诊的时段整档剔除；
 * 资源匹配必须区分服务级与资源级例外，否则会把别的资源名额也改了。
 */
@Tag("dev")
class FeRsvSlotExceptionTest {

    private FeRsvSlot slot(Long resourceId, LocalTime start, LocalTime end) {
        return new FeRsvSlot().setResourceId(resourceId).setStartTime(start).setEndTime(end);
    }

    // ---------- covers ----------

    @Test
    void 未填时间范围的例外按整日覆盖() {
        FeRsvSlotException e = new FeRsvSlotException().setExceptionType("partial");
        assertTrue(e.covers(slot(null, LocalTime.of(9, 0), LocalTime.of(10, 0))));
        assertTrue(e.setTimeFrom(LocalTime.of(10, 0))
                .covers(slot(null, LocalTime.of(9, 0), LocalTime.of(10, 0))),
                "只填一端仍按整日处理");
    }

    @Test
    void 部分相交即覆盖整档剔除() {
        FeRsvSlotException e = new FeRsvSlotException().setExceptionType("partial")
                .setTimeFrom(LocalTime.of(10, 0)).setTimeTo(LocalTime.of(11, 0));
        // 09:30-10:30 有一半落在关闭区间内，必须整档剔除
        assertTrue(e.covers(slot(null, LocalTime.of(9, 30), LocalTime.of(10, 30))));
        assertTrue(e.covers(slot(null, LocalTime.of(10, 30), LocalTime.of(11, 30))));
        assertTrue(e.covers(slot(null, LocalTime.of(9, 0), LocalTime.of(12, 0))));
        assertTrue(e.covers(slot(null, LocalTime.of(10, 15), LocalTime.of(10, 45))));
    }

    @Test
    void 边界相接不算覆盖() {
        FeRsvSlotException e = new FeRsvSlotException().setExceptionType("partial")
                .setTimeFrom(LocalTime.of(10, 0)).setTimeTo(LocalTime.of(11, 0));
        // 09:00-10:00 与 10:00-11:00 仅在边界相接，不剔除
        assertFalse(e.covers(slot(null, LocalTime.of(9, 0), LocalTime.of(10, 0))));
        assertFalse(e.covers(slot(null, LocalTime.of(11, 0), LocalTime.of(12, 0))));
    }

    // ---------- matchesResource ----------

    @Test
    void 服务级例外作用于全部资源与服务级时段() {
        FeRsvSlotException e = new FeRsvSlotException().setResourceId(null);
        assertTrue(e.matchesResource(slot(2001L, LocalTime.of(9, 0), LocalTime.of(10, 0))));
        assertTrue(e.matchesResource(slot(null, LocalTime.of(9, 0), LocalTime.of(10, 0))));
    }

    @Test
    void 资源级例外只作用于自己的时段() {
        FeRsvSlotException e = new FeRsvSlotException().setResourceId(2001L);
        assertTrue(e.matchesResource(slot(2001L, LocalTime.of(9, 0), LocalTime.of(10, 0))));
        assertFalse(e.matchesResource(slot(2002L, LocalTime.of(9, 0), LocalTime.of(10, 0))));
        assertFalse(e.matchesResource(slot(null, LocalTime.of(9, 0), LocalTime.of(10, 0))),
                "资源级例外不得改服务级公共库存");
    }
}