package org.flowengine.partner.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.dto.PartnerAnalyticsDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationGroupDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationItemDTO;
import org.flowengine.partner.application.dto.PartnerPeerBenchmarkDTO;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContribution;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 伙伴 360 分析纯计算（契约 05 卷 §5.10 analytics，真源 demo/analytics.ts 逐字复刻）。
 * 20261116-chenweihua：纯函数、无状态、不依赖 Spring/仓储；跨域数据由应用服务批量装好后传入（禁止 N+1），
 * 单测可直接构造入参覆盖公式与阈值边界。
 *
 * <p>公式真源（demo 逐字）：
 * RFM 三轴归一（normalize 最大值=1，max 至少 1）；recency 原始分 = 90 − min(90, lastOrderDays)；
 * rfmSegmentOf 高≥0.7 低≤0.3：champion(三高) / at_risk(高R低M) / dormant(低R低F) / loyal(高M高F) / potential；
 * strength = round(min(100,贡献/50)×0.34 + min(100,频次×2.2)×0.26 + 绩效×0.22 + 互动×0.18)，
 * 无记分卡绩效按 70、无互动按 60；strengthLevel ≥80 strong / ≥60 medium / else weak；
 * risk = 主档风险分 → 冻结/黑名单 max80 → 财务 risk max75 / warn max55（附 issues）→ 逾期复审 max60，cap100，
 * KYB 核验 P3 暂缓本期不计（§5.13）；无异常项填「无异常项」；
 * 集中度 share = 伙伴贡献/角色总额，level &gt;0.4 critical / &gt;0.3 alert / else normal；
 * peer 同角色（含自身）≥2 才对标，中位数偶数取中间两数平均四舍五入，ratio 阈值 ≥1.3/≥1.1/≤0.7/≤0.9。
 *
 * <p><b>concentrationRisk 裁决（§5.13）</b>：demo analyticsList 第 319 行硬编码 false 为 stub，
 * 附录 A.100.24 明确字段语义「是否为该角色下的集中度风险来源」且 §5.10「集中度等级由后端判定返回」，
 * 故按 concentrationGroups 同套阈值实算——任一角色占比 &gt;0.3（level≠normal）即 true。
 *
 * <p>比率输出 BigDecimal（0–1，scale 6）；strength/risk 0–100 Integer；金额万元 BigDecimal。
 */
@Slf4j
public final class PartnerAnalyticsCalc {

    /** RFM 三轴「高」界（demo RFM_HIGH_THRESHOLD） */
    public static final BigDecimal RFM_HIGH_THRESHOLD = new BigDecimal("0.7");
    /** RFM 三轴「低」界（demo RFM_LOW_THRESHOLD） */
    public static final BigDecimal RFM_LOW_THRESHOLD = new BigDecimal("0.3");
    /** 集中度预警线（demo CONCENTRATION_ALERT） */
    public static final BigDecimal CONCENTRATION_ALERT = new BigDecimal("0.3");
    /** 集中度严重线（demo CONCENTRATION_CRITICAL） */
    public static final BigDecimal CONCENTRATION_CRITICAL = new BigDecimal("0.4");
    /** 关系强度高档线（demo STRENGTH_HIGH） */
    public static final int STRENGTH_HIGH = 80;
    /** 关系强度中档线（demo STRENGTH_MEDIUM） */
    public static final int STRENGTH_MEDIUM = 60;

    private static final int RATIO_SCALE = 6;
    /** 无记分卡时绩效占位（demo strengthScoreOf perf 70） */
    private static final BigDecimal PERF_DEFAULT = new BigDecimal("70");
    /** 无互动记录时互动占位（demo strengthScoreOf engageScore 60） */
    private static final BigDecimal ENGAGE_DEFAULT = new BigDecimal("60");
    /** roles JSON 文本解析器（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();
    /** 角色中文名（demo roleLabelOf 逐字） */
    private static final Map<String, String> ROLE_LABELS = Map.of(
            "supplier", "供应商", "dealer", "经销商", "agent", "代理商", "isv", "ISV",
            "service", "服务商", "outsourcer", "外包商", "strategic", "战略伙伴");

    private PartnerAnalyticsCalc() {
    }

