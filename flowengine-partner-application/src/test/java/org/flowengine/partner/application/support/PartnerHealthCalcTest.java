package org.flowengine.partner.application.support;

import org.flowengine.partner.application.dto.PartnerHealthRowDTO;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261116-chenweihua：伙伴健康度合成的纯计算测试（真源 demo governance.ts buildHealthRows）。
 * 钉住 GRADE_SCORE A95/B85/C70/D55/E35、perfOf 角色匹配与缺省 C、
 * complianceOf 四类扣分（失效×20/临期×8/逾期复审×20/pending 敏感×15）与 clamp、
 * riskOf 黑名单 40/冻结 20 + 分层风险×0.3 cap100、healthScore=clamp(0.5×perf+0.5×compliance−risk)、
 * quadrant=活跃轴×治理健康轴（HEALTH_SPLIT=70）、issues 文案逐字、孤儿行占位。
 */
@Tag("dev")
@Tag("local")
class PartnerHealthCalcTest {

    private static final String ROLES_SUPPLIER_A_DEALER_D =
            "[{\"type\":\"supplier\",\"grade\":\"A\"},{\"type\":\"dealer\",\"grade\":\"D\"}]";
    private static final String ROLES_SUPPLIER_D_DEALER_A =
            "[{\"type\":\"supplier\",\"grade\":\"D\"},{\"type\":\"dealer\",\"grade\":\"A\"}]";

    @Test
    void 全量行_demo公式64分watch_issues逐字() {
        FePartnerEngagementMetric metric = metric(9001L, 1001L, "excellent");
        Map<Long, FePartner> partners = Map.of(1001L,
                partner(1001L, "测试伙伴", "qualified", ROLES_SUPPLIER_A_DEALER_D));
        Map<Long, List<FePartnerTier>> tiers = Map.of(1001L, List.of(tier("supplier", 20)));
        Map<Long, List<FePartnerQualification>> quals = Map.of(1001L, List.of(qual("expired")));
        Map<Long, List<FePartnerReviewPlan>> plans = Map.of(1001L, List.of(plan("overdue")));
        Map<Long, List<FePartnerSensitiveChange>> sens = Map.of(1001L, List.of(sensitive("pending")));

        List<PartnerHealthRowDTO> rows = PartnerHealthCalc.buildRows(
                List.of(metric), partners, tiers, quals, plans, sens);
        assertEquals(1, rows.size());
        PartnerHealthRowDTO row = rows.get(0);
        // perf A=95（tier.roleType=supplier 命中 A 级角色）；compliance 100−20−20−15=45；risk 20×0.3=6
        // healthScore = 0.5×95 + 0.5×45 − 6 = 64
        assertEquals(64, row.getHealthScore());
        assertEquals("watch", row.getQuadrant(), "excellent 活跃但 64<70 → watch");
        assertEquals("A", row.getPerfGrade());
        assertEquals(List.of("1 项资质失效/吊销", "1 项复审逾期", "1 条敏感变更待复核"), row.getIssues());
        assertEquals(9001L, row.getId(), "行键=参与度指标 id");
        assertEquals(1001L, row.getPartnerId());
        assertEquals("测试伙伴", row.getPartnerName(), "简称优先");
        assertEquals("2026-Q3", row.getPeriod());
        assertEquals("excellent", row.getLevel(), "level 原样透传（活跃轴）");
        assertEquals(0, new BigDecimal("97").compareTo(row.getActiveScore()));
        assertEquals(20, row.getLoginDays());
    }

