package org.flowengine.partner.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.dto.PartnerHealthRowDTO;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerEngagementLevelEnum;
import org.flowengine.partner.domain.enums.PartnerQualificationStatusEnum;
import org.flowengine.partner.domain.enums.PartnerReviewStatusEnum;
import org.flowengine.partner.domain.enums.PartnerSensitiveStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 伙伴健康度合成计算（契约 01 卷 §1.4，demo governance.ts buildHealthRows 逐字复刻）。
 * 20261116-chenweihua：批量加载后内存计算（每表一次查询，禁止 N+1）；
 * 本类只做纯计算，不碰仓储 —— 数据分组由应用服务装好后传入，单测可直接构造入参覆盖公式。
 *
 * <p>公式真源（demo 逐字）：
 * GRADE_SCORE A95/B85/C70/D55/E35；perfOf 取首条 tier 对应角色 ?? roles[0]，grade ?? 'C'；
 * complianceOf 100 − 失效×20 − 临期×8 − 逾期复审×20 − pending 敏感×15（clamp）；
 * riskOf KYB fail×20（P3 计 0）+ blacklisted 40 else frozen 20 + tier.riskLevel×0.3（cap 100）；
 * healthScore = clamp(0.5×perf + 0.5×compliance − risk)；quadrant = healthQuadrantOf(level, healthScore)。
 */
@Slf4j
public final class PartnerHealthCalc {

    /** roles JSON 文本解析器（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 角色等级 → 绩效分（demo GRADE_SCORE 逐字） */
    private static final Map<String, Integer> GRADE_SCORE = Map.of("A", 95, "B", 85, "C", 70, "D", 55, "E", 35);

    /** 无伙伴时的绩效等级占位（demo perfOf 逐字：grade '—'） */
    private static final String NO_PARTNER_GRADE = "—";

    private PartnerHealthCalc() {
    }

    /**
     * 合成健康度行。
     *
     * @param metrics          行键：scope 内的参与度指标记录
     * @param partners         伙伴主档按 id 分组
     * @param tiers            分层按 partnerId 分组（取首条，demo gdb.tiers.find 逐字）
     * @param qualifications   资质按 partnerId 分组
     * @param reviewPlans      复审计划按 partnerId 分组
     * @param sensitiveChanges 敏感变更按 partnerId 分组
     */
    public static List<PartnerHealthRowDTO> buildRows(List<FePartnerEngagementMetric> metrics,
                                                      Map<Long, FePartner> partners,
                                                      Map<Long, List<FePartnerTier>> tiers,
                                                      Map<Long, List<FePartnerQualification>> qualifications,
                                                      Map<Long, List<FePartnerReviewPlan>> reviewPlans,
                                                      Map<Long, List<FePartnerSensitiveChange>> sensitiveChanges) {
        List<PartnerHealthRowDTO> rows = new ArrayList<>();
        if (metrics == null) {
            return rows;
        }
        for (FePartnerEngagementMetric metric : metrics) {
            if (metric == null) {
                continue;
            }
            Long partnerId = metric.getPartnerId();
            FePartner partner = partners == null ? null : partners.get(partnerId);
            FePartnerTier tier = firstTier(tiers, partnerId);

            Perf perf = perfOf(partner, tier);
            Compliance compliance = complianceOf(qualifications, reviewPlans, sensitiveChanges, partnerId);
            Risk risk = riskOf(partner, tier);
            int healthScore = clampScore(0.5 * perf.score + 0.5 * compliance.score - risk.penalty);

            PartnerHealthRowDTO row = new PartnerHealthRowDTO();
            row.setId(metric.getId());
            row.setPartnerId(partnerId);
            row.setPartnerName(partner != null && partner.getShortName() != null
                    ? partner.getShortName() : String.valueOf(partnerId));
            row.setPeriod(metric.getPeriod());
            row.setLoginDays(metric.getLoginDays());
            row.setProfileCompleteness(metric.getProfileCompleteness());
            row.setTrainingCompletion(metric.getTrainingCompletion());
            row.setAssetDownload(metric.getAssetDownload());
            row.setResponseHours(metric.getResponseHours());
            row.setActiveScore(metric.getActiveScore());
            row.setLevel(metric.getLevel());
            row.setQuadrant(PartnerEngagementLevelEnum.quadrantOf(metric.getLevel(), healthScore));
            row.setHealthScore(healthScore);
            row.setPerfGrade(perf.grade);
            List<String> issues = new ArrayList<>(compliance.issues);
            issues.addAll(risk.issues);
            row.setIssues(issues);
            rows.add(row);
        }
        return rows;
    }

    // ==================== demo 三个子公式逐字 ====================

    /** 绩效：伙伴在其主要角色上的等级分（demo perfOf 逐字） */
    private static Perf perfOf(FePartner partner, FePartnerTier tier) {
        if (partner == null) {
            return new Perf(0, NO_PARTNER_GRADE);
        }
        List<PartnerRoleItem> roles = readRoles(partner.getRoles());
        PartnerRoleItem role = null;
        if (tier != null && tier.getRoleType() != null) {
            for (PartnerRoleItem item : roles) {
                if (item != null && tier.getRoleType().equals(item.getType())) {
                    role = item;
                    break;
                }
            }
        }
        if (role == null && !roles.isEmpty()) {
            role = roles.get(0);
        }
        String grade = role != null && role.getGrade() != null ? role.getGrade() : "C";
        return new Perf(GRADE_SCORE.getOrDefault(grade, GRADE_SCORE.get("C")), grade);
    }

