package org.flowengine.avue.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据执行器纯规则单元测试。
 * 锁定行ID解析两段文案与 trim 语义、LIKE 转义顺序（反斜杠先于 % 与 _）、
 * BigDecimal 数值判定口径、_title/_freeflow 用户解析的空值语义。
 */
@Tag("dev")
@Tag("local")
class AvueDataRulesTest {

    // ==================== parseRowId ====================

    @Test
    void 行ID_空白拒绝文案() {
        assertEquals("数据ID不能为空", assertThrows(ServiceException.class,
                () -> AvueDataRules.parseRowId(null)).getMessage());
        assertEquals("数据ID不能为空", assertThrows(ServiceException.class,
                () -> AvueDataRules.parseRowId("")).getMessage());
        assertEquals("数据ID不能为空", assertThrows(ServiceException.class,
                () -> AvueDataRules.parseRowId("   ")).getMessage());
    }

    @Test
    void 行ID_非数字拒绝文案() {
        assertEquals("数据ID格式错误", assertThrows(ServiceException.class,
                () -> AvueDataRules.parseRowId("abc")).getMessage());
        assertEquals("数据ID格式错误", assertThrows(ServiceException.class,
                () -> AvueDataRules.parseRowId("1.5")).getMessage());
        assertEquals("数据ID格式错误", assertThrows(ServiceException.class,
                () -> AvueDataRules.parseRowId("99999999999999999999")).getMessage());
    }

    @Test
    void 行ID_trim后按long解析() {
        assertEquals(12L, AvueDataRules.parseRowId("12"));
        assertEquals(12L, AvueDataRules.parseRowId(" 12 "));
        assertEquals(-5L, AvueDataRules.parseRowId("-5"));
    }

    // ==================== escapeLike ====================

    @Test
    void LIKE转义_普通文本原样() {
        assertEquals("abc", AvueDataRules.escapeLike("abc"));
    }

    @Test
    void LIKE转义_三个特殊字符各自转义() {
        assertEquals("\\%", AvueDataRules.escapeLike("%"));
        assertEquals("\\_", AvueDataRules.escapeLike("_"));
        assertEquals("\\\\", AvueDataRules.escapeLike("\\"));
    }

    @Test
    void LIKE转义_反斜杠先转义避免二次转义() {
        // 输入 \%：反斜杠先翻倍成 \\，% 再转义成 \% → \\\%
        assertEquals("\\\\\\%", AvueDataRules.escapeLike("\\%"));
        assertEquals("a\\%b\\_c\\\\d", AvueDataRules.escapeLike("a%b_c\\d"));
    }

    // ==================== isNumeric ====================

    @Test
    void 数值判定_BigDecimal口径() {
        assertTrue(AvueDataRules.isNumeric("12"));
        assertTrue(AvueDataRules.isNumeric("-1.5"));
        assertTrue(AvueDataRules.isNumeric("1e3"));
        assertFalse(AvueDataRules.isNumeric("abc"));
        assertFalse(AvueDataRules.isNumeric(""));
        // BigDecimal 不 trim：带空格不算数值（与原口径一致）
        assertFalse(AvueDataRules.isNumeric(" 12"));
    }

    @Test
    void 数值判定_null抛NPE语义() {
        // new BigDecimal(null) 抛 NPE 而非 NumberFormatException，原样保留
        assertThrows(NullPointerException.class, () -> AvueDataRules.isNumeric(null));
    }

    // ==================== resolveTitle ====================

    @Test
    void 标题_缺失或null落null() {
        assertNull(AvueDataRules.resolveTitle(Map.of()));
        Map<String, Object> data = new HashMap<>();
        data.put("_title", null);
        assertNull(AvueDataRules.resolveTitle(data));
    }

    @Test
    void 标题_非字符串toString() {
        assertEquals("123", AvueDataRules.resolveTitle(Map.of("_title", 123)));
        assertEquals("标题", AvueDataRules.resolveTitle(Map.of("_title", "标题")));
    }

    // ==================== resolveUsers ====================

    @Test
    void 用户解析_null与非列表落空列表() {
        assertEquals(List.of(), AvueDataRules.resolveUsers(null));
        assertEquals(List.of(), AvueDataRules.resolveUsers("notalist"));
        assertEquals(List.of(), AvueDataRules.resolveUsers(123));
    }

    @Test
    void 用户解析_null元素剔除非字符串toString() {
        assertEquals(List.of("u1", "2"), AvueDataRules.resolveUsers(Arrays.asList("u1", null, 2)));
        assertEquals(List.of(), AvueDataRules.resolveUsers(List.of()));
    }
}