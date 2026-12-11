package org.flowengine.exam.domain.model.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExamScore 实体规则测试（申诉守卫顺序/文案、复核输入、统分口径）。
 */
@Tag("dev")
class ExamScoreTest {

    private static final ObjectMapper M = new ObjectMapper();

    private ObjectNode task(String status, Double score) {
        ObjectNode t = M.createObjectNode();
        if (status != null) {
            t.put("status", status);
        }
        if (score != null) {
            t.put("score", score);
        }
        return t;
    }

    // ===================== 申诉提交守卫 =====================

    @Test
    void 申诉_违纪拒绝文案逐字() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamScore.requireAppealable(true, "published", "理由"));
        assertEquals("违纪成绩不可申诉", ex.getMessage());
    }

    @Test
    void 申诉_违纪优先于状态与理由() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamScore.requireAppealable(true, "unpublished", null));
        assertEquals("违纪成绩不可申诉", ex.getMessage());
    }

    @Test
    void 申诉_非公布态拒绝() {
        for (String status : new String[]{"unpublished", "appealing", ""}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> ExamScore.requireAppealable(false, status, "理由"));
            assertEquals("成绩公布后才能申诉", ex.getMessage());
        }
    }

    @Test
    void 申诉_状态校验先于理由校验() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamScore.requireAppealable(false, "unpublished", null));
        assertEquals("成绩公布后才能申诉", ex.getMessage());
    }

    @Test
    void 申诉_理由null与空白拒绝() {
        for (String reason : new String[]{null, "", "   "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> ExamScore.requireAppealable(false, "published", reason));
            assertEquals("申诉理由必填", ex.getMessage());
        }
    }

    @Test
    void 申诉_published与adjusted放行() {
        assertDoesNotThrow(() -> ExamScore.requireAppealable(false, "published", "理由"));
        assertDoesNotThrow(() -> ExamScore.requireAppealable(false, "adjusted", "理由"));
    }

    // ===================== 复核输入守卫 =====================

    @Test
    void 复核_理由null与空白拒绝() {
        for (String reason : new String[]{null, "", "  "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> ExamScore.requireDecisionInput("uphold", null, reason));
            assertEquals("复核理由必填", ex.getMessage());
        }
    }

    @Test
    void 复核_理由校验先于新分校验() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamScore.requireDecisionInput("adjust", null, null));
        assertEquals("复核理由必填", ex.getMessage());
    }

    @Test
    void 复核_改判缺新分拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> ExamScore.requireDecisionInput("adjust", null, "核分有误"));
        assertEquals("改判必须填写新分", ex.getMessage());
    }

    @Test
    void 复核_维持无需新分() {
        assertDoesNotThrow(() -> ExamScore.requireDecisionInput("uphold", null, "维持原判"));
    }

    @Test
    void 复核_改判带新分放行() {
        assertDoesNotThrow(() -> ExamScore.requireDecisionInput("adjust", 90.0, "核分有误"));
    }

    // ===================== 统分 =====================

    @Test
    void 统分_主观求和与缺分记零() {
        ExamScore.FinalTotals t = ExamScore.finalizeTotals(60,
                List.of(task("graded", 3.5), task("reviewed", 4.25), task("graded", null)), 60);
        assertEquals(7.75, t.subjectiveScore());
        assertEquals(67.75, t.totalScore());
    }

    @Test
    void 统分_总分两位小数四舍五入() {
        assertEquals(1.01, ExamScore.finalizeTotals(1.006, List.of(), 0).totalScore());
        // 20261212-chenweihua：IEEE754 口径锁定——2.675*100 舍入到恰为 267.5，Math.round 向上取 268，与原实现逐位一致
        assertEquals(2.68, ExamScore.finalizeTotals(2.675, List.of(), 0).totalScore());
    }

    @Test
    void 统分_及格线含等号() {
        assertTrue(ExamScore.finalizeTotals(60, List.of(), 60).passed());
        assertFalse(ExamScore.finalizeTotals(59.99, List.of(), 60).passed());
    }

    @Test
    void 统分_空任务集视为全部阅完() {
        assertTrue(ExamScore.finalizeTotals(60, List.of(), 60).allGraded());
    }

    @Test
    void 统分_存在pending即未阅完() {
        assertFalse(ExamScore.finalizeTotals(60, List.of(task("graded", 5.0), task("pending", null)), 60).allGraded());
        assertTrue(ExamScore.finalizeTotals(60, List.of(task("graded", 5.0), task("reviewed", 3.0)), 60).allGraded());
    }
}