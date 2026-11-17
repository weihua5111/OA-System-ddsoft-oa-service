package org.flowengine.partner.procurement.application.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 采购域计算支撑（契约 06 卷 §6.3 阈值 + §6.5.2 动作计算口径，真源 demo/procurement.ts）。
 * 20261117-chenweihua：金额万元 2 位、比率 0–1 保留 4 位、偏离 3 位；保证金上限基数为估算价（非预算）。
 * 阈值为契约硬口径常量；评分权重按评标办法装配（comprehensive/evaluated_lowest/lowest_price）。
 */
public final class ProcurementCalc {

    /** 保证金上限占估算价比例（2%） */
    public static final BigDecimal DEPOSIT_CAP_RATIO = new BigDecimal("0.02");
    /** 履约保证金比例（预留，10%） */
    public static final BigDecimal PERFORMANCE_BOND_RATIO = new BigDecimal("0.1");
    /** 法定公示期下限（日） */
    public static final int PUBLICITY_MIN_DAYS = 3;
    /** 评标委员会最少人数（单数） */
    public static final int COMMITTEE_MIN_SIZE = 5;
    /** 保证金退还利息率（金额 × 0.0005） */
    public static final BigDecimal DEPOSIT_INTEREST_RATE = new BigDecimal("0.0005");
    /** 打分偏离提示阈值（>0.08 notice） */
    public static final BigDecimal DEVIATION_NOTICE = new BigDecimal("0.08");
    /** 打分偏离预警阈值（>0.15 warn） */
    public static final BigDecimal DEVIATION_WARN = new BigDecimal("0.15");
    /** 专家抽取缺省随机种子（可复现） */
    public static final int DEFAULT_DRAW_SEED = 20261115;
    /** 保证金上限比较容差 */
    public static final BigDecimal CAP_TOLERANCE = new BigDecimal("0.0001");

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private ProcurementCalc() {
    }

    public static BigDecimal round2(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal round3(BigDecimal value) {
        return value == null ? ZERO : value.setScale(3, RoundingMode.HALF_UP);
    }

    public static BigDecimal round4(BigDecimal value) {
        return value == null ? ZERO : value.setScale(4, RoundingMode.HALF_UP);
    }

    /** 保证金上限原始值（估算价 × 2%，未舍入，用于 amount > cap + 容差 比较） */
    public static BigDecimal depositCapRaw(BigDecimal estimate) {
        return estimate == null ? ZERO : estimate.multiply(DEPOSIT_CAP_RATIO);
    }

    /** 保证金上限展示值（2 位，用于拦截文案） */
    public static BigDecimal depositCapDisplay(BigDecimal estimate) {
        return round2(depositCapRaw(estimate));
    }

    /** 保证金占估算价比例（0–1，4 位；估算价为 0 → 0） */
    public static BigDecimal capRatio(BigDecimal amount, BigDecimal estimate) {
        if (amount == null || estimate == null || estimate.signum() == 0) {
            return ZERO;
        }
        return amount.divide(estimate, 4, RoundingMode.HALF_UP);
    }

    /** 退还利息（金额 × 0.0005，4 位） */
    public static BigDecimal interest(BigDecimal amount) {
        return amount == null ? ZERO : round4(amount.multiply(DEPOSIT_INTEREST_RATE));
    }

    /** 评分总分 = 加权和（2 位）；权重缺失按 0 */
    public static BigDecimal scoreTotal(BigDecimal price, BigDecimal tech, BigDecimal commercial,
                                        BigDecimal delivery, Map<String, BigDecimal> weights) {
        BigDecimal total = nz(price).multiply(weightOf(weights, "price"))
                .add(nz(tech).multiply(weightOf(weights, "tech")))
                .add(nz(commercial).multiply(weightOf(weights, "commercial")))
                .add(nz(delivery).multiply(weightOf(weights, "delivery")));
        return round2(total);
    }

    /** 打分偏离原始值 = |个人总分 − 场均| ÷ 场均（6 位精度，用于阈值判定；场均为 0 → 0） */
    public static BigDecimal deviationRaw(BigDecimal total, BigDecimal avg) {
        if (total == null || avg == null || avg.signum() == 0) {
            return ZERO;
        }
        return total.subtract(avg).abs().divide(avg, 6, RoundingMode.HALF_UP);
    }

    /** 偏离等级：>0.15 warn、>0.08 notice、否则 null（用未舍入原始值判定） */
    public static String deviationLevel(BigDecimal rawDeviation) {
        if (rawDeviation == null) {
            return null;
        }
        if (rawDeviation.compareTo(DEVIATION_WARN) > 0) {
            return "warn";
        }
        if (rawDeviation.compareTo(DEVIATION_NOTICE) > 0) {
            return "notice";
        }
        return null;
    }

    /** 预算区间提示（按标段预算四档，对外不暴露精确值） */
    public static String budgetHint(BigDecimal budget) {
        if (budget == null) {
            return "100 万元以下";
        }
        if (budget.compareTo(new BigDecimal("1000")) >= 0) {
            return "1000 万元以上";
        }
        if (budget.compareTo(new BigDecimal("300")) >= 0) {
            return "300–1000 万元";
        }
        if (budget.compareTo(new BigDecimal("100")) >= 0) {
            return "100–300 万元";
        }
        return "100 万元以下";
    }

    /** 评标办法 → 评分权重（price/tech/commercial/delivery，合计 1） */
    public static Map<String, BigDecimal> weightsOf(String evalMethod) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        if ("comprehensive".equals(evalMethod)) {
            map.put("price", new BigDecimal("0.4"));
            map.put("tech", new BigDecimal("0.35"));
            map.put("commercial", new BigDecimal("0.15"));
            map.put("delivery", new BigDecimal("0.1"));
        } else if ("evaluated_lowest".equals(evalMethod)) {
            map.put("price", new BigDecimal("0.6"));
            map.put("tech", new BigDecimal("0.2"));
            map.put("commercial", new BigDecimal("0.1"));
            map.put("delivery", new BigDecimal("0.1"));
        } else {
            map.put("price", BigDecimal.ONE);
            map.put("tech", ZERO);
            map.put("commercial", ZERO);
            map.put("delivery", ZERO);
        }
        return map;
    }

    public static BigDecimal weightOf(Map<String, BigDecimal> weights, String key) {
        if (weights == null) {
            return ZERO;
        }
        BigDecimal value = weights.get(key);
        return value == null ? ZERO : value;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? ZERO : value;
    }
}