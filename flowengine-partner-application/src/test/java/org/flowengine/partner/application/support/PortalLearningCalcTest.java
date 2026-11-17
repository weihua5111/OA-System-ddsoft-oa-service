package org.flowengine.partner.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 门户学习纯计算单测（契约 05 卷 §5.6，真源 demo/portal.ts 常量与派生函数）。
 * 20261116-chenweihua：钉住学习过期严格大于 90 天边界、证书有效期 +365、临期窗口 [0,60]、日期解析防御。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@Tag("dev")
@Tag("local")
class PortalLearningCalcTest {

    private static final LocalDate NOW = LocalDate.of(2026, 11, 16);

    @Test
    void 学习过期_严格大于90天边界() {
        // 恰好 90 天不超时（严格大于）
        assertFalse(PortalLearningCalc.isEnrollmentExpired(
                PortalLearningCalc.formatDate(NOW.minusDays(90)), NOW), "恰好 90 天不算过期");
        assertTrue(PortalLearningCalc.isEnrollmentExpired(
                PortalLearningCalc.formatDate(NOW.minusDays(91)), NOW), "91 天过期");
        assertFalse(PortalLearningCalc.isEnrollmentExpired(
                PortalLearningCalc.formatDate(NOW.minusDays(1)), NOW), "刚报名不过期");
    }

    @Test
    void 证书有效期_结业加365天() {
        assertEquals(LocalDate.of(2027, 11, 16), PortalLearningCalc.nextCertValidTo(NOW));
        assertNull(PortalLearningCalc.nextCertValidTo(null));
    }

    @Test
    void 证书临期_已结业有证书且窗口0到60天() {
        assertTrue(PortalLearningCalc.isCertExpiringSoon(
                enrollment("completed", PortalLearningCalc.formatDate(NOW.plusDays(60))), NOW), "剩余 60 天临期");
        assertTrue(PortalLearningCalc.isCertExpiringSoon(
                enrollment("completed", PortalLearningCalc.formatDate(NOW)), NOW), "当天到期临期");
        assertFalse(PortalLearningCalc.isCertExpiringSoon(
                enrollment("completed", PortalLearningCalc.formatDate(NOW.plusDays(61))), NOW), "剩余 61 天不临期");
        assertFalse(PortalLearningCalc.isCertExpiringSoon(
                enrollment("completed", PortalLearningCalc.formatDate(NOW.minusDays(1))), NOW), "已过期不算临期");
        // demo 守卫：未结业 / 无证书 / null 报名均不临期（portal.ts isCertExpiringSoon 逐字）
        assertFalse(PortalLearningCalc.isCertExpiringSoon(
                enrollment("enrolled", PortalLearningCalc.formatDate(NOW.plusDays(10))), NOW), "学习中不算临期");
        assertFalse(PortalLearningCalc.isCertExpiringSoon(
                enrollment("completed", null), NOW), "无证书不算临期");
        assertFalse(PortalLearningCalc.isCertExpiringSoon(null, NOW), "null 报名不算临期");
        assertEquals(60L, PortalLearningCalc.certDaysToExpiry(
                PortalLearningCalc.formatDate(NOW.plusDays(60)), NOW));
    }

    private static FePartnerPortalEnrollment enrollment(String status, String certValidTo) {
        return new FePartnerPortalEnrollment().setStatus(status).setCertValidTo(certValidTo);
    }

    @Test
    void 日期解析_非法兜底null() {
        assertNull(PortalLearningCalc.parseDate(null));
        assertNull(PortalLearningCalc.parseDate("  "));
        assertNull(PortalLearningCalc.parseDate("2026/11/16"));
        assertNull(PortalLearningCalc.formatDate(null));
        assertEquals(0L, PortalLearningCalc.daysSince("bad", NOW));
        assertEquals(NOW, PortalLearningCalc.parseDate("2026-11-16"));
    }

    @Test
    void 常量_逐字demo() {
        assertEquals(90, PortalLearningCalc.COURSE_VALID_DAYS);
        assertEquals(365, PortalLearningCalc.CERT_VALID_DAYS);
        assertEquals(60, PortalLearningCalc.CERT_EXPIRING_DAYS);
        assertEquals(25, PortalLearningCalc.STUDY_STEP);
        assertEquals(100, PortalLearningCalc.PROGRESS_MAX);
    }
}
