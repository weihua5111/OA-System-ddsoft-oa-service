package org.flowengine.configuration.domain.model.configuration.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 业务下拉配置值对象单元测试。
 * 锁定「携带才更新」的非 null 收集、HashMap 键序口径、缺键 null 与数字/布尔强转字符串。
 */
@Tag("dev")
@Tag("local")
class BusinessSelectSettingsTest {

    @Test
    void toKvMap_仅收集非null字段() {
        BusinessSelectSettings settings = BusinessSelectSettings.of(
                "a", null, null, "b", null, null, null, null, null, "c");

        Map<String, Object> map = settings.toKvMap();

        assertEquals(3, map.size());
        assertEquals("a", map.get("defaultSelect"));
        assertEquals("b", map.get("indexType"));
        assertEquals("c", map.get("thematic"));
    }

    @Test
    void toKvMap_全null返回空Map() {
        BusinessSelectSettings settings = BusinessSelectSettings.of(
                null, null, null, null, null, null, null, null, null, null);

        assertTrue(settings.toKvMap().isEmpty());
    }

    @Test
    void toKvMap_保持HashMap类型与原键序口径() {
        BusinessSelectSettings settings = BusinessSelectSettings.of(
                "1", "2", "3", "4", "5", "6", "7", "8", "9", "10");

        Map<String, Object> map = settings.toKvMap();

        assertInstanceOf(HashMap.class, map);
        assertEquals(10, map.size());
    }

    @Test
    void fromKvMap_缺键为null_数字布尔转字符串() {
        Map<String, Object> map = new HashMap<>();
        map.put("defaultSelect", 123);
        map.put("indexType", true);

        BusinessSelectSettings settings = BusinessSelectSettings.fromKvMap(map);

        assertEquals("123", settings.getDefaultSelect());
        assertEquals("true", settings.getIndexType());
        assertNull(settings.getIndexColumn());
        assertNull(settings.getThematic());
    }

    @Test
    void 十字段往返一致() {
        BusinessSelectSettings settings = BusinessSelectSettings.of(
                "ds", "itt", "ic", "it", "att", "ac", "at", "tt", "tc", "th");

        BusinessSelectSettings restored = BusinessSelectSettings.fromKvMap(settings.toKvMap());

        assertEquals("ds", restored.getDefaultSelect());
        assertEquals("itt", restored.getIndexThematicType());
        assertEquals("ic", restored.getIndexColumn());
        assertEquals("it", restored.getIndexType());
        assertEquals("att", restored.getArticleThematicType());
        assertEquals("ac", restored.getArticleColumn());
        assertEquals("at", restored.getArticleType());
        assertEquals("tt", restored.getThematicType());
        assertEquals("tc", restored.getThematicColumn());
        assertEquals("th", restored.getThematic());
    }
}