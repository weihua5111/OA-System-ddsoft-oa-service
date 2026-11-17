package org.flowengine.partner.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.flowengine.partner.application.dto.PartnerTrainingGateResultDTO;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 培训与考试纯计算单测（契约 05 卷 §5.5，真源 demo/training.ts 常量与闸门函数）。
 * 20261116-chenweihua：钉住通过线 80/补考 3 次/金牌 2 门/合规课 CMP-401/合规适用 certified+，
 * 逾期严格大于、证书有效边界、必修有效结业计数、金牌/合规门禁逐字文案、考试裁决剩余机会、比率四位与空样本。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@Tag("dev")
@Tag("local")
class TrainingCalcTest {

    private static final LocalDate NOW = LocalDate.of(2026, 11, 16);

    @Test
    void 常量_逐字demo() {
        assertEquals(80, TrainingCalc.EXAM_PASS_SCORE);
        assertEquals(3, TrainingCalc.EXAM_MAX_ATTEMPTS);
        assertEquals(2, TrainingCalc.GOLD_REQUIRED_COMPLETIONS);
        assertEquals("CMP-401", TrainingCalc.COMPLIANCE_COURSE_CODE);
        assertTrue(TrainingCalc.COMPLIANCE_CERT_LEVELS.containsAll(List.of("certified", "gold", "strategic")));
        assertFalse(TrainingCalc.COMPLIANCE_CERT_LEVELS.contains("registered"));
    }

    @Test
    void 计划逾期_活跃态且目标日期已过() {
        String yesterday = PortalLearningCalc.formatDate(NOW.minusDays(1));
        String today = PortalLearningCalc.formatDate(NOW);
        String tomorrow = PortalLearningCalc.formatDate(NOW.plusDays(1));
        assertTrue(TrainingCalc.isPlanOverdue("planned", yesterday, NOW));
        assertTrue(TrainingCalc.isPlanOverdue("in_progress", yesterday, NOW));
        assertFalse(TrainingCalc.isPlanOverdue("planned", today, NOW), "目标日当天不算逾期（严格大于）");
        assertFalse(TrainingCalc.isPlanOverdue("planned", tomorrow, NOW));
        assertFalse(TrainingCalc.isPlanOverdue("completed", yesterday, NOW), "已完成不逾期");
        assertFalse(TrainingCalc.isPlanOverdue("cancelled", yesterday, NOW), "已取消不逾期");
    }

    @Test
    void 计划逾期天数_未逾期为0() {
        String tenAgo = PortalLearningCalc.formatDate(NOW.minusDays(10));
        assertEquals(10, TrainingCalc.planOverdueDays("in_progress", tenAgo, NOW));
        assertEquals(0, TrainingCalc.planOverdueDays("completed", tenAgo, NOW));
        assertEquals(0, TrainingCalc.planOverdueDays("planned", PortalLearningCalc.formatDate(NOW.plusDays(5)), NOW));
    }

    @Test
    void 证书有效_未过期边界() {
        assertTrue(TrainingCalc.isCertValid(PortalLearningCalc.formatDate(NOW), NOW), "当天到期仍有效");
        assertTrue(TrainingCalc.isCertValid(PortalLearningCalc.formatDate(NOW.plusDays(1)), NOW));
        assertFalse(TrainingCalc.isCertValid(PortalLearningCalc.formatDate(NOW.minusDays(1)), NOW), "昨天到期已失效");
        assertFalse(TrainingCalc.isCertValid(null, NOW), "无证书无效");
        assertFalse(TrainingCalc.isCertValid("bad", NOW));
    }

    @Test
    void 必修有效结业_计数口径() {
        List<FePartnerPortalCourse> courses = List.of(course(9101L, true), course(9102L, false), course(9105L, true));
        String valid = PortalLearningCalc.formatDate(NOW.plusDays(100));
        String expired = PortalLearningCalc.formatDate(NOW.minusDays(1));
        List<FePartnerPortalEnrollment> enrollments = List.of(
                enrollment(9101L, "completed", 100, valid),     // 必修+结业+有效 → 计
                enrollment(9102L, "completed", 100, valid),     // 非必修 → 不计
                enrollment(9105L, "completed", 100, expired),   // 证书过期 → 不计
                enrollment(9105L, "enrolled", 50, null),        // 未结业 → 不计
                enrollment(9105L, "completed", 100, valid));    // 必修+结业+有效 → 计
        assertEquals(2, TrainingCalc.countValidRequiredCompleted(enrollments, courses, NOW));
    }