    /** 解析主档 roles JSON → 角色 type 列表（demo rolesOf 逐字；空/非法按空角色处理） */
    public static List<String> readRoles(String rolesJson) {
        if (StringUtils.isBlank(rolesJson)) {
            return List.of();
        }
        try {
            PartnerRoleItem[] items = JSON.readValue(rolesJson, PartnerRoleItem[].class);
            if (items == null) {
                return List.of();
            }
            List<String> types = new ArrayList<>();
            for (PartnerRoleItem item : items) {
                if (item != null && StringUtils.isNotBlank(item.getType())) {
                    types.add(item.getType());
                }
            }
            return types;
        } catch (Exception e) {
            log.warn("[伙伴·分析] 主档 roles JSON 解析失败，按空角色处理: {}", e.getMessage());
            return List.of();
        }
    }

    /** 归一化：一组数映射到 0–1（最大值=1，max 至少 1；demo normalize 逐字） */
    public static List<BigDecimal> normalize(List<BigDecimal> values) {
        BigDecimal max = BigDecimal.ONE;
        for (BigDecimal v : values) {
            if (v != null && v.compareTo(max) > 0) {
                max = v;
            }
        }
        List<BigDecimal> out = new ArrayList<>(values.size());
        for (BigDecimal v : values) {
            out.add(zeroIfNull(v).divide(max, RATIO_SCALE, RoundingMode.HALF_UP));
        }
        return out;
    }

    /** RFM 分层（demo rfmSegmentOf 逐字，判定序 champion→at_risk→dormant→loyal→potential） */
    public static String rfmSegmentOf(BigDecimal r, BigDecimal f, BigDecimal m) {
        boolean highR = r.compareTo(RFM_HIGH_THRESHOLD) >= 0;
        boolean highF = f.compareTo(RFM_HIGH_THRESHOLD) >= 0;
        boolean highM = m.compareTo(RFM_HIGH_THRESHOLD) >= 0;
        boolean lowR = r.compareTo(RFM_LOW_THRESHOLD) <= 0;
        boolean lowF = f.compareTo(RFM_LOW_THRESHOLD) <= 0;
        boolean lowM = m.compareTo(RFM_LOW_THRESHOLD) <= 0;
        if (highR && highF && highM) {
            return "champion";
        }
        if (highR && lowM) {
            return "at_risk";
        }
        if (lowR && lowF) {
            return "dormant";
        }
        if (highM && highF) {
            return "loyal";
        }
        return "potential";
    }

    /** 关系强度分 0–100（demo strengthScoreOf 逐字：贡献/频次/绩效/互动四因子加权） */
    public static int strengthScoreOf(BigDecimal contribution, int orders, BigDecimal perfTotal, BigDecimal engageScore) {
        double perf = (perfTotal == null ? PERF_DEFAULT : perfTotal).doubleValue();
        double engage = (engageScore == null ? ENGAGE_DEFAULT : engageScore).doubleValue();
        double amountPart = Math.min(100, zeroIfNull(contribution).doubleValue() / 50);
        double orderPart = Math.min(100, orders * 2.2);
        return (int) Math.round(amountPart * 0.34 + orderPart * 0.26 + perf * 0.22 + engage * 0.18);
    }

    /** 关系强度分档（demo strengthLevelOf 逐字） */
    public static String strengthLevelOf(int score) {
        if (score >= STRENGTH_HIGH) {
            return "strong";
        }
        if (score >= STRENGTH_MEDIUM) {
            return "medium";
        }
        return "weak";
    }

    /**
     * 风险分 + 风险要点（demo riskScoreOf 逐字，KYB 分支 P3 暂缓跳过）。
     * 主档风险分起底，冻结/黑名单 max80，财务 risk max75 / warn max55（附财务 issues），逾期复审 max60，cap100。
     */
    public static RiskResult riskScoreOf(FePartner master, FePartnerFinance fin, int overdueCount) {
        List<String> items = new ArrayList<>();
        int score = master != null && master.getRiskScore() != null ? master.getRiskScore() : 0;
        if (master != null) {
            String status = master.getStatus();
            if (PartnerStatusEnum.FROZEN.getCode().equals(status)) {
                score = Math.max(score, 80);
                items.add("主档状态为 已冻结");
            } else if (PartnerStatusEnum.BLACKLISTED.getCode().equals(status)) {
                score = Math.max(score, 80);
                items.add("主档状态为 黑名单");
            }
        }
        if (fin != null) {
            if ("risk".equals(fin.getLevel())) {
                score = Math.max(score, 75);
                if (fin.getIssues() != null) {
                    items.addAll(fin.getIssues());
                }
            } else if ("warn".equals(fin.getLevel())) {
                score = Math.max(score, 55);
                if (fin.getIssues() != null) {
                    items.addAll(fin.getIssues());
                }
            }
        }
        if (overdueCount > 0) {
            score = Math.max(score, 60);
            items.add("存在 " + overdueCount + " 项逾期复审");
        }
        if (items.isEmpty()) {
            items.add("无异常项");
        }
        return new RiskResult(Math.min(100, score), items);
    }

