package org.flowengine.dataquery.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 截止时间解析单元测试：多格式收口与「精确到分」语义（秒位补 59）。
 */
@Tag("dev")
@Tag("local")
class DeadlineParserTest {

    @Test
    void 解析_null与空白视为不限() {
        assertNull(DeadlineParser.parse(null));
        assertNull(DeadlineParser.parse("   "));
    }

    @Test
    void 解析_完整日期时间秒位补59() {
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse("2026-11-30 12:00:00"));
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse("2026-11-30 12:00:30"));
    }

    @Test
    void 解析_精确到分() {
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse("2026-11-30 12:00"));
    }

    @Test
    void 解析_ISO的T分隔两种写法() {
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse("2026-11-30T12:00:00"));
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse("2026-11-30T12:00"));
    }

    @Test
    void 解析_只有日期落当日最后一秒() {
        assertEquals(LocalDateTime.of(2026, 11, 30, 23, 59, 59), DeadlineParser.parse("2026-11-30"));
    }

    @Test
    void 解析_首尾空格与不间断空格归一() {
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse(" 2026-11-30 12:00 "));
        assertEquals(LocalDateTime.of(2026, 11, 30, 12, 0, 59), DeadlineParser.parse("2026-11-30\u00A012:00"));
    }

    @Test
    void 解析_非法格式文案逐字() {
        ServiceException e = assertThrows(ServiceException.class, () -> DeadlineParser.parse("2026/11/30"));
        assertEquals("截止时间格式不正确，请使用「yyyy-MM-dd HH:mm」或日期选择器选择", e.getMessage());
        assertEquals(DataQueryCodes.BAD_REQUEST, e.getCode());
    }
}