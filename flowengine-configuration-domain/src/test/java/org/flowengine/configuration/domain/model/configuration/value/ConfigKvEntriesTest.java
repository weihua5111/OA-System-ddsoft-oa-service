package org.flowengine.configuration.domain.model.configuration.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * B 组业务配置 KV 列表条目值对象单元测试。
 * 锁定 id 兼容比较、type 过滤、upsert 替换首个匹配、空白 id 生成时机、删除全部同 id 项等口径。
 */
@Tag("dev")
@Tag("local")
class ConfigKvEntriesTest {

    private Map<String, Object> entry(Object id, Object type) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("type", type);
        return map;
    }

    @Test
    void sameId_null不参与比较() {
        assertFalse(ConfigKvEntries.sameId(null, "1"));
        assertFalse(ConfigKvEntries.sameId("1", null));
        assertFalse(ConfigKvEntries.sameId(null, null));
    }

    @Test
    void sameId_字符串与数字按字符串相等() {
        assertTrue(ConfigKvEntries.sameId("5", 5));
        assertTrue(ConfigKvEntries.sameId(5, "5"));
        assertTrue(ConfigKvEntries.sameId(5, 5));
        assertFalse(ConfigKvEntries.sameId("5", "6"));
    }

    @Test
    void of_null视为空列表且可追加() {
        ConfigKvEntries entries = ConfigKvEntries.of(null);
        assertTrue(entries.toList().isEmpty());

        entries.applyUpsert(entry("1", "3"), () -> 99L);

        assertEquals(1, entries.toList().size());
    }

    @Test
    void filterByType_数字type按字符串匹配_null与缺键排除() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("1", "3"));
        list.add(entry("2", 3));
        list.add(entry("3", null));
        Map<String, Object> noType = new HashMap<>();
        noType.put("id", "4");
        list.add(noType);

        List<Map<String, Object>> result = ConfigKvEntries.of(list).filterByType("3");

        assertEquals(2, result.size());
        assertEquals("1", result.get(0).get("id"));
        assertEquals("2", result.get(1).get("id"));
    }

    @Test
    void filterByType_返回新列表不影响原列表() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("1", "1"));

        List<Map<String, Object>> result = ConfigKvEntries.of(list).filterByType("1");
        result.clear();

        assertNotSame(list, result);
        assertEquals(1, list.size());
    }

    @Test
    void applyUpsert_替换首个匹配即止() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("5", "3"));
        list.add(entry("5", "1"));
        ConfigKvEntries entries = ConfigKvEntries.of(list);
        Map<String, Object> body = entry(5, "9");

        entries.applyUpsert(body, () -> {
            throw new AssertionError("命中时不应调用生成器");
        });

        assertEquals(2, entries.toList().size());
        assertEquals("9", entries.toList().get(0).get("type"));
        assertEquals("1", entries.toList().get(1).get("type"));
    }

    @Test
    void applyUpsert_未命中追加且保留携带id() {
        ConfigKvEntries entries = ConfigKvEntries.of(new ArrayList<>());
        Map<String, Object> body = entry("2", "3");

        entries.applyUpsert(body, () -> {
            throw new AssertionError("携带 id 时不应调用生成器");
        });

        assertEquals(1, entries.toList().size());
        assertEquals("2", entries.toList().get(0).get("id"));
    }

    @Test
    void applyUpsert_空白id仅在需要时调用生成器() {
        AtomicInteger calls = new AtomicInteger();
        ConfigKvEntries entries = ConfigKvEntries.of(new ArrayList<>());

        Map<String, Object> noId = entry(null, "3");
        Map<String, Object> emptyId = entry("", "3");
        Map<String, Object> blankId = entry("   ", "3");
        Map<String, Object> zeroId = entry("0", "3");
        entries.applyUpsert(noId, calls::incrementAndGet);
        entries.applyUpsert(emptyId, calls::incrementAndGet);
        entries.applyUpsert(blankId, calls::incrementAndGet);
        entries.applyUpsert(zeroId, calls::incrementAndGet);

        assertEquals(3, calls.get());
        assertEquals(1L, noId.get("id"));
        assertEquals(2L, emptyId.get("id"));
        assertEquals(3L, blankId.get("id"));
        assertEquals("0", zeroId.get("id"));
    }

    @Test
    void removeById_null不移除任何项() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("1", "3"));

        assertFalse(ConfigKvEntries.of(list).removeById(null));
        assertEquals(1, list.size());
    }

    @Test
    void removeById_移除全部同id项() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("5", "3"));
        list.add(entry(5, "1"));
        list.add(entry("6", "2"));

        assertTrue(ConfigKvEntries.of(list).removeById("5"));

        assertEquals(1, list.size());
        assertEquals("6", list.get(0).get("id"));
    }

    @Test
    void removeById_未命中返回false() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(entry("1", "3"));

        assertFalse(ConfigKvEntries.of(list).removeById("99"));
        assertEquals(1, list.size());
    }

    @Test
    void resolveStringMapList_非列表返回空_非Map元素跳过_键转字符串() {
        assertTrue(ConfigKvEntries.resolveStringMapList(null).isEmpty());
        assertTrue(ConfigKvEntries.resolveStringMapList("str").isEmpty());
        assertTrue(ConfigKvEntries.resolveStringMapList(123).isEmpty());

        Map<Object, Object> raw = new HashMap<>();
        raw.put(2, "x");
        raw.put("k", "v");
        List<Object> mixed = new ArrayList<>();
        mixed.add(raw);
        mixed.add("str");
        mixed.add(1);

        List<Map<String, Object>> result = ConfigKvEntries.resolveStringMapList(mixed);

        assertEquals(1, result.size());
        assertEquals("x", result.get(0).get("2"));
        assertEquals("v", result.get(0).get("k"));
    }

    @Test
    void resolveString_null保持null_数字布尔转字符串() {
        assertNull(ConfigKvEntries.resolveString(null));
        assertEquals("123", ConfigKvEntries.resolveString(123));
        assertEquals("true", ConfigKvEntries.resolveString(true));
        assertEquals("s", ConfigKvEntries.resolveString("s"));
    }
}