    /** 合规健康：资质失效 / 临期 / 复审逾期 / 敏感变更待复核扣分（demo complianceOf 逐字） */
    private static Compliance complianceOf(Map<Long, List<FePartnerQualification>> qualifications,
                                           Map<Long, List<FePartnerReviewPlan>> reviewPlans,
                                           Map<Long, List<FePartnerSensitiveChange>> sensitiveChanges,
                                           Long partnerId) {
        int score = 100;
        List<String> issues = new ArrayList<>();
        List<FePartnerQualification> quals = groupOf(qualifications, partnerId);
        int invalid = 0;
        int expiring = 0;
        for (FePartnerQualification qual : quals) {
            if (qual == null) {
                continue;
            }
            if (PartnerQualificationStatusEnum.EXPIRED.getCode().equals(qual.getStatus())
                    || PartnerQualificationStatusEnum.REVOKED.getCode().equals(qual.getStatus())) {
                invalid++;
            } else if (PartnerQualificationStatusEnum.EXPIRING.getCode().equals(qual.getStatus())) {
                expiring++;
            }
        }
        if (invalid > 0) {
            score -= invalid * 20;
            issues.add(invalid + " 项资质失效/吊销");
        }
        if (expiring > 0) {
            score -= expiring * 8;
            issues.add(expiring + " 项资质临期");
        }
        int overdue = 0;
        for (FePartnerReviewPlan plan : groupOf(reviewPlans, partnerId)) {
            if (plan != null && PartnerReviewStatusEnum.OVERDUE.getCode().equals(plan.getStatus())) {
                overdue++;
            }
        }
        if (overdue > 0) {
            score -= overdue * 20;
            issues.add(overdue + " 项复审逾期");
        }
        int pending = 0;
        for (FePartnerSensitiveChange change : groupOf(sensitiveChanges, partnerId)) {
            if (change != null && PartnerSensitiveStatusEnum.PENDING.getCode().equals(change.getStatus())) {
                pending++;
            }
        }
        if (pending > 0) {
            score -= pending * 15;
            issues.add(pending + " 条敏感变更待复核");
        }
        return new Compliance(clampScore(score), issues);
    }

    /**
     * 风险扣分（demo riskOf 逐字）：KYB fail×20（P3 未落地计 0）+ 黑名单/冻结 + 分层风险分×0.3，cap 100。
     * 黑名单判定走主档 status（生效黑名单的等价判定，不另查黑名单表，契约 §1.4 收敛）。
     */
    private static Risk riskOf(FePartner partner, FePartnerTier tier) {
        double penalty = 0;
        List<String> issues = new ArrayList<>();
        if (partner != null && PartnerStatusEnum.BLACKLISTED.getCode().equals(partner.getStatus())) {
            penalty += 40;
            issues.add("已在黑名单");
        } else if (partner != null && PartnerStatusEnum.FROZEN.getCode().equals(partner.getStatus())) {
            penalty += 20;
            issues.add("伙伴已冻结");
        }
        if (tier != null && tier.getRiskLevel() != null) {
            penalty += tier.getRiskLevel() * 0.3;
        }
        return new Risk(Math.min(100, penalty), issues);
    }

    // ==================== 内部工具 ====================

    /** demo clampScore 逐字：Math.max(0, Math.min(100, Math.round(v))) */
    private static int clampScore(double value) {
        return (int) Math.max(0, Math.min(100, Math.round(value)));
    }

    private static FePartnerTier firstTier(Map<Long, List<FePartnerTier>> tiers, Long partnerId) {
        List<FePartnerTier> list = groupOf(tiers, partnerId);
        return list.isEmpty() ? null : list.get(0);
    }

    private static <T> List<T> groupOf(Map<Long, List<T>> grouped, Long partnerId) {
        if (grouped == null || partnerId == null) {
            return List.of();
        }
        List<T> list = grouped.get(partnerId);
        return list == null ? List.of() : list;
    }

    private static List<PartnerRoleItem> readRoles(String rolesJson) {
        if (StringUtils.isBlank(rolesJson)) {
            return List.of();
        }
        try {
            PartnerRoleItem[] items = JSON.readValue(rolesJson, PartnerRoleItem[].class);
            return items == null ? List.of() : Arrays.asList(items);
        } catch (Exception e) {
            log.warn("[伙伴·健康度] 主档 roles JSON 解析失败，按空角色处理: {}", e.getMessage());
            return List.of();
        }
    }

    /** 绩效子结果 */
    private record Perf(int score, String grade) {
    }

    /** 合规子结果 */
    private record Compliance(int score, List<String> issues) {
    }

    /** 风险子结果 */
    private record Risk(double penalty, List<String> issues) {
    }
}