    /** 集中度等级（demo concentrationLevelOf 逐字，严格大于：&gt;0.4 critical / &gt;0.3 alert / else normal） */
    public static String concentrationLevelOf(BigDecimal share) {
        if (share.compareTo(CONCENTRATION_CRITICAL) > 0) {
            return "critical";
        }
        if (share.compareTo(CONCENTRATION_ALERT) > 0) {
            return "alert";
        }
        return "normal";
    }

    /** 角色中文名（demo roleLabelOf 逐字，未知角色原样返回） */
    public static String roleLabelOf(String role) {
        return ROLE_LABELS.getOrDefault(role, role);
    }

    /**
     * 合成 360 分析列表（demo analyticsList 逐字），按 contribution 降序。
     * concentrationRisk 先置 false，由服务层算出集中度分组后回填（见 {@link #concentrationRiskIds}）。
     *
     * @param contributions     贡献快照（行键，全体伙伴）
     * @param masterMap         主档按 id 分组（取简称/角色/风险分/状态）
     * @param scorecardTotalMap 记分卡加权总分按 partnerId（无则 null → 绩效占位 70、performanceScore null）
     * @param engagementMap     互动 activeScore 按 partnerId（无则 null → 互动占位 60）
     * @param financeMap        财务快照按 partnerId（已 fillHealth；无则 financeLevel unknown）
     * @param overdueCountMap   逾期复审数按 partnerId
     */
    public static List<PartnerAnalyticsDTO> buildList(List<FePartnerContribution> contributions,
                                                      Map<Long, FePartner> masterMap,
                                                      Map<Long, BigDecimal> scorecardTotalMap,
                                                      Map<Long, BigDecimal> engagementMap,
                                                      Map<Long, FePartnerFinance> financeMap,
                                                      Map<Long, Integer> overdueCountMap) {
        List<PartnerAnalyticsDTO> rows = new ArrayList<>();
        if (contributions == null || contributions.isEmpty()) {
            return rows;
        }
        List<BigDecimal> amounts = new ArrayList<>();
        List<BigDecimal> ordersList = new ArrayList<>();
        List<BigDecimal> daysRaw = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (FePartnerContribution c : contributions) {
            BigDecimal amount = zeroIfNull(c.getAmount());
            amounts.add(amount);
            ordersList.add(BigDecimal.valueOf(c.getOrders() == null ? 0 : c.getOrders()));
            int days = c.getLastOrderDays() == null ? 0 : c.getLastOrderDays();
            daysRaw.add(BigDecimal.valueOf(90 - Math.min(90, days)));
            totalAmount = totalAmount.add(amount);
        }
        List<BigDecimal> amountN = normalize(amounts);
        List<BigDecimal> orderN = normalize(ordersList);
        List<BigDecimal> daysN = normalize(daysRaw);

        for (int i = 0; i < contributions.size(); i++) {
            FePartnerContribution c = contributions.get(i);
            Long partnerId = c.getPartnerId();
            BigDecimal amount = amounts.get(i);
            int orders = c.getOrders() == null ? 0 : c.getOrders();
            BigDecimal recency = daysN.get(i);
            BigDecimal frequency = orderN.get(i);
            BigDecimal monetary = amountN.get(i);
            FePartner master = masterMap == null ? null : masterMap.get(partnerId);
            BigDecimal perfTotal = scorecardTotalMap == null ? null : scorecardTotalMap.get(partnerId);
            BigDecimal engage = engagementMap == null ? null : engagementMap.get(partnerId);
            FePartnerFinance fin = financeMap == null ? null : financeMap.get(partnerId);
            int overdue = overdueCountMap == null ? 0 : overdueCountMap.getOrDefault(partnerId, 0);
            int strength = strengthScoreOf(amount, orders, perfTotal, engage);
            RiskResult risk = riskScoreOf(master, fin, overdue);
            BigDecimal grossProfit = zeroIfNull(c.getGrossProfit());

            rows.add(new PartnerAnalyticsDTO()
                    .setPartnerId(partnerId)
                    .setPartnerName(master != null && master.getShortName() != null
                            ? master.getShortName() : String.valueOf(partnerId))
                    .setRecency(recency)
                    .setFrequency(frequency)
                    .setMonetary(monetary)
                    .setSegment(rfmSegmentOf(recency, frequency, monetary))
                    .setContribution(amount)
                    .setContributionShare(totalAmount.signum() != 0
                            ? amount.divide(totalAmount, RATIO_SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                    .setGrossProfit(grossProfit)
                    .setGrossMargin(amount.signum() != 0
                            ? grossProfit.divide(amount, RATIO_SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                    .setStrength(strength)
                    .setStrengthLevel(strengthLevelOf(strength))
                    .setRisk(risk.score())
                    .setRiskItems(risk.items())
                    .setPerformanceScore(perfTotal)
                    .setFinanceLevel(fin != null ? fin.getLevel() : "unknown")
                    .setConcentrationRisk(false));
        }
        rows.sort(Comparator.comparing(PartnerAnalyticsDTO::getContribution, Comparator.reverseOrder()));
        return rows;
    }

    /**
     * 客户集中度分组（demo concentrationGroups 逐字）：按角色口径统计单一伙伴采购额占比。
     * 一个伙伴多角色计入每个角色组；items 按 share 降序，groups 按 topShare 降序；level 取最高集中伙伴等级。
     */
    public static List<PartnerConcentrationGroupDTO> concentrationGroups(List<PartnerAnalyticsDTO> list,
                                                                         Map<Long, List<String>> rolesMap) {
        List<PartnerConcentrationGroupDTO> groups = new ArrayList<>();
        if (list == null || list.isEmpty()) {
            return groups;
        }
        Map<String, List<PartnerAnalyticsDTO>> roleMap = new LinkedHashMap<>();
        for (PartnerAnalyticsDTO dto : list) {
            List<String> roles = rolesMap == null ? List.of() : rolesMap.getOrDefault(dto.getPartnerId(), List.of());
            for (String role : roles) {
                roleMap.computeIfAbsent(role, k -> new ArrayList<>()).add(dto);
            }
        }
        for (Map.Entry<String, List<PartnerAnalyticsDTO>> entry : roleMap.entrySet()) {
            String role = entry.getKey();
            List<PartnerAnalyticsDTO> items = entry.getValue();
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (PartnerAnalyticsDTO dto : items) {
                totalAmount = totalAmount.add(zeroIfNull(dto.getContribution()));
            }
            List<PartnerConcentrationItemDTO> detail = new ArrayList<>();
            for (PartnerAnalyticsDTO dto : items) {
                BigDecimal contribution = zeroIfNull(dto.getContribution());
                BigDecimal share = totalAmount.signum() != 0
                        ? contribution.divide(totalAmount, RATIO_SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                detail.add(new PartnerConcentrationItemDTO()
                        .setPartnerId(dto.getPartnerId())
                        .setPartnerName(dto.getPartnerName())
                        .setAmount(contribution)
                        .setShare(share)
                        .setLevel(concentrationLevelOf(share)));
            }
            detail.sort(Comparator.comparing(PartnerConcentrationItemDTO::getShare, Comparator.reverseOrder()));
            PartnerConcentrationItemDTO top = detail.isEmpty() ? null : detail.get(0);
            BigDecimal topShare = top == null ? BigDecimal.ZERO : top.getShare();
            groups.add(new PartnerConcentrationGroupDTO()
                    .setRole(role)
                    .setRoleLabel(roleLabelOf(role))
                    .setPartnerCount(items.size())
                    .setTotalAmount(totalAmount)
                    .setItems(detail)
                    .setTopPartnerId(top == null ? null : top.getPartnerId())
                    .setTopShare(topShare)
                    .setLevel(concentrationLevelOf(topShare)));
        }
        groups.sort(Comparator.comparing(PartnerConcentrationGroupDTO::getTopShare, Comparator.reverseOrder()));
        return groups;
    }

    /**
     * 集中度风险来源伙伴集合（§5.13 裁决：任一角色占比 &gt;0.3 即 true）。
     * 从集中度分组明细取 level≠normal 的伙伴 id，供 buildList 后回填 concentrationRisk。
     */
    public static Set<Long> concentrationRiskIds(List<PartnerConcentrationGroupDTO> groups) {
        Set<Long> ids = new HashSet<>();
        if (groups == null) {
            return ids;
        }
        for (PartnerConcentrationGroupDTO group : groups) {
            if (group.getItems() == null) {
                continue;
            }
            for (PartnerConcentrationItemDTO item : group.getItems()) {
                if (!"normal".equals(item.getLevel())) {
                    ids.add(item.getPartnerId());
                }
            }
        }
        return ids;
    }

    /**
     * 同类伙伴对标（demo peerBenchmarkOf 逐字）：同角色（含自身）≥2 才对标，否则 null。
     * 中位数偶数取中间两数平均四舍五入；ratio=本伙伴贡献/中位数（中位数 0 按 1），保留 2 位小数。
     */
    public static PartnerPeerBenchmarkDTO peerBenchmarkOf(Long partnerId, List<PartnerAnalyticsDTO> list,
                                                          Map<Long, List<String>> rolesMap) {
        if (partnerId == null || list == null || list.isEmpty()) {
            return null;
        }
        List<String> roles = rolesMap == null ? List.of() : rolesMap.getOrDefault(partnerId, List.of());
        if (roles.isEmpty()) {
            return null;
        }
        List<PartnerAnalyticsDTO> peers = new ArrayList<>();
        for (PartnerAnalyticsDTO dto : list) {
            List<String> peerRoles = rolesMap == null ? List.of() : rolesMap.getOrDefault(dto.getPartnerId(), List.of());
            for (String r : roles) {
                if (peerRoles.contains(r)) {
                    peers.add(dto);
                    break;
                }
            }
        }
        if (peers.size() < 2) {
            return null;
        }
        PartnerAnalyticsDTO self = null;
        for (PartnerAnalyticsDTO dto : list) {
            if (partnerId.equals(dto.getPartnerId())) {
                self = dto;
                break;
            }
        }
        if (self == null) {
            return null;
        }
        List<BigDecimal> contributions = new ArrayList<>();
        List<Integer> strengths = new ArrayList<>();
        List<Integer> risks = new ArrayList<>();
        for (PartnerAnalyticsDTO p : peers) {
            contributions.add(zeroIfNull(p.getContribution()));
            strengths.add(p.getStrength() == null ? 0 : p.getStrength());
            risks.add(p.getRisk() == null ? 0 : p.getRisk());
        }
        BigDecimal medianContribution = medianContribution(contributions);
        int medianStrength = medianInt(strengths);
        int medianRisk = medianInt(risks);
        BigDecimal ratio = medianContribution.signum() != 0
                ? zeroIfNull(self.getContribution()).divide(medianContribution, RATIO_SCALE, RoundingMode.HALF_UP)
                : BigDecimal.ONE;
        return new PartnerPeerBenchmarkDTO()
                .setPartnerId(partnerId)
                .setPeerCount(peers.size())
                .setMedianContribution(medianContribution)
                .setMedianStrength(medianStrength)
                .setMedianRisk(medianRisk)
                .setContributionRatio(ratio.setScale(2, RoundingMode.HALF_UP))
                .setVerdict(peerVerdict(ratio));
    }

    /** 贡献额中位数（demo median 逐字：奇数取中位，偶数取中间两数平均四舍五入到整数） */
    public static BigDecimal medianContribution(List<BigDecimal> values) {
        if (values == null || values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        List<BigDecimal> sorted = new ArrayList<>(values);
        sorted.sort(Comparator.naturalOrder());
        int n = sorted.size();
        int mid = n / 2;
        if (n % 2 == 1) {
            return sorted.get(mid);
        }
        return sorted.get(mid - 1).add(sorted.get(mid)).divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP);
    }

    /** 整数中位数（demo median 逐字：奇数取中位，偶数取中间两数平均 Math.round） */
    public static int medianInt(List<Integer> values) {
        if (values == null || values.isEmpty()) {
            return 0;
        }
        List<Integer> sorted = new ArrayList<>(values);
        sorted.sort(Comparator.naturalOrder());
        int n = sorted.size();
        int mid = n / 2;
        if (n % 2 == 1) {
            return sorted.get(mid);
        }
        return (int) Math.round((sorted.get(mid - 1) + sorted.get(mid)) / 2.0);
    }

    /** 对标评价（demo peerBenchmarkOf verdict 逐字，判定序 ≥1.3→≥1.1→≤0.7→≤0.9→持平） */
    public static String peerVerdict(BigDecimal ratio) {
        if (ratio.compareTo(new BigDecimal("1.3")) >= 0) {
            return "显著优于同类";
        }
        if (ratio.compareTo(new BigDecimal("1.1")) >= 0) {
            return "略优于同类";
        }
        if (ratio.compareTo(new BigDecimal("0.7")) <= 0) {
            return "明显低于同类";
        }
        if (ratio.compareTo(new BigDecimal("0.9")) <= 0) {
            return "略低于同类";
        }
        return "与同类持平";
    }

    /** 风险子结果（分数 + 要点） */
    public record RiskResult(int score, List<String> items) {
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}