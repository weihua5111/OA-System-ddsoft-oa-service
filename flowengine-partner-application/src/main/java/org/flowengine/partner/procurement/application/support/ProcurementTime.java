package org.flowengine.partner.procurement.application.support;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * 采购域应用层时间工具（契约 06 卷铁律：日期 yyyy-MM-dd、时间戳 yyyy-MM-dd HH:mm:ss）。
 * 20261117-chenweihua：demo 输出 ISO，后端统一规范化为契约格式。应用层不依赖 infrastructure 转换器，
 * 故在此自备格式化/解析；解析失败按「空安全」返回 null（截止判断不误拦），不抛异常。
 */
public final class ProcurementTime {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ProcurementTime() {
    }

    /** 当前时间戳 yyyy-MM-dd HH:mm:ss */
    public static String nowTs() {
        return LocalDateTime.now().format(DATETIME);
    }

    /** 当前日期 yyyy-MM-dd */
    public static String today() {
        return LocalDate.now().format(DATE);
    }

    /** 当前日期偏移 days 天（公示期 now+3 日） */
    public static String plusDays(int days) {
        return LocalDate.now().plusDays(days).format(DATE);
    }

    public static String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE);
    }

    public static String formatDateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATETIME);
    }

    /** 解析时间戳（空/非法 → null） */
    public static LocalDateTime parseTs(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** 解析日期（空/非法 → null） */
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

    /** 截止时间是否已过（空/非法视为未过，不误拦） */
    public static boolean isPast(String deadlineTs) {
        LocalDateTime deadline = parseTs(deadlineTs);
        return deadline != null && deadline.isBefore(LocalDateTime.now());
    }

    /** 两个时间戳/日期之间的自然日数（end − start，可负；任一为空 → 0） */
    public static long daysBetween(String start, String end) {
        LocalDate startDate = toLocalDate(start);
        LocalDate endDate = toLocalDate(end);
        if (startDate == null || endDate == null) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    private static LocalDate toLocalDate(String value) {
        LocalDate date = parseDate(value);
        if (date != null) {
            return date;
        }
        LocalDateTime ts = parseTs(value);
        return ts == null ? null : ts.toLocalDate();
    }
}