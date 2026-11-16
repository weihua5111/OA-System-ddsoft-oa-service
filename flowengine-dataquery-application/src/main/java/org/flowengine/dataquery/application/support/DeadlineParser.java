package org.flowengine.dataquery.application.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 截止时间解析：兼容前端可能给出的几种写法。
 *
 * <p>20261116-chenweihua：契约要求「精确到分」，但前端 Naive UI 的 datetime 选择器
 * 在秒为 0 时可能省略秒、也可能给 ISO 的 T 分隔；用户手填的场景还会出现只有日期。
 * 这几种都在这里收口，统一成同一语义：**该分钟的最后一秒**——
 * 用户选「2026-11-30 12:00」时想表达的截止点是 12:00:59 而不是 12:00:00，
 * 否则选择器刚停在同一分钟就可能被判过期。
 */
public final class DeadlineParser {

    private DeadlineParser() {
    }

    private static final List<DateTimeFormatter> DATE_TIME_FORMATS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
    );

    public static LocalDateTime parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim().replace("\u00A0", " ");
        for (DateTimeFormatter formatter : DATE_TIME_FORMATS) {
            try {
                LocalDateTime parsed = LocalDateTime.parse(text, formatter);
                // 精确到分：秒位补到 59，避免「同一分钟内保存即过期」
                return parsed.withSecond(59).withNano(0);
            } catch (DateTimeParseException ignored) {
                // 换下一种格式
            }
        }
        try {
            return LocalDate.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd")).atTime(23, 59, 59);
        } catch (DateTimeParseException e) {
            throw new ServiceException("截止时间格式不正确，请使用「yyyy-MM-dd HH:mm」或日期选择器选择",
                    DataQueryCodes.BAD_REQUEST);
        }
    }
}
