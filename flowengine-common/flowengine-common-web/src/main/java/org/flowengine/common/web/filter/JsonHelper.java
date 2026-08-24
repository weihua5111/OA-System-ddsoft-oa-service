package org.flowengine.common.web.filter;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.xss.XssSanitizer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * JSON 清理辅助工具
 * <p>功能：只对 JSON 字符串值做 XSS 清理，保留 JSON 结构（[]、{}、:、,）不变
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public final class JsonHelper {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(JsonParser.Feature.ALLOW_UNQUOTED_FIELD_NAMES, false)
            .configure(JsonParser.Feature.ALLOW_SINGLE_QUOTES, false);

    private JsonHelper() {
        // 工具类禁止实例化
    }

    /**
     * 对 JSON 中的字符串值进行 XSS 清理，保留 JSON 结构不变
     *
     * @param json 原始 JSON 字符串
     * @param mode XSS 清理模式
     * @return 清理后的 JSON 字符串
     */
    public static String sanitizeJsonValues(String json, String mode) throws IOException {
        if (json == null || json.isBlank()) {
            return json;
        }

        Object parsed = MAPPER.readValue(json, Object.class);
        Object sanitized = sanitizeValue(parsed, mode);
        return MAPPER.writer()
                .without(SerializationFeature.INDENT_OUTPUT)
                .writeValueAsString(sanitized);
    }

    @SuppressWarnings("unchecked")
    private static Object sanitizeValue(Object value, String mode) {
        if (value == null) {
            return null;
        }
        if (value instanceof String strValue) {
            return sanitizeString(strValue, mode);
        }
        if (value instanceof List<?> listValue) {
            List<Object> sanitizedList = new ArrayList<>(listValue.size());
            for (Object item : listValue) {
                sanitizedList.add(sanitizeValue(item, mode));
            }
            return sanitizedList;
        }
        if (value instanceof LinkedHashMap<?, ?> mapValue) {
            LinkedHashMap<String, Object> sanitizedMap = new LinkedHashMap<>(mapValue.size());
            for (var entry : mapValue.entrySet()) {
                Object sanitizedVal = sanitizeValue(entry.getValue(), mode);
                sanitizedMap.put(entry.getKey().toString(), sanitizedVal);
            }
            return sanitizedMap;
        }
        // 数字、布尔值直接返回
        return value;
    }

    private static String sanitizeString(String value, String mode) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return switch (mode) {
            case "STRICT" -> XssSanitizer.sanitizeStrict(value);
            case "RICH_TEXT" -> XssSanitizer.sanitizeRichText(value);
            default -> XssSanitizer.sanitizeNormal(value);
        };
    }
}
