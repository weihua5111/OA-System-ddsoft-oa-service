package org.flowengine.studio.api;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * StudioIds 解析工具单测
 * <p>
 * 覆盖：parse 的正数过滤；parseList 与 parse 语义一致（0/负数/非法项跳过），
 * 为 2026-10-01 的正数过滤对齐修复提供回归保护。
 *
 * 开发日期：2026-10-01
 * 作者：chenweihua
 */
@Tag("local")
class StudioIdsTest {

    // ---------- parse ----------

    @Test
    void parseAcceptsPositiveId() {
        assertEquals(1234567890123456789L, StudioIds.parse("1234567890123456789"));
    }

    @Test
    void parseRejectsNullOrBlank() {
        assertNull(StudioIds.parse(null));
        assertNull(StudioIds.parse(""));
        assertNull(StudioIds.parse("   "));
    }

    @Test
    void parseRejectsNonPositive() {
        assertNull(StudioIds.parse("0"));
        assertNull(StudioIds.parse("-1"));
        assertNull(StudioIds.parse("-999"));
    }

    @Test
    void parseRejectsInvalidFormat() {
        assertNull(StudioIds.parse("abc"));
        assertNull(StudioIds.parse("12a"));
        assertNull(StudioIds.parse("123.5"));
    }

    // ---------- parseList ----------

    @Test
    void parseListReturnsFilteredPositiveIds() {
        assertEquals(List.of(123L, 456L), StudioIds.parseList("123,456"));
    }

    @Test
    void parseListSkipsNonPositiveAndInvalid() {
        assertEquals(List.of(123L), StudioIds.parseList("123,0,-1,abc,,-99"));
        assertEquals(List.of(), StudioIds.parseList("0,-1,abc"));
    }

    @Test
    void parseListHandlesBlankAndNull() {
        assertTrue(StudioIds.parseList(null).isEmpty());
        assertTrue(StudioIds.parseList("  ").isEmpty());
        assertTrue(StudioIds.parseList("").isEmpty());
    }

    @Test
    void parseListTrimsWhitespace() {
        assertEquals(List.of(1L, 2L), StudioIds.parseList(" 1 , 2 "));
    }
}