    @Test
    void 金牌门禁_2门通过与缺口文案() {
        assertTrue(TrainingCalc.goldGate(2).getPassed());
        assertTrue(TrainingCalc.goldGate(3).getPassed());
        assertTrue(TrainingCalc.goldGate(2).getReasons().isEmpty());
        PartnerTrainingGateResultDTO one = TrainingCalc.goldGate(1);
        assertFalse(one.getPassed());
        assertEquals(List.of("必修有效结业 1/2 门，缺口 1 门"), one.getReasons());
        assertEquals(List.of("必修有效结业 0/2 门，缺口 2 门"), TrainingCalc.goldGate(0).getReasons());
    }

    @Test
    void 合规门禁_四态逐字文案() {
        String valid = PortalLearningCalc.formatDate(NOW.plusDays(100));
        String expired = PortalLearningCalc.formatDate(NOW.minusDays(1));
        assertTrue(TrainingCalc.complianceGate(enrollment(9105L, "completed", 100, valid), NOW).getPassed());
        assertEquals(List.of("合规必修未报名"), TrainingCalc.complianceGate(null, NOW).getReasons());
        assertEquals(List.of("合规必修未结业（当前 40%）"),
                TrainingCalc.complianceGate(enrollment(9105L, "enrolled", 40, null), NOW).getReasons());
        assertEquals(List.of("合规证书已过期，需复训"),
                TrainingCalc.complianceGate(enrollment(9105L, "completed", 100, expired), NOW).getReasons());
    }

    @Test
    void 合规适用_certified及以上且active() {
        assertTrue(TrainingCalc.complianceApplies(List.of(cert("certified", "active"))));
        assertTrue(TrainingCalc.complianceApplies(List.of(cert("strategic", "active"))));
        assertFalse(TrainingCalc.complianceApplies(List.of(cert("registered", "active"))), "registered 不强制");
        assertFalse(TrainingCalc.complianceApplies(List.of(cert("gold", "expired"))), "非 active 不触发");
        assertFalse(TrainingCalc.complianceApplies(List.of()));
        assertTrue(TrainingCalc.isComplianceLevel("gold"));
        assertFalse(TrainingCalc.isComplianceLevel("registered"));
    }

    @Test
    void 考试裁决_通过线与剩余机会() {
        assertEquals("通过", TrainingCalc.examVerdict(80, 1));
        assertEquals("通过", TrainingCalc.examVerdict(100, 3));
        assertEquals("未通过（通过线 80 分，剩余 2 次机会）", TrainingCalc.examVerdict(79, 1));
        assertEquals("未通过（通过线 80 分，剩余 1 次机会）", TrainingCalc.examVerdict(76, 2));
        assertEquals("未通过（通过线 80 分，剩余 0 次机会）", TrainingCalc.examVerdict(50, 3));
    }

    @Test
    void 比率_四位小数与空样本null() {
        assertEquals(new BigDecimal("0.5000"), TrainingCalc.rate(1, 2));
        assertEquals(new BigDecimal("0.3333"), TrainingCalc.rate(1, 3));
        assertEquals(new BigDecimal("1.0000"), TrainingCalc.rate(3, 3));
        assertNull(TrainingCalc.rate(0, 0), "无样本 null");
    }

    // ==================== 测试辅助 ====================

    private static FePartnerPortalCourse course(Long id, boolean required) {
        return new FePartnerPortalCourse().setId(id).setRequired(required);
    }

    private static FePartnerPortalEnrollment enrollment(Long courseId, String status, int progress, String certValidTo) {
        return new FePartnerPortalEnrollment().setCourseId(courseId).setStatus(status)
                .setProgress(progress).setCertValidTo(certValidTo);
    }

    private static FePartnerEcoCert cert(String level, String status) {
        return new FePartnerEcoCert().setLevel(level).setStatus(status);
    }
}