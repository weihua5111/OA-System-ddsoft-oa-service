package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.enums.PartnerEnrollmentStatusEnum;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * 门户学习纯计算（契约 05 卷 §5.6：学习过期/证书有效期由后端按 demo 同套常量算）。
 * 20261116-chenweihua：常量唯一来源 demo/portal.ts（COURSE_VALID_DAYS / CERT_VALID_DAYS /
 * QUAL_EXPIRING_DAYS），学习推进步长 +25、满 100 结业逐字搬 studyCourse。
 *
 * <p>纯函数、无状态、不依赖 Spring；日期解析失败按 null 兜底（派生计算不抛错，
 * 入参形状校验在应用层）。日期粒度 yyyy-MM-dd（demo 种子即日期）。
 */
public final class PortalLearningCalc {

    /** 报名后超过该天数未完成即学习过期 */
    public static final int COURSE_VALID_DAYS = 90;

    /** 培训证书有效期（天）：结业日 + 该天数 */
    public static final int CERT_VALID_DAYS = 365;

    /** 证书临期窗口（天）：剩余 ≤ 该天数提醒复训 */
    public static final int CERT_EXPIRING_DAYS = 60;

    /** 学习推进步长：每次 +25% */
    public static final int STUDY_STEP = 25;

    /** 进度上限：满 100 自动结业 */
    public static final int PROGRESS_MAX = 100;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private PortalLearningCalc() {
    }

    /** 解析日期 yyyy-MM-dd；空/非法按 null 兜底 */
    public static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** 格式化日期 yyyy-MM-dd；null → null */
    public static String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE);
    }

    /** 当前日期 */
    public static LocalDate today() {
        return LocalDate.now();
    }

    /** 距某日期已过去的天数（date 非法 → 0） */
    public static long daysSince(String date, LocalDate now) {
        LocalDate d = parseDate(date);
        return d == null ? 0L : ChronoUnit.DAYS.between(d, now);
    }

    /** 学习过期：报名超 COURSE_VALID_DAYS 天（demo isEnrollmentExpired 同口径，严格大于） */
    public static boolean isEnrollmentExpired(String enrolledAt, LocalDate now) {
        return daysSince(enrolledAt, now) > COURSE_VALID_DAYS;
    }

    /** 证书有效期 = 结业日 + CERT_VALID_DAYS 天 */
    public static LocalDate nextCertValidTo(LocalDate completedAt) {
        return completedAt == null ? null : completedAt.plusDays(CERT_VALID_DAYS);
    }

    /** 证书剩余天数（certValidTo − now；非法 → 0，负数=已过期） */
    public static long certDaysToExpiry(String certValidTo, LocalDate now) {
        LocalDate d = parseDate(certValidTo);
        return d == null ? 0L : ChronoUnit.DAYS.between(now, d);
    }

    /** 证书临期：已结业 + 证书非空 + 剩余在 [0, CERT_EXPIRING_DAYS]（demo portal.ts isCertExpiringSoon 逐字守卫） */
    public static boolean isCertExpiringSoon(FePartnerPortalEnrollment e, LocalDate now) {
        if (e == null || !PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus())
                || e.getCertValidTo() == null || e.getCertValidTo().isBlank()) {
            return false;
        }
        long days = certDaysToExpiry(e.getCertValidTo(), now);
        return days >= 0 && days <= CERT_EXPIRING_DAYS;
    }
}
