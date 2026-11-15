package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.enums.PartnerAsnStatusEnum;
import org.flowengine.partner.domain.enums.PartnerOrderStatusEnum;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 履约域派生口径（契约 02 卷 §2.3，真源 demo/fulfillment.ts 的 toAmount / orderTotalQty /
 * orderReceivedQty / orderProgress / orderDelayDays / isDelayedOrder / otifRate /
 * qualityPassRate / avgDeliveryDays / milestoneDelayDays）。
 *
 * <p>20261115-chenweihua：进度、逾期、OTIF、一次合格率、平均交付周期等判定口径
 * <b>只允许出现在这里，页面与服务不得自算</b>。内部用 double 运算与前端 JS Number 口径一致，
 * 落库前按 HALF_UP 收敛到约定小数位（金额万元 4 位、比率 0–1 保留 4 位）。
 * items 为 text JSON 列，解析失败按空数组兜底。日期差用 LocalDate（yyyy-MM-dd 无时分，
 * 与 demo 的 Math.round(ms/86400000) 等价）；today 由调用方注入便于单测。
 */
public final class FulfillmentCalc {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 在执行订单（未完成、未取消）的状态集合，与 demo ACTIVE_ORDER_STATUS 一致 */
    public static final List<String> ACTIVE_ORDER_STATUS = List.of(
        PartnerOrderStatusEnum.CONFIRMED.getCode(),
        PartnerOrderStatusEnum.PRODUCING.getCode(),
        PartnerOrderStatusEnum.SHIPPED.getCode(),
        PartnerOrderStatusEnum.PARTIAL_RECEIVED.getCode());

    /** 已完成交付判定（OTIF 分母）的状态集合，与 demo SETTLED_ORDER_STATUS 一致 */
    public static final List<String> SETTLED_ORDER_STATUS = List.of(
        PartnerOrderStatusEnum.RECEIVED.getCode(),
        PartnerOrderStatusEnum.CLOSED.getCode());

    /** 极小额订单阈值（万元），低于此值不纳入金额类考核，与 demo TINY_ORDER_AMOUNT 一致 */
    public static final BigDecimal TINY_ORDER_AMOUNT = new BigDecimal("0.05");

    private FulfillmentCalc() {
    }

    /** 行金额（万元）= 数量 × 单价(元/件) / 10000，保留 4 位（demo toAmount） */
    public static BigDecimal toAmount(BigDecimal qty, BigDecimal unitPrice) {
        double q = qty == null ? 0 : qty.doubleValue();
        double p = unitPrice == null ? 0 : unitPrice.doubleValue();
        return round4(q * p / 10000);
    }

    /** 订单总数量 = Σ items.qty（demo orderTotalQty） */
    public static BigDecimal orderTotalQty(String itemsJson) {
        double sum = 0;
        for (JsonNode item : readArray(itemsJson)) {
            sum += item.path("qty").asDouble(0);
        }
        return BigDecimal.valueOf(sum);
    }

    /** ASN 发运数量合计 = Σ items.qty（demo asnTotalQty，收货上限） */
    public static BigDecimal asnTotalQty(String itemsJson) {
        return orderTotalQty(itemsJson);
    }

    /** 订单累计收货数量 = Σ 已收货 ASN.receivedQty（demo orderReceivedQty） */
    public static BigDecimal orderReceivedQty(List<FePartnerAsn> asns) {
        double sum = 0;
        if (asns != null) {
            for (FePartnerAsn asn : asns) {
                if (PartnerAsnStatusEnum.RECEIVED.getCode().equals(asn.getStatus()) && asn.getReceivedQty() != null) {
                    sum += asn.getReceivedQty().doubleValue();
                }
            }
        }
        return BigDecimal.valueOf(sum);
    }

    /** 收货进度（0–1）= min(累计收货 / 总量, 1)，保留 4 位；总量为 0 返回 0（demo orderProgress） */
    public static BigDecimal orderProgress(BigDecimal totalQty, BigDecimal receivedQty) {
        double total = totalQty == null ? 0 : totalQty.doubleValue();
        if (total == 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        double received = receivedQty == null ? 0 : receivedQty.doubleValue();
        return round4(Math.min(received / total, 1));
    }

    /** 逾期天数：已收货按「实际收货 − 承诺交期」，在途按「今天 − 承诺交期」，准时或提前为 0（demo orderDelayDays） */
    public static int orderDelayDays(String promisedDate, String receivedDate, LocalDate today) {
        LocalDate promised = parseDate(promisedDate);
        if (promised == null) {
            return 0;
        }
        LocalDate end = parseDate(receivedDate);
        if (end == null) {
            end = today;
        }
        return (int) Math.max(0, ChronoUnit.DAYS.between(promised, end));
    }

    /** 是否逾期：cancelled/draft 否；received/closed 看实际收货是否晚于承诺；其余看承诺是否早于今天（demo isDelayedOrder） */
    public static boolean isDelayedOrder(String status, String promisedDate, String receivedDate, LocalDate today) {
        if (PartnerOrderStatusEnum.CANCELLED.getCode().equals(status)
            || PartnerOrderStatusEnum.DRAFT.getCode().equals(status)) {
            return false;
        }
        LocalDate promised = parseDate(promisedDate);
        if (promised == null) {
            return false;
        }
        if (PartnerOrderStatusEnum.RECEIVED.getCode().equals(status)
            || PartnerOrderStatusEnum.CLOSED.getCode().equals(status)) {
            LocalDate received = parseDate(receivedDate);
            return received != null && received.isAfter(promised);
        }
        return promised.isBefore(today);
    }

    /** 里程碑延期天数：已完成按「实际 − 计划」，未完成按「今天 − 计划」，未超期为 0（demo milestoneDelayDays） */
    public static int milestoneDelayDays(String planDate, String actualDate, LocalDate today) {
        LocalDate plan = parseDate(planDate);
        if (plan == null) {
            return 0;
        }
        LocalDate end = parseDate(actualDate);
        if (end == null) {
            end = today;
        }
        return (int) Math.max(0, ChronoUnit.DAYS.between(plan, end));
    }

    /**
     * OTIF 准时足量交付率：分母为已收货/已关闭订单，分子为「实际收货不晚于承诺」且「累计收货达到总量」。
     * 部分收货不进分母（demo otifRate）。receivedQtyByOrder 为各订单累计收货量。
     */
    public static BigDecimal otifRate(List<FePartnerPurchaseOrder> orders, Map<Long, BigDecimal> receivedQtyByOrder) {
        List<FePartnerPurchaseOrder> settled = new ArrayList<>();
        if (orders != null) {
            for (FePartnerPurchaseOrder o : orders) {
                if (SETTLED_ORDER_STATUS.contains(o.getStatus())) {
                    settled.add(o);
                }
            }
        }
        if (settled.isEmpty()) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        int hit = 0;
        for (FePartnerPurchaseOrder o : settled) {
            LocalDate promised = parseDate(o.getPromisedDate());
            LocalDate received = parseDate(o.getReceivedDate());
            boolean onTime = received != null && promised != null && !received.isAfter(promised);
            BigDecimal total = orderTotalQty(o.getItems());
            BigDecimal receivedQty = receivedQtyByOrder == null ? BigDecimal.ZERO
                : receivedQtyByOrder.getOrDefault(o.getId(), BigDecimal.ZERO);
            boolean full = receivedQty.compareTo(total) >= 0;
            if (onTime && full) {
                hit++;
            }
        }
        return round4((double) hit / settled.size());
    }

    /** 质检一次合格率 = 合格记录 / 全部记录，保留 4 位（demo qualityPassRate） */
    public static BigDecimal qualityPassRate(List<FePartnerQualityCheck> checks) {
        if (checks == null || checks.isEmpty()) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        int pass = 0;
        for (FePartnerQualityCheck c : checks) {
            if ("pass".equals(c.getResult())) {
                pass++;
            }
        }
        return round4((double) pass / checks.size());
    }

    /** 平均交付周期（天）= 已收货订单「实际收货 − 下单」正值平均，四舍五入取整（demo avgDeliveryDays） */
    public static int avgDeliveryDays(List<FePartnerPurchaseOrder> orders) {
        List<Long> cycles = new ArrayList<>();
        if (orders != null) {
            for (FePartnerPurchaseOrder o : orders) {
                LocalDate received = parseDate(o.getReceivedDate());
                LocalDate ordered = parseDate(o.getOrderDate());
                if (received != null && ordered != null) {
                    long days = ChronoUnit.DAYS.between(ordered, received);
                    if (days > 0) {
                        cycles.add(days);
                    }
                }
            }
        }
        if (cycles.isEmpty()) {
            return 0;
        }
        long sum = 0;
        for (long c : cycles) {
            sum += c;
        }
        return (int) Math.round((double) sum / cycles.size());
    }

    // ==================== 内部工具 ====================

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            return null;
        }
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

    private static BigDecimal round4(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP);
    }
}
