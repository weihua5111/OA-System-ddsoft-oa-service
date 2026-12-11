package org.flowengine.exam.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ExamCandidateRel 实体规则测试（准考证号补零口径）。
 */
@Tag("dev")
class ExamCandidateRelTest {

    @Test
    void 准考证号_四位补零() {
        assertEquals("EXAM0001", ExamCandidateRel.ticketNo("EXAM", 1));
        assertEquals("EXAM0012", ExamCandidateRel.ticketNo("EXAM", 12));
    }

    @Test
    void 准考证号_超四位不截断() {
        assertEquals("EXAM12345", ExamCandidateRel.ticketNo("EXAM", 12345));
    }

    @Test
    void 准考证号_沿用考试码() {
        assertEquals("20260007", ExamCandidateRel.ticketNo("2026", 7));
    }
}