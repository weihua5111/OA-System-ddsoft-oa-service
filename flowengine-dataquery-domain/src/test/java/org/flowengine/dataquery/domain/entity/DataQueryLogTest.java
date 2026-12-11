package org.flowengine.dataquery.domain.entity;

import org.flowengine.dataquery.domain.value.QueryCondition;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 查询日志实体单元测试：日志条件截断（复盘用途不保存整段超长文本）。
 */
@Tag("dev")
@Tag("local")
class DataQueryLogTest {

    @Test
    void 截断_null与空落空列表() {
        assertTrue(DataQueryLog.sanitizeConditions(null).isEmpty());
        assertTrue(DataQueryLog.sanitizeConditions(List.of()).isEmpty());
    }

    @Test
    void 截断_501字符截到500_下标保留() {
        List<QueryCondition> sanitized = DataQueryLog.sanitizeConditions(
                List.of(new QueryCondition(3, "x".repeat(501))));
        assertEquals(3, sanitized.get(0).getIdx());
        assertEquals(500, sanitized.get(0).getValue().length());
    }

    @Test
    void 截断_500字符恰好不截() {
        String value = "x".repeat(500);
        assertEquals(value, DataQueryLog.sanitizeConditions(List.of(new QueryCondition(0, value))).get(0).getValue());
    }

    @Test
    void 截断_null值原样保留() {
        assertNull(DataQueryLog.sanitizeConditions(List.of(new QueryCondition(0, null))).get(0).getValue());
    }

    @Test
    void 截断_不改原条件对象() {
        QueryCondition origin = new QueryCondition(0, "x".repeat(600));
        DataQueryLog.sanitizeConditions(List.of(origin));
        assertEquals(600, origin.getValue().length());
    }
}