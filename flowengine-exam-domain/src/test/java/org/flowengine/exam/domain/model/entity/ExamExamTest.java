package org.flowengine.exam.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExamExam 实体规则测试（考试码/证书码/出勤率）。
 */
@Tag("dev")
class ExamExamTest {

    @Test
    void 编码_字母数字混合取前四位大写() {
        assertEquals("ABCD", ExamExam.codePrefix("abc安全def"));
        assertEquals("2026", ExamExam.codePrefix("安全生产2026A"));
    }

    @Test
    void 编码_纯中文回退EXAM() {
        assertEquals("EXAM", ExamExam.codePrefix("安全生产"));
    }

    @Test
    void 编码_空串回退EXAM() {
        assertEquals("EXAM", ExamExam.codePrefix(""));
    }

    @Test
    void 编码_不足四位全取() {
        assertEquals("A1", ExamExam.codePrefix("a1"));
    }

    @Test
    void 证书码_ID尾两位拼接() {
        assertEquals("EXAM90", ExamExam.certCode("安全生产", "1234567890"));
        assertEquals("ABCD01", ExamExam.certCode("abcd考试", "9001"));
    }

    @Test
    void 证书码_短ID全取() {
        assertEquals("EXAM7", ExamExam.certCode("安全生产", "7"));
        assertEquals("EXAM12", ExamExam.certCode("安全生产", "12"));
    }

    @Test
    void 出勤率_四舍五入() {
        assertEquals(67L, ExamExam.attendRate(3, 2));
        assertEquals(33L, ExamExam.attendRate(3, 1));
        assertEquals(50L, ExamExam.attendRate(2, 1));
    }

    @Test
    void 出勤率_零名单恒零() {
        assertEquals(0L, ExamExam.attendRate(0, 5));
        assertEquals(0L, ExamExam.attendRate(0, 0));
    }

    @Test
    void 出勤率_全员出席() {
        assertEquals(100L, ExamExam.attendRate(3, 3));
    }
}