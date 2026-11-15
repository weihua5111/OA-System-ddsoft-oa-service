package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 寻源域派生口径（契约 02 卷 §2.3，真源 demo/sourcing.ts 的 quoteTotalAmount /
 * quoteSavingAmount / termDays / scoreQuotes）。
 *
 * <p>20261115-chenweihua：比价矩阵与指标卡统一用这里，<b>页面不得自算</b>。
 * 内部用 double 运算与前端 JS Number 口径一致，落库前按 HALF_UP 收敛到约定小数位
 * （金额万元 2 位、评分 1 位）。items/lines 为 text JSON 列，解析失败按空数组兜底。
 */
public final class SourcingCalc {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 综合评分权重：价格 60 / 交期 25 / 商务条款 15（唯一来源，与 demo SCORE_WEIGHT 一致） */
    public static final double WEIGHT_PRICE = 0.6;
    public static final double WEIGHT_LEAD = 0.25;
    public static final double WEIGHT_TERM = 0.15;

    /** 报价有效期天数（与 demo QUOTE_VALID_DAYS 一致） */
    public static final int QUOTE_VALID_DAYS = 30;

    private static final Pattern FIRST_NUM = Pattern.compile("\\d+");

    private SourcingCalc() {
    }

    /** 某条报价的总价（万元，未税）= Σ(报价行单价 × 询价明细需求量) / 10000，保留 2 位 */
    public static BigDecimal quoteTotalAmount(String itemsJson, String linesJson) {
        Map<String, Double> priceByItem = priceByItem(linesJson);
        double sum = 0;
        for (JsonNode item : readArray(itemsJson)) {
            String itemId = item.path("id").asText("");
            Double price = priceByItem.get(itemId);
            if (price != null) {
                sum += price * item.path("qty").asDouble(0);
            }
        }
        return round2(sum / 10000);
    }

    /** 某条报价相对目标价的节约额（万元，正数=节约） */
    public static BigDecimal quoteSavingAmount(String itemsJson, String linesJson) {
        double target = 0;
        for (JsonNode item : readArray(itemsJson)) {
            target += item.path("targetPrice").asDouble(0) * item.path("qty").asDouble(0);
        }
        double total = quoteTotalAmount(itemsJson, linesJson).doubleValue();
        return round2(target / 10000 - total);
    }

    /**
     * 综合评分：价格 60% + 交期 25% + 账期 15%，同 RFQ 内相对最优者为 100 分。
     * 只对非 rejected / expired 的报价评分，结果写回各 quote.score（保留 1 位）。
     */
    public static void scoreQuotes(String itemsJson, List<FePartnerRfqQuote> quotes) {
        List<FePartnerRfqQuote> active = new ArrayList<>();
        for (FePartnerRfqQuote q : quotes) {
            if (!"rejected".equals(q.getStatus()) && !"expired".equals(q.getStatus())) {
                active.add(q);
            }
        }
        if (active.isEmpty()) {
            return;
        }
        double minAmount = Double.MAX_VALUE;
        int minLead = Integer.MAX_VALUE;
        int maxTerm = 0;
        List<Double> amounts = new ArrayList<>();
        for (FePartnerRfqQuote q : active) {
            double amount = quoteTotalAmount(itemsJson, q.getLines()).doubleValue();
            amounts.add(amount);
            minAmount = Math.min(minAmount, amount);
            minLead = Math.min(minLead, q.getLeadDays() == null ? 0 : q.getLeadDays());
            maxTerm = Math.max(maxTerm, termDays(q.getPaymentTerm()));
        }
        for (int i = 0; i < active.size(); i++) {
            FePartnerRfqQuote q = active.get(i);
            double amount = amounts.get(i);
            double priceScore = 100;
            if (minAmount > 0 && amount > 0) {
                priceScore = amount == minAmount ? 100 : (minAmount / amount) * 100;
            }
            int lead = q.getLeadDays() == null ? 0 : q.getLeadDays();
            double leadScore = minLead > 0 ? ((double) minLead / lead) * 100 : 100;
            double termScore = maxTerm > 0 ? ((double) termDays(q.getPaymentTerm()) / maxTerm) * 100 : 100;
            double score = priceScore * WEIGHT_PRICE + leadScore * WEIGHT_LEAD + termScore * WEIGHT_TERM;
            q.setScore(BigDecimal.valueOf(score).setScale(1, RoundingMode.HALF_UP));
        }
    }

    /** 账期天数解析：月结60 / 预付30 / 预付100 / 货到付款（与 demo termDays 一致） */
    public static int termDays(String term) {
        if (term == null) {
            return 0;
        }
        Matcher m = FIRST_NUM.matcher(term);
        int num = m.find() ? Integer.parseInt(m.group()) : 0;
        if (term.contains("预付")) {
            return num;
        }
        if (term.contains("货到")) {
            return 0;
        }
        return num;
    }

    // ==================== 内部工具 ====================

    private static Map<String, Double> priceByItem(String linesJson) {
        Map<String, Double> map = new HashMap<>();
        for (JsonNode line : readArray(linesJson)) {
            map.put(line.path("itemId").asText(""), line.path("price").asDouble(0));
        }
        return map;
    }

    private static List<JsonNode> readArray(String json) {
        List<JsonNode> list = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return list;
        }
        try {
            JsonNode node = JSON.readTree(json);
            if (node != null && node.isArray()) {
                node.forEach(list::add);
            }
        } catch (Exception e) {
            // 非法 JSON 按空数组兜底，不让派生口径抛 500
        }
        return list;
    }

    private static BigDecimal round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}