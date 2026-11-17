package org.flowengine.partner.application.support;

import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.entity.FePartnerTier;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 统一激励计提引擎（契约 04 卷 §4.2，逐行复刻 demo incentive.ts simulateAccrual）。
 * 20261116-chenweihua：卖方口径统一在此，服务与页面不得各自实现计算逻辑（避免返利重复计提）。
 * 四分支：achievement 达成率（未达门槛不计提）/ tier 阶梯（门槛以上主比例 + 分层加成全基数）/
 * qty 按数量（门槛以上件数 × 单件计提额，基数记件数）/ amount 按金额（达门槛后全基数 × 比例）。
 *
 * <p>纯函数、无状态、不落库；分层数据经治理域 tier 端口只读引用（Kraljic 分层），
 * 激励域不另存一份口径。金额万元 scale4，hitNote 内展示 scale2，与 demo toFixed 同口径。</p>
 */
public final class IncentiveCalc {

    /** 计提明细行（partnerId + 基数 + 计提额 + 命中说明） */
    public record Line(Long partnerId, BigDecimal baseAmount, BigDecimal accrualAmount, String hitNote) {
    }

    private IncentiveCalc() {
    }

    /**
     * 政策适用伙伴范围解析：空 / all → null（全量）；其余为分层码逗号分隔（如 T1,T2），
     * 按治理域分层表取命中伙伴 id 集合（可能为空集 = 无伙伴命中）。
     */
    public static Set<Long> scopePartnerIds(String partnerScope, List<FePartnerTier> tiers) {
        if (StringUtils.isBlank(partnerScope) || "all".equals(partnerScope.trim())) {
            return null;
        }
        Set<String> tierCodes = new LinkedHashSet<>();
        for (String code : partnerScope.split(",")) {
            if (StringUtils.isNotBlank(code)) {
                tierCodes.add(code.trim());
            }
        }
        if (tierCodes.isEmpty()) {
            return null;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (FePartnerTier tier : tiers) {
            if (tier.getTierCode() != null && tierCodes.contains(tier.getTierCode()) && tier.getPartnerId() != null) {
                ids.add(tier.getPartnerId());
            }
        }
        return ids;
    }

    /**
     * 单次计提试算：同一批交易按政策命中，产出计提明细（绝不落库）。
     *
     * @param policy 政策（baseType/period/calcType/threshold/rate/tierBonusRate/bonusTierScope）
     * @param txns   公司全量交易流水（引擎内按 txnType==baseType && period 过滤）
     * @param tiers  治理域全量分层（范围解析用）
     */
    public static List<Line> simulate(FePartnerIncentivePolicy policy,
                                      List<FePartnerIncentiveTxn> txns,
                                      List<FePartnerTier> tiers) {
        BigDecimal threshold = nz(policy.getThreshold());
        BigDecimal rate = nz(policy.getRate());
        BigDecimal tierBonusRate = nz(policy.getTierBonusRate());
        Set<Long> scopeIds = scopePartnerIds(policy.getPartnerScope(), tiers);
        Set<Long> bonusIds = scopePartnerIds(policy.getBonusTierScope(), tiers);

        // 按伙伴分组（保持首次出现顺序，与 demo Map 迭代序一致）
        Map<Long, Agg> grouped = new LinkedHashMap<>();
        for (FePartnerIncentiveTxn t : txns) {
            if (!java.util.Objects.equals(t.getTxnType(), policy.getBaseType())
                    || !java.util.Objects.equals(t.getPeriod(), policy.getPeriod())) {
                continue;
            }
            if (scopeIds != null && !scopeIds.contains(t.getPartnerId())) {
                continue;
            }
            Agg cur = grouped.computeIfAbsent(t.getPartnerId(), k -> new Agg());
            cur.base = cur.base.add(nz(t.getAmount()));
            cur.count += 1;
            cur.qty += t.getQty() == null ? 0 : t.getQty();
            cur.docs.add(t.getSourceDoc() == null ? "" : t.getSourceDoc());
        }

        List<Line> result = new ArrayList<>();
        for (Map.Entry<Long, Agg> entry : grouped.entrySet()) {
            Long partnerId = entry.getKey();
            Agg v = entry.getValue();
            String docText = v.count + " 笔交易 " + String.join("、", v.docs.subList(0, Math.min(2, v.docs.size())));
            String calcType = policy.getCalcType();

            // 达成率口径：未达门槛不计提
            if ("achievement".equals(calcType)) {
                BigDecimal effectiveRate = v.base.compareTo(threshold) >= 0 ? rate : BigDecimal.ZERO;
                if (effectiveRate.signum() <= 0) {
                    continue;
                }
                BigDecimal accrual = v.base.multiply(effectiveRate).setScale(4, RoundingMode.HALF_UP);
                result.add(new Line(partnerId, v.base, accrual,
                        "达成率口径：基数 " + fmt2(v.base) + " 万，门槛 " + plain(threshold)
                                + " 万，计提比例 " + pct(effectiveRate) + "%"));
                continue;
            }
            // 阶梯口径：门槛以上部分按主比例计提 + 分层加成按全基数计提
            if ("tier".equals(calcType)) {
                if (v.base.compareTo(threshold) < 0) {
                    continue;
                }
                BigDecimal over = v.base.subtract(threshold);
                BigDecimal bonusRate = bonusIds != null && bonusIds.contains(partnerId) ? tierBonusRate : BigDecimal.ZERO;
                BigDecimal main = over.multiply(rate);
                BigDecimal bonus = v.base.multiply(bonusRate);
                BigDecimal accrual = main.add(bonus).setScale(4, RoundingMode.HALF_UP);
                if (accrual.signum() <= 0) {
                    continue;
                }
                String bonusText = bonus.signum() > 0
                        ? " + 全基数 " + fmt2(v.base) + " 万 × " + pct(bonusRate) + "% 分层加成"
                        : "";
                result.add(new Line(partnerId, v.base, accrual,
                        policy.getName() + "：门槛以上 " + fmt2(over) + " 万 × " + pct(rate) + "%"
                                + bonusText + "（" + docText + "）"));
                continue;
            }
            // 按数量口径：门槛以上数量 × 单件计提额（基数记件数）
            if ("qty".equals(calcType)) {
                BigDecimal qty = BigDecimal.valueOf(v.qty);
                if (qty.compareTo(threshold) < 0) {
                    continue;
                }
                BigDecimal over = qty.subtract(threshold);
                BigDecimal accrual = over.multiply(rate).setScale(4, RoundingMode.HALF_UP);
                if (accrual.signum() <= 0) {
                    continue;
                }
                result.add(new Line(partnerId, qty, accrual,
                        policy.getName() + "：门槛以上 " + plain(over) + " 件 × " + plain(rate)
                                + " 万/件（" + docText + "）"));
                continue;
            }
            // 按金额口径：达门槛后按基数计提
            if (v.base.compareTo(threshold) < 0) {
                continue;
            }
            BigDecimal accrual = v.base.multiply(rate).setScale(4, RoundingMode.HALF_UP);
            if (accrual.signum() <= 0) {
                continue;
            }
            result.add(new Line(partnerId, v.base, accrual,
                    policy.getName() + "：基数 " + fmt2(v.base) + " 万 × " + pct(rate) + "%（" + docText + "）"));
        }
        return result;
    }

    /** toFixed(2) 展示口径 */
    public static String fmt2(BigDecimal value) {
        return nz(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** 比率 ×100 后 toFixed(2) 展示口径 */
    public static String pct(BigDecimal rate) {
        return nz(rate).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** JS 原始 number 展示口径（去尾零，如 100.0000 → 100） */
    public static String plain(BigDecimal value) {
        BigDecimal v = nz(value);
        return v.signum() == 0 ? "0" : v.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 伙伴分组累计器 */
    private static final class Agg {
        private BigDecimal base = BigDecimal.ZERO;
        private int count;
        private int qty;
        private final List<String> docs = new ArrayList<>();
    }
}