package org.flowengine.home.domain.model.home.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 选择器 ID 解析值对象单元测试。
 * 锁定 trim/去重/首次出现顺序、非法原串保留、csv 空段与非法段跳过两套口径。
 */
@Tag("dev")
@Tag("local")
class SelectorIdsTest {

    @Test
    void 名单解析_null与空列表落空集() {
        assertTrue(SelectorIds.parseLenient(null).values().isEmpty());
        assertTrue(SelectorIds.parseLenient(null).invalid().isEmpty());
        assertTrue(SelectorIds.parseLenient(List.of()).values().isEmpty());
    }

    @Test
    void 名单解析_trim去重且按首次出现排序() {
        SelectorIds.Parsed parsed = SelectorIds.parseLenient(List.of("2", " 1 ", "2", "01"));
        assertEquals(List.of(2L, 1L), new ArrayList<>(parsed.values()));
        assertTrue(parsed.invalid().isEmpty());
    }

    @Test
    void 名单解析_非法与null保留原串供日志() {
        List<String> ids = new ArrayList<>();
        ids.add("x");
        ids.add(null);
        ids.add("3");
        ids.add("");
        SelectorIds.Parsed parsed = SelectorIds.parseLenient(ids);
        assertEquals(List.of(3L), new ArrayList<>(parsed.values()));
        assertEquals(3, parsed.invalid().size());
        assertEquals("x", parsed.invalid().get(0));
        assertNull(parsed.invalid().get(1));
        assertEquals("", parsed.invalid().get(2));
    }

    @Test
    void 名单解析_负数与前导零按Long口径() {
        SelectorIds.Parsed parsed = SelectorIds.parseLenient(List.of("-3", "007"));
        assertEquals(List.of(-3L, 7L), new ArrayList<>(parsed.values()));
    }

    @Test
    void csv解析_null与空白落空集() {
        assertTrue(SelectorIds.parseCsv(null).isEmpty());
        assertTrue(SelectorIds.parseCsv("  ").isEmpty());
    }

    @Test
    void csv解析_trim去重跳过空段与非法段() {
        Set<Long> ids = SelectorIds.parseCsv("1, 2 ,x,,2");
        assertEquals(Set.of(1L, 2L), ids);
    }

    @Test
    void csv解析_全非法落空集() {
        assertTrue(SelectorIds.parseCsv("x,y").isEmpty());
    }

    @Test
    void csv解析_单值与负数() {
        assertEquals(Set.of(5L), SelectorIds.parseCsv("5"));
        assertEquals(Set.of(-2L, 8L), SelectorIds.parseCsv("-2,8"));
    }
}