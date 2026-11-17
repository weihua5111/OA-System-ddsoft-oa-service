package org.flowengine.partner.application.support;

import org.flowengine.partner.application.dto.PartnerTrainingGateResultDTO;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.enums.PartnerEnrollmentStatusEnum;
import org.flowengine.partner.domain.enums.PartnerEcoCertStatusEnum;
import org.flowengine.partner.domain.enums.PartnerTrainingPlanStatusEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 培训与考试纯计算（契约 05 卷 §5.5：闸门阈值唯一来源 demo/training.ts，判定在后端）。
 * 20261116-chenweihua：EXAM_PASS_SCORE=80 / EXAM_MAX_ATTEMPTS=3 / GOLD_REQUIRED_COMPLETIONS=2 /
 * 合规课按 code=CMP-401 识别（不硬编码 id）/ 合规适用 certified+。
 *
 * <p>纯函数、无状态、不依赖 Spring；日期粒度 yyyy-MM-dd，复用 PortalLearningCalc 日期助手。
 * 必修有效结业＝completed 且证书未过期（证书过期＝结业失效需复训，demo validRequiredCompleted 同口径）。
 */
public final class TrainingCalc {

    /** 考试通过线：≥ 该分视为通过 */
    public static final int EXAM_PASS_SCORE = 80;

    /** 补考上限制：同伙伴同课程最多考该次数（含首考） */
    public static final int EXAM_MAX_ATTEMPTS = 3;

    /** 金牌认证门禁：必修有效结业门数下限 */
    public static final int GOLD_REQUIRED_COMPLETIONS = 2;

    /** 合规必修课编号（门户课程 cs05 = CMP-401 合规与反商业贿赂，按 code 识别） */
    public static final String COMPLIANCE_COURSE_CODE = "CMP-401";

    /** 合规门禁适用的认证等级：registered 仅备案不强制，certified 及以上必须合规结业 */
    public static final Set<String> COMPLIANCE_CERT_LEVELS = Set.of("certified", "gold", "strategic");

    private TrainingCalc() {
    }

    /** 计划逾期：未完成且未取消，目标日期已过（demo isPlanOverdue 同口径，严格大于） */
    public static boolean isPlanOverdue(String status, String targetDate, LocalDate now) {
        boolean active = PartnerTrainingPlanStatusEnum.PLANNED.getCode().equals(status)
                || PartnerTrainingPlanStatusEnum.IN_PROGRESS.getCode().equals(status);
        return active && PortalLearningCalc.daysSince(targetDate, now) > 0;
    }

    /** 计划逾期天数（未逾期为 0） */
    public static int planOverdueDays(String status, String targetDate, LocalDate now) {
        return isPlanOverdue(status, targetDate, now) ? (int) PortalLearningCalc.daysSince(targetDate, now) : 0;
    }

    /** 证书有效：certValidTo 存在且未过期（demo daysSince(certValidTo) <= 0，即 today <= certValidTo） */
    public static boolean isCertValid(String certValidTo, LocalDate now) {
        return PortalLearningCalc.parseDate(certValidTo) != null
                && PortalLearningCalc.daysSince(certValidTo, now) <= 0;
    }

    /** 必修有效结业门数：课程必修 + 报名 completed + 证书未过期（demo validRequiredCompleted） */
    public static int countValidRequiredCompleted(List<FePartnerPortalEnrollment> enrollments,
                                                  List<FePartnerPortalCourse> courses, LocalDate now) {
        Set<Long> requiredCourseIds = new HashSet<>();
        for (FePartnerPortalCourse c : courses) {
            if (Boolean.TRUE.equals(c.getRequired())) {
                requiredCourseIds.add(c.getId());
            }
        }
        int count = 0;
        for (FePartnerPortalEnrollment e : enrollments) {
            if (requiredCourseIds.contains(e.getCourseId())
                    && PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus())
                    && isCertValid(e.getCertValidTo(), now)) {
                count++;
            }
        }
        return count;
    }

    /** 金牌门禁：≥ GOLD_REQUIRED_COMPLETIONS 门必修有效结业（demo goldGate 逐字文案） */
    public static PartnerTrainingGateResultDTO goldGate(int validRequiredCompleted) {
        if (validRequiredCompleted >= GOLD_REQUIRED_COMPLETIONS) {
            return new PartnerTrainingGateResultDTO().setPassed(true).setReasons(new ArrayList<>());
        }
        List<String> reasons = new ArrayList<>();
        reasons.add("必修有效结业 " + validRequiredCompleted + "/" + GOLD_REQUIRED_COMPLETIONS
                + " 门，缺口 " + (GOLD_REQUIRED_COMPLETIONS - validRequiredCompleted) + " 门");
        return new PartnerTrainingGateResultDTO().setPassed(false).setReasons(reasons);
    }

    /** 合规门禁：合规课有效结业（demo complianceGate 逐字文案；e 为该伙伴合规课报名，可空） */
    public static PartnerTrainingGateResultDTO complianceGate(FePartnerPortalEnrollment e, LocalDate now) {
        if (e != null && PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus())
                && isCertValid(e.getCertValidTo(), now)) {
            return new PartnerTrainingGateResultDTO().setPassed(true).setReasons(new ArrayList<>());
        }
        List<String> reasons = new ArrayList<>();
        if (e == null) {
            reasons.add("合规必修未报名");
        } else if (!PartnerEnrollmentStatusEnum.COMPLETED.getCode().equals(e.getStatus())) {
            int progress = e.getProgress() == null ? 0 : e.getProgress();
            reasons.add("合规必修未结业（当前 " + progress + "%）");
        } else {
            reasons.add("合规证书已过期，需复训");
        }
        return new PartnerTrainingGateResultDTO().setPassed(false).setReasons(reasons);
    }

    /** 认证等级是否触发合规门禁（certified 及以上） */
    public static boolean isComplianceLevel(String level) {
        return level != null && COMPLIANCE_CERT_LEVELS.contains(level);
    }

    /** 该伙伴认证是否触发合规门禁：持有效（active）certified+ 认证（demo complianceApplies） */
    public static boolean complianceApplies(List<FePartnerEcoCert> certs) {
        return certs.stream().anyMatch(c ->
                PartnerEcoCertStatusEnum.ACTIVE.getCode().equals(c.getStatus()) && isComplianceLevel(c.getLevel()));
    }

    /** 考试裁决文案（demo recordExam verdict 逐字）：≥80 通过，否则点名剩余机会 */
    public static String examVerdict(int score, int attempt) {
        if (score >= EXAM_PASS_SCORE) {
            return "通过";
        }
        return "未通过（通过线 " + EXAM_PASS_SCORE + " 分，剩余 " + (EXAM_MAX_ATTEMPTS - attempt) + " 次机会）";
    }

    /** 比率 0–1 保留 4 位（HALF_UP）；分母为 0 → null（demo 无样本 null 同口径） */
    public static BigDecimal rate(long numerator, long denominator) {
        if (denominator == 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }
}