    @Test
    void 孤儿行_无伙伴占位_50分risk() {
        FePartnerEngagementMetric metric = metric(9002L, 999999L, "risk");
        List<PartnerHealthRowDTO> rows = PartnerHealthCalc.buildRows(
                List.of(metric), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        assertEquals(1, rows.size());
        PartnerHealthRowDTO row = rows.get(0);
        // perf 0（grade —）+ compliance 100 − risk 0 → 50
        assertEquals(50, row.getHealthScore());
        assertEquals("—", row.getPerfGrade(), "无伙伴绩效等级占位 —");
        assertEquals("999999", row.getPartnerName(), "无主档回退 partnerId 字符串");
        assertEquals("risk", row.getQuadrant(), "risk 不活跃且 50<70 → risk");
        assertTrue(row.getIssues().isEmpty());
    }

    @Test
    void 绩效_tier角色匹配优先于首角色() {
        FePartnerEngagementMetric metric = metric(9003L, 1001L, "excellent");
        Map<Long, FePartner> partners = Map.of(1001L,
                partner(1001L, "测试伙伴", "qualified", ROLES_SUPPLIER_D_DEALER_A));
        Map<Long, List<FePartnerTier>> tiers = Map.of(1001L, List.of(tier("dealer", null)));

        PartnerHealthRowDTO row = PartnerHealthCalc.buildRows(
                List.of(metric), partners, tiers, Map.of(), Map.of(), Map.of()).get(0);
        assertEquals("A", row.getPerfGrade(), "tier.roleType=dealer 命中第二角色 A，而非首角色 D");
        // 0.5×95 + 0.5×100 − 0 = 97.5 → round 98
        assertEquals(98, row.getHealthScore());
        assertEquals("excellent", row.getQuadrant(), "活跃且 98≥70 → excellent");
    }

    @Test
    void 绩效_无匹配回退首角色_grade缺省与未知回退C分() {
        FePartnerEngagementMetric metric = metric(9004L, 1001L, "good");
        Map<Long, FePartner> partners = Map.of(1001L,
                partner(1001L, "测试伙伴", "qualified", ROLES_SUPPLIER_D_DEALER_A));

        // tier 角色不在 roles 里 → 回退 roles[0]=supplier D=55 → 0.5×55+50=77.5 → 78
        PartnerHealthRowDTO noMatch = PartnerHealthCalc.buildRows(List.of(metric), partners,
                Map.of(1001L, List.of(tier("service", null))), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals("D", noMatch.getPerfGrade());
        assertEquals(78, noMatch.getHealthScore());

        // 无 tier → 同样回退 roles[0]
        PartnerHealthRowDTO noTier = PartnerHealthCalc.buildRows(
                List.of(metric), partners, Map.of(), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals("D", noTier.getPerfGrade());
        assertEquals(78, noTier.getHealthScore());

        // grade 缺省 → C=70 → 0.5×70+50=85
        Map<Long, FePartner> noGrade = Map.of(1001L,
                partner(1001L, "测试伙伴", "qualified", "[{\"type\":\"supplier\"}]"));
        PartnerHealthRowDTO defaultC = PartnerHealthCalc.buildRows(
                List.of(metric), noGrade, Map.of(), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals("C", defaultC.getPerfGrade());
        assertEquals(85, defaultC.getHealthScore());

        // 未知 grade → 显示原样、分数回退 C
        Map<Long, FePartner> unknownGrade = Map.of(1001L,
                partner(1001L, "测试伙伴", "qualified", "[{\"type\":\"supplier\",\"grade\":\"X\"}]"));
        PartnerHealthRowDTO unknown = PartnerHealthCalc.buildRows(
                List.of(metric), unknownGrade, Map.of(), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals("X", unknown.getPerfGrade(), "未知等级原样展示");
        assertEquals(85, unknown.getHealthScore(), "未知等级分数回退 C=70");

        // roles 空 → C=70
        Map<Long, FePartner> noRoles = Map.of(1001L, partner(1001L, "测试伙伴", "qualified", null));
        PartnerHealthRowDTO emptyRoles = PartnerHealthCalc.buildRows(
                List.of(metric), noRoles, Map.of(), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals("C", emptyRoles.getPerfGrade());
        assertEquals(85, emptyRoles.getHealthScore());
    }

    @Test
    void 合规_四类扣分全开_clamp到零_issues顺序逐字() {
        FePartnerEngagementMetric metric = metric(9005L, 1001L, "watch");
        Map<Long, FePartner> partners = Map.of(1001L, partner(1001L, "测试伙伴", "qualified", null));
        Map<Long, List<FePartnerQualification>> quals = Map.of(1001L,
                Arrays.asList(qual("expired"), qual("revoked"), qual("expiring"), qual("expiring"),
                        qual("valid"), null));
        Map<Long, List<FePartnerReviewPlan>> plans = Map.of(1001L,
                Arrays.asList(plan("overdue"), plan("overdue"), plan("done")));
        Map<Long, List<FePartnerSensitiveChange>> sens = Map.of(1001L,
                Arrays.asList(sensitive("pending"), sensitive("pending"), sensitive("effective")));

        PartnerHealthRowDTO row = PartnerHealthCalc.buildRows(
                List.of(metric), partners, Map.of(), quals, plans, sens).get(0);
        // 100 − 2×20 − 2×8 − 2×20 − 2×15 = −26 → clamp 0；valid/done/effective/null 不扣分
        // healthScore = 0.5×70 + 0.5×0 − 0 = 35
        assertEquals(35, row.getHealthScore());
        assertEquals(List.of("2 项资质失效/吊销", "2 项资质临期", "2 项复审逾期", "2 条敏感变更待复核"),
                row.getIssues());
        assertEquals("risk", row.getQuadrant(), "watch 不活跃且 35<70 → risk");
    }

    @Test
    void 治理健康分70边界_不活跃但健康落good() {
        FePartnerEngagementMetric metric = metric(9006L, 1001L, "watch");
        Map<Long, FePartner> partners = Map.of(1001L, partner(1001L, "测试伙伴", "qualified", null));
        Map<Long, List<FePartnerSensitiveChange>> sens = Map.of(1001L,
                List.of(sensitive("pending"), sensitive("pending")));

        PartnerHealthRowDTO row = PartnerHealthCalc.buildRows(
                List.of(metric), partners, Map.of(), Map.of(), Map.of(), sens).get(0);
        // compliance 100−2×15=70；healthScore = 0.5×70 + 0.5×70 = 70（边界取等号）
        assertEquals(70, row.getHealthScore());
        assertEquals("good", row.getQuadrant(), "不活跃但 70≥70 → good");
        assertEquals(List.of("2 条敏感变更待复核"), row.getIssues());
    }

    @Test
    void 风险_黑名单40冻结20_分层风险乘0点3_cap100() {
        FePartnerEngagementMetric metric = metric(9007L, 1001L, "good");

        // 黑名单 40 + 100×0.3=30 → 70；health = 35+50−70 = 15
        Map<Long, FePartner> blacklisted = Map.of(1001L, partner(1001L, "测试伙伴", "blacklisted", null));
        PartnerHealthRowDTO black = PartnerHealthCalc.buildRows(List.of(metric), blacklisted,
                Map.of(1001L, List.of(tier("supplier", 100))), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals(15, black.getHealthScore());
        assertEquals(List.of("已在黑名单"), black.getIssues());
        assertEquals("watch", black.getQuadrant(), "good 活跃但 15<70 → watch");

        // 冻结 20 + 30 → 50；health = 35+50−50 = 35
        Map<Long, FePartner> frozen = Map.of(1001L, partner(1001L, "测试伙伴", "frozen", null));
        PartnerHealthRowDTO freeze = PartnerHealthCalc.buildRows(List.of(metric), frozen,
                Map.of(1001L, List.of(tier("supplier", 100))), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals(35, freeze.getHealthScore());
        assertEquals(List.of("伙伴已冻结"), freeze.getIssues());

        // 黑名单 40 + 300×0.3=90 → 130 cap 100；health = 35+50−100 = −15 → clamp 0
        PartnerHealthRowDTO cap = PartnerHealthCalc.buildRows(List.of(metric), blacklisted,
                Map.of(1001L, List.of(tier("supplier", 300))), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals(0, cap.getHealthScore(), "风险扣分 cap100 后健康分下限 clamp 0");

        // 合格伙伴 + 无分层风险 → 不扣分
        Map<Long, FePartner> qualified = Map.of(1001L, partner(1001L, "测试伙伴", "qualified", null));
        PartnerHealthRowDTO clean = PartnerHealthCalc.buildRows(List.of(metric), qualified,
                Map.of(1001L, List.of(tier("supplier", null))), Map.of(), Map.of(), Map.of()).get(0);
        assertEquals(85, clean.getHealthScore());
        assertTrue(clean.getIssues().isEmpty());
    }

    @Test
    void 空安全_metrics为null与null元素_分组map全null() {
        assertTrue(PartnerHealthCalc.buildRows(null, Map.of(), Map.of(), Map.of(), Map.of(), Map.of()).isEmpty(),
                "metrics null → 空列表");

        FePartnerEngagementMetric metric = metric(9008L, 1001L, "excellent");
        List<PartnerHealthRowDTO> withNull = PartnerHealthCalc.buildRows(
                Arrays.asList(metric, null), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        assertEquals(1, withNull.size(), "null 指标行跳过");

        // 分组 map 全 null → 按孤儿行处理
        PartnerHealthRowDTO orphan = PartnerHealthCalc.buildRows(
                List.of(metric), null, null, null, null, null).get(0);
        assertEquals(50, orphan.getHealthScore());
        assertEquals("—", orphan.getPerfGrade());
        assertEquals("1001", orphan.getPartnerName());

        // partnerId null → 分组查询空安全（HashMap 允许 null key 查询）
        FePartnerEngagementMetric nullPartner = metric(9009L, null, "risk");
        PartnerHealthRowDTO nullKey = PartnerHealthCalc.buildRows(List.of(nullPartner),
                new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>()).get(0);
        assertEquals(50, nullKey.getHealthScore());
        assertEquals("—", nullKey.getPerfGrade());
    }

    // ==================== 构造工具 ====================

    private static FePartnerEngagementMetric metric(Long id, Long partnerId, String level) {
        return new FePartnerEngagementMetric()
                .setId(id)
                .setPartnerId(partnerId)
                .setPeriod("2026-Q3")
                .setLoginDays(20)
                .setProfileCompleteness(new BigDecimal("100"))
                .setTrainingCompletion(new BigDecimal("100"))
                .setAssetDownload(100)
                .setResponseHours(BigDecimal.ZERO)
                .setActiveScore(new BigDecimal("97"))
                .setLevel(level);
    }

    private static FePartner partner(Long id, String shortName, String status, String rolesJson) {
        FePartner p = new FePartner();
        p.setId(id);
        p.setShortName(shortName);
        p.setStatus(status);
        p.setRoles(rolesJson);
        return p;
    }

    private static FePartnerTier tier(String roleType, Integer riskLevel) {
        return new FePartnerTier().setRoleType(roleType).setRiskLevel(riskLevel);
    }

    private static FePartnerQualification qual(String status) {
        FePartnerQualification q = new FePartnerQualification();
        q.setStatus(status);
        return q;
    }

    private static FePartnerReviewPlan plan(String status) {
        FePartnerReviewPlan p = new FePartnerReviewPlan();
        p.setStatus(status);
        return p;
    }

    private static FePartnerSensitiveChange sensitive(String status) {
        FePartnerSensitiveChange c = new FePartnerSensitiveChange();
        c.setStatus(status);
        return c;
    }
}