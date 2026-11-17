package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.procurement.domain.model.TenderAwardHandover;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 采购域转换器共享助手（日期/时间格式化、权重 Map↔四列、handover 对象↔JSON）。
 * 20261117-chenweihua：契约日期 yyyy-MM-dd、时间戳 yyyy-MM-dd HH:mm:ss（demo ISO 由后端规范化）。
 * 解析失败抛业务异常（HTTP 200 + code 500 + 中文 msg）；权重 Map 用 LinkedHashMap 保 price/tech/commercial/delivery 序。
 */
public final class TenderConverterSupport {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TenderConverterSupport() {
    }

    public static String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE);
    }

    public static LocalDate parseDate(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }

    public static String formatDateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATETIME);
    }

    public static LocalDateTime parseDateTime(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    /** 四权重列 → Map（price/tech/commercial/delivery，null 列按 0） */
    public static Map<String, BigDecimal> weightsToMap(BigDecimal price, BigDecimal tech,
                                                       BigDecimal commercial, BigDecimal delivery) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        map.put("price", price == null ? BigDecimal.ZERO : price);
        map.put("tech", tech == null ? BigDecimal.ZERO : tech);
        map.put("commercial", commercial == null ? BigDecimal.ZERO : commercial);
        map.put("delivery", delivery == null ? BigDecimal.ZERO : delivery);
        return map;
    }

    /** 从权重 Map 取某项（缺失按 0） */
    public static BigDecimal weightOf(Map<String, BigDecimal> weights, String key) {
        if (weights == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal value = weights.get(key);
        return value == null ? BigDecimal.ZERO : value;
    }

    /** handover 对象 → JSON text（null → null，落库 NULL） */
    public static String handoverToJson(TenderAwardHandover handover) {
        if (handover == null) {
            return null;
        }
        return MAPPER.writeValueAsString(handover);
    }

    /** JSON text → handover 对象（空/非法 → null） */
    public static TenderAwardHandover handoverFromJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, TenderAwardHandover.class);
        } catch (Exception e) {
            return null;
        }
    }
}