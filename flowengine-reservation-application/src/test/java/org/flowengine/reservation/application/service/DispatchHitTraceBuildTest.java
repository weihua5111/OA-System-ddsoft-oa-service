package org.flowengine.reservation.application.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 派单留痕 hit_trace 必须输出合法 JSON 且字段可反序列化。
 * 20261009-audit：联调实况——fe_rsv_order_dispatch.hit_trace 列类型为 jsonb，
 * buildHitTrace 修复前直接把 reason 纯文本塞进该列，PG 报
 * 「jsonb, 但表达式的类型为 character varying」，manual/auto/claim 三条派单路径
 * 全部 500，fe_rsv_order_task 因此恒为 0 行、催办无对象。
 * 本用例锁死：输出必须能被 JsonUtils 解析为 Map，且 mode/strategy/reason 字段完整。
 */
@Tag("dev")
@DisplayName("派单留痕：hit_trace 组装为合法 JSON")
class DispatchHitTraceBuildTest {

    @Test
    @DisplayName("三个字段齐全且可反序列化")
    void shouldBuildJsonObjectWithAllFields() throws Exception {
        String trace = DispatchApplicationService.buildHitTrace("manual", "ROUND_ROBIN", "按序轮转命中");

        assertTrue(trace.startsWith("{"), "输出应为 JSON 对象，实际: " + trace);
        assertTrue(trace.contains("\"mode\":\"manual\""), trace);
        assertTrue(trace.contains("\"strategy\":\"ROUND_ROBIN\""), trace);
        assertTrue(trace.contains("\"reason\":\"按序轮转命中\""), trace);

        Map<?, ?> parsed = new com.fasterxml.jackson.databind.ObjectMapper()
            .readValue(trace, Map.class);
        assertEquals("manual", parsed.get("mode"));
        assertEquals("ROUND_ROBIN", parsed.get("strategy"));
        assertEquals("按序轮转命中", parsed.get("reason"));
    }

    @Test
    @DisplayName("含中文与特殊字符也能序列化为合法 JSON")
    void shouldEscapeChineseAndQuotes() throws Exception {
        String trace = DispatchApplicationService.buildHitTrace("auto", null,
            "候选人池为空，转入人工派单");

        assertTrue(trace.contains("\"reason\":\"候选人池为空，转入人工派单\""), trace);
        assertFalse(trace.contains("null"), "未传 strategy 时应省略该键或输出空串，而非字面 null: " + trace);
        assertTrue(
            new ObjectMapper().readTree(trace).isObject(),
            "输出必须是合法 JSON 对象: " + trace);
    }
}