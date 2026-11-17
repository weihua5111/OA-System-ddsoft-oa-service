package org.flowengine.partner.procurement.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 采购域时间工具契约口径测试（契约 06 卷铁律：日期 yyyy-MM-dd、时间戳 yyyy-MM-dd HH:mm:ss）。
 * 20261117-chenweihua：钉住格式、空安全解析（非法不抛异常）、截止判断（空/非法不误拦）、自然日差。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Tag("dev")
@Tag("local")
class ProcurementTimeTest {

    @Test
    void 当前时间_契约格式() {
        assertTrue(ProcurementTime.nowTs().matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));
        assertTrue(ProcurementTime.today().matches("\\d{4}-\\d{2}-\\d{2}"));
        assertEquals(LocalDate.now().plusDays(3).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                ProcurementTime.plusDays(3));
    }

    @Test
    void 格式化_null安全() {
        assertNull(ProcurementTime.formatDate(null));
        assertNull(ProcurementTime.formatDateTime(null));
        assertEquals("2026-11-17", ProcurementTime.formatDate(LocalDate.of(2026, 11, 17)));
        assertEquals("2026-11-17 09:30:00",
                ProcurementTime.formatDateTime(LocalDateTime.of(2026, 11, 17, 9, 30, 0)));
    }

    @Test
    void 解析_空与非法返回null() {
        assertNull(ProcurementTime.parseTs(null));
        assertNull(ProcurementTime.parseTs(" "));
        assertNull(ProcurementTime.parseTs("不是时间"));
        assertNull(ProcurementTime.parseDate(null));
        assertNull(ProcurementTime.parseDate("2026/11/17"));
        assertEquals(LocalDateTime.of(2026, 11, 17, 9, 30, 0), ProcurementTime.parseTs("2026-11-17 09:30:00"));
        assertEquals(LocalDate.of(2026, 11, 17), ProcurementTime.parseDate("2026-11-17"));
    }

    @Test
    void 截止判断_空非法不误拦() {
        assertTrue(ProcurementTime.isPast("2020-01-01 00:00:00"));
        assertFalse(ProcurementTime.isPast("2099-12-31 23:59:59"));
        assertFalse(ProcurementTime.isPast(null));
        assertFalse(ProcurementTime.isPast(" "));
        assertFalse(ProcurementTime.isPast("garbage"));
    }

    @Test
    void 自然日差_可负与空安全() {
        assertEquals(3L, ProcurementTime.daysBetween("2026-11-01", "2026-11-04"));
        assertEquals(-3L, ProcurementTime.daysBetween("2026-11-04", "2026-11-01"));
        assertEquals(3L, ProcurementTime.daysBetween("2026-11-01 08:00:00", "2026-11-04 20:00:00"),
                "时间戳按日期粒度");
        assertEquals(0L, ProcurementTime.daysBetween(null, "2026-11-04"));
        assertEquals(0L, ProcurementTime.daysBetween("2026-11-01", null));
    }
}