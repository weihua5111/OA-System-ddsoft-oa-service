package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.enums.PartnerInquiryStatusEnum;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 门户交易纯计算（契约 05 卷 §5.6：目录提货价与报价有效期由后端按 demo 同口径算）。
 * 20261116-chenweihua：真源 demo/portal.ts portalPriceOf / isQuoteExpired。
 *
 * <p>纯函数、无状态、不依赖 Spring；日期解析失败按 null 兜底（派生计算不抛错，
 * 入参形状校验在应用层）。日期粒度 yyyy-MM-dd（demo 种子即日期）。
 *
 * <p>门户提货价不另建价格口径：促销期内取促销价，否则取渠道价（标准价/授权价仅展示参考）。
 * 单价是「元/件」BigDecimal；订单金额（万元）= qty×price/10000 仅前端派生展示，后端不落库。
 */
public final class PortalTradeCalc {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private PortalTradeCalc() {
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

    /**
     * 门户提货价（demo portalPriceOf 逐字）：促销价非空且促销起止非空且 promoStart ≤ 今日 ≤ promoEnd
     * 取促销价，否则取渠道价。日期 yyyy-MM-dd 字典序即时间序，用字符串比较。
     */
    public static BigDecimal portalPriceOf(FePartnerPriceItem item, LocalDate now) {
        if (item == null) {
            return null;
        }
        String today = formatDate(now);
        String start = item.getPromoStart();
        String end = item.getPromoEnd();
        boolean promoActive = item.getPromoPrice() != null
                && start != null && !start.isBlank()
                && end != null && !end.isBlank()
                && start.compareTo(today) <= 0 && today.compareTo(end) <= 0;
        return promoActive ? item.getPromoPrice() : item.getChannelPrice();
    }

    /**
     * 报价是否过期（demo isQuoteExpired 逐字守卫）：仅已报价（quoted）且报价有效期非空且早于今日。
     * 有效期非法按 null 兜底视为未过期（入参形状校验在应用层）。
     */
    public static boolean isQuoteExpired(String status, String quoteValidTo, LocalDate now) {
        if (!PartnerInquiryStatusEnum.QUOTED.getCode().equals(status)) {
            return false;
        }
        LocalDate validTo = parseDate(quoteValidTo);
        return validTo != null && validTo.isBefore(now);
    }
}