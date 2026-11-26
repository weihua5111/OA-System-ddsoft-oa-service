package org.flowengine.answer.api.web;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 雪花 ID 解析工具测试（Task 10）。
 * 20261126-chenweihua：钉死本域语义——空白→null（可选查询参数透传，必填由应用层判空守卫）；
 * 格式非法/非正数→ServiceException（与 answer 应用层 parseId「格式不正确」口径一致）；
 * parseList 空项跳过、非法项抛、返回绝不为 null。
 */
@Tag("dev")
@DisplayName("问答接口层 ID 解析工具")
class AnswerIdsTest {

    @Test
    @DisplayName("parse：合法雪花 ID（含前后空白）还原 Long；19 位不丢精度")
    void parseValid() {
        assertEquals(501L, AnswerIds.parse("501"));
        assertEquals(501L, AnswerIds.parse(" 501 "));
        assertEquals(1990000000000000101L, AnswerIds.parse("1990000000000000101"));
    }

    @Test
    @DisplayName("parse：null/空白返回 null（供可选查询参数透传）")
    void parseBlankReturnsNull() {
        assertNull(AnswerIds.parse(null));
        assertNull(AnswerIds.parse(""));
        assertNull(AnswerIds.parse("   "));
    }

    @Test
    @DisplayName("parse：格式非法/0/负数抛 ServiceException（雪花 ID 恒为正）")
    void parseInvalidThrows() {
        assertThrows(ServiceException.class, () -> AnswerIds.parse("abc"));
        assertThrows(ServiceException.class, () -> AnswerIds.parse("12.5"));
        assertThrows(ServiceException.class, () -> AnswerIds.parse("0"));
        assertThrows(ServiceException.class, () -> AnswerIds.parse("-1"));
        assertThrows(ServiceException.class, () -> AnswerIds.parse("99999999999999999999999"));
    }

    @Test
    @DisplayName("parseList：null/空列表→空列表；空项跳过；保序；非法项抛")
    void parseListSemantics() {
        assertTrue(AnswerIds.parseList(null).isEmpty());
        assertTrue(AnswerIds.parseList(List.of()).isEmpty());
        assertEquals(List.of(7L, 8L), AnswerIds.parseList(Arrays.asList("7", null, " ", "8")));
        assertThrows(ServiceException.class, () -> AnswerIds.parseList(List.of("7", "abc")));
    }
}
