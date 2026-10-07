package org.flowengine.reservation.domain.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 快照指标值解析测试。
 * 20261007-chenweihua：这个解析器此前在两个应用服务里各抄一份，且已经漂移
 * （BI 那份用long 承接，把0.25 截成 0）。收口后必须有测试钉住口径，
 * 否则下一次「顺手改成 long」又会静默把比率类指标清零。
 */
@Tag("dev")
@DisplayName("快照指标值解析")
class StatMetricValueParserTest {

    @Test
    @DisplayName("整型指标原样取出")
    void parsesIntegerMetric() {
        assertEquals(123.0, StatMetricValueParser.parse("{\"v\":123,\"dims\":{}}"));
    }

    @Test
    @DisplayName("比率指标保留小数，不被截断")
    void keepsFractionForRateMetric() {
        // 这条是本次审计修掉的 bug 的核心断言：0.25 曾被 (long) 截成 0
        assertEquals(0.25, StatMetricValueParser.parse("{\"v\":0.25}"), 1e-9);
    }

    @Test
    @DisplayName("v 不在首位也能取出")
    void parsesWhenVNotFirst() {
        assertEquals(42.0, StatMetricValueParser.parse("{\"dims\":{\"deptId\":100},\"v\":42}"));
    }

    @Test
    @DisplayName("负值可解析")
    void parsesNegative() {
        assertEquals(-5.0, StatMetricValueParser.parse("{\"v\":-5}"));
    }

    @Test
    @DisplayName("科学计数法不误截")
    void parsesScientificNotation() {
        assertEquals(0.00001, StatMetricValueParser.parse("{\"v\":1e-5}"), 1e-12);
    }

    @Test
    @DisplayName("parseLong 对计数四舍五入")
    void parseLongRoundsCount() {
        assertEquals(3L, StatMetricValueParser.parseLong("{\"v\":3}"));
        assertEquals(3L, StatMetricValueParser.parseLong("{\"v\":3.0}"));
    }

    @Test
    @DisplayName("坏行按 0 处理，不抛异常阻断报表")
    void badRowDegradesToZero() {
        assertEquals(0.0, StatMetricValueParser.parse(null));
        assertEquals(0.0, StatMetricValueParser.parse(""));
        assertEquals(0.0, StatMetricValueParser.parse("{}"));
        assertEquals(0.0, StatMetricValueParser.parse("not-json"));
    }
}