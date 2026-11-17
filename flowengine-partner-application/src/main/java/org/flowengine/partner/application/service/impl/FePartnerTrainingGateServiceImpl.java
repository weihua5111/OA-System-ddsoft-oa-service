package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.application.dto.PartnerTrainingGateRowDTO;
import org.flowengine.partner.application.dto.PartnerTrainingMetricsDTO;
import org.flowengine.partner.application.service.FePartnerTrainingGateService;
import org.flowengine.partner.application.support.PortalLearningCalc;
import org.flowengine.partner.application.support.TrainingCalc;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.enums.PartnerCertLevelEnum;
import org.flowengine.partner.domain.enums.PartnerEcoCertStatusEnum;
import org.flowengine.partner.domain.enums.PartnerEnrollmentStatusEnum;
import org.flowengine.partner.domain.enums.PartnerTrainingPlanStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerEcoCertRepository;
import org.flowengine.partner.domain.repository.FePartnerExamRecordRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalEnrollmentRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerTrainingPlanRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 培训闸门与指标应用服务（契约 05 卷 §5.5：闸门判定在后端）。
 * 20261116-chenweihua：只注入 Repository 端口（认证/报名/课程/主档/计划/考试）。
 * 一次性批量加载认证 + 报名 + 课程并按伙伴分组（避免 N+1），主档批量 selectByIds。
 *
 * <p>gateRows 逐字搬 demo gateRows（每证一行，requiredDone/requiredTotal/gold/compliance/
 * complianceRequired/expiringCerts）；metrics 逐字搬 trainingMetrics（比率 0–1 四位，无样本 null）。
 * 合规课按 code=CMP-401 识别；合规风险伙伴＝持有效 certified+ 但合规门禁未过。
 */
@Slf4j
@Service("partnerTrainingGateService")
@RequiredArgsConstructor
public class FePartnerTrainingGateServiceImpl implements FePartnerTrainingGateService {

    private final FePartnerEcoCertRepository ecoCertRepository;
    private final FePartnerPortalEnrollmentRepository enrollmentRepository;
    private final FePartnerPortalCourseRepository courseRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerTrainingPlanRepository planRepository;
    private final FePartnerExamRecordRepository examRepository;

    @Override
    public List<PartnerTrainingGateRowDTO> gateRows() {
        GateContext ctx = buildContext();
        if (ctx.certs.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> partnerIds = ctx.certs.stream().map(FePartnerEcoCert::getPartnerId).distinct().toList();
        Map<Long, FePartner> partners = partnerRepository.selectByIds(partnerIds).stream()
                .collect(Collectors.toMap(FePartner::getId, p -> p, (a, b) -> a));
        List<PartnerTrainingGateRowDTO> rows = new ArrayList<>();
        for (FePartnerEcoCert c : ctx.certs) {
            List<FePartnerPortalEnrollment> pe = ctx.enrollmentsByPartner.getOrDefault(c.getPartnerId(), List.of());
            int requiredDone = TrainingCalc.countValidRequiredCompleted(pe, ctx.courses, ctx.now);
            FePartnerPortalEnrollment complianceEnrollment = pe.stream()
                    .filter(e -> ctx.complianceCourseId != null && ctx.complianceCourseId.equals(e.getCourseId()))
                    .findFirst().orElse(null);
            FePartner partner = partners.get(c.getPartnerId());
            String partnerName = partner == null || partner.getShortName() == null
                    ? String.valueOf(c.getPartnerId()) : partner.getShortName();
            PartnerCertLevelEnum level = PartnerCertLevelEnum.of(c.getLevel());
            int expiring = (int) pe.stream()
                    .filter(e -> PortalLearningCalc.isCertExpiringSoon(e, ctx.now)).count();
            rows.add(new PartnerTrainingGateRowDTO()
                    .setPartnerId(c.getPartnerId())
                    .setPartner(partnerName)
                    .setCertLevel(level == null ? c.getLevel() : level.getLabel())
                    .setCertStatus(c.getStatus())
                    .setCertValidTo(c.getValidTo())
                    .setRequiredDone(requiredDone)
                    .setRequiredTotal(ctx.requiredTotal)
                    .setGold(TrainingCalc.goldGate(requiredDone))
                    .setCompliance(TrainingCalc.complianceGate(complianceEnrollment, ctx.now))
                    .setComplianceRequired(TrainingCalc.complianceApplies(
                            ctx.certsByPartner.getOrDefault(c.getPartnerId(), List.of())))
                    .setExpiringCerts(expiring));
        }
        return rows;
    }

    @Override
    public PartnerTrainingMetricsDTO metrics() {
        GateContext ctx = buildContext();
        List<FePartnerTrainingPlan> plans = planRepository.selectAlive();
        List<FePartnerExamRecord> exams = examRepository.selectAlive();

        int totalPlans = plans.size();
        int overduePlans = (int) plans.stream()
                .filter(p -> TrainingCalc.isPlanOverdue(p.getStatus(), p.getTargetDate(), ctx.now)).count();
        int activePlans = (int) plans.stream().filter(p ->
                PartnerTrainingPlanStatusEnum.PLANNED.getCode().equals(p.getStatus())
                        || PartnerTrainingPlanStatusEnum.IN_PROGRESS.getCode().equals(p.getStatus())).count();
        int completedPlans = (int) plans.stream()
                .filter(p -> PartnerTrainingPlanStatusEnum.COMPLETED.getCode().equals(p.getStatus())).count();
        long effective = plans.stream()
                .filter(p -> !PartnerTrainingPlanStatusEnum.CANCELLED.getCode().equals(p.getStatus())).count();

        int examCount = exams.size();
        long passed = exams.stream().filter(e -> e.getScore() != null && e.getScore() >= TrainingCalc.EXAM_PASS_SCORE).count();
        List<FePartnerExamRecord> firsts = exams.stream()
                .filter(e -> e.getAttempt() != null && e.getAttempt() == 1).toList();
        long firstPassed = firsts.stream()
                .filter(e -> e.getScore() != null && e.getScore() >= TrainingCalc.EXAM_PASS_SCORE).count();

        List<Long> certPartners = ctx.certs.stream().map(FePartnerEcoCert::getPartnerId).distinct().toList();
        int goldEligible = 0;
        for (Long id : certPartners) {
            int done = TrainingCalc.countValidRequiredCompleted(
                    ctx.enrollmentsByPartner.getOrDefault(id, List.of()), ctx.courses, ctx.now);
            if (Boolean.TRUE.equals(TrainingCalc.goldGate(done).getPassed())) {
                goldEligible++;
            }
        }
        List<Long> riskCandidates = ctx.certs.stream()
                .filter(c -> PartnerEcoCertStatusEnum.ACTIVE.getCode().equals(c.getStatus())
                        && TrainingCalc.isComplianceLevel(c.getLevel()))
                .map(FePartnerEcoCert::getPartnerId).distinct().toList();
        int complianceRisk = 0;
        for (Long id : riskCandidates) {
            FePartnerPortalEnrollment ce = ctx.enrollmentsByPartner.getOrDefault(id, List.of()).stream()
                    .filter(e -> ctx.complianceCourseId != null && ctx.complianceCourseId.equals(e.getCourseId()))
                    .findFirst().orElse(null);
            if (!Boolean.TRUE.equals(TrainingCalc.complianceGate(ce, ctx.now).getPassed())) {
                complianceRisk++;
            }
        }
        int expiringCerts = (int) ctx.allEnrollments.stream()
                .filter(e -> PortalLearningCalc.isCertExpiringSoon(e, ctx.now)).count();

        return new PartnerTrainingMetricsDTO()
                .setTotalPlans(totalPlans)
                .setOverduePlans(overduePlans)
                .setActivePlans(activePlans)
                .setCompletedPlans(completedPlans)
                .setPlanCompletionRate(TrainingCalc.rate(completedPlans, effective))
                .setExamCount(examCount)
                .setExamPassRate(TrainingCalc.rate(passed, examCount))
                .setFirstAttemptPassRate(TrainingCalc.rate(firstPassed, firsts.size()))
                .setGoldEligible(goldEligible)
                .setComplianceRisk(complianceRisk)
                .setExpiringCerts(expiringCerts);
    }

    // ==================== 内部工具 ====================

    /** 一次性加载闸门上下文（认证/课程/报名分组），gateRows 与 metrics 共用，避免 N+1 */
    private GateContext buildContext() {
        GateContext ctx = new GateContext();
        ctx.now = PortalLearningCalc.today();
        ctx.certs = ecoCertRepository.selectAlive();
        ctx.courses = courseRepository.selectAlive();
        ctx.allEnrollments = enrollmentRepository.selectAlive();
        ctx.enrollmentsByPartner = ctx.allEnrollments.stream()
                .collect(Collectors.groupingBy(FePartnerPortalEnrollment::getPartnerId));
        ctx.certsByPartner = ctx.certs.stream()
                .collect(Collectors.groupingBy(FePartnerEcoCert::getPartnerId));
        ctx.requiredTotal = (int) ctx.courses.stream().filter(c -> Boolean.TRUE.equals(c.getRequired())).count();
        ctx.complianceCourseId = ctx.courses.stream()
                .filter(c -> TrainingCalc.COMPLIANCE_COURSE_CODE.equals(c.getCode()))
                .map(FePartnerPortalCourse::getId).findFirst().orElse(null);
        return ctx;
    }

    /** 闸门上下文（私有承载，一次性加载分组） */
    private static final class GateContext {
        private LocalDate now;
        private List<FePartnerEcoCert> certs;
        private List<FePartnerPortalCourse> courses;
        private List<FePartnerPortalEnrollment> allEnrollments;
        private Map<Long, List<FePartnerPortalEnrollment>> enrollmentsByPartner;
        private Map<Long, List<FePartnerEcoCert>> certsByPartner;
        private Long complianceCourseId;
        private int requiredTotal;
    }
}