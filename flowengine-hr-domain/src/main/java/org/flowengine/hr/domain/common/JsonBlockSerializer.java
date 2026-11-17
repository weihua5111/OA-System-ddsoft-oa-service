package org.flowengine.hr.domain.common;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * JSON 整块 text 列的出参序列化器（B0/B1/B2 全域桥接，20261117-chenweihua）。
 *
 * <p>hr 实体/Cmd/VO 的 JSON 整块字段按 String 承接（checklist/attachments/items/scopeDeptIds/
 * taxProcess/voucher 等），契约对外形状是对象/数组。String 原样输出会多一层引号，
 * 前端拿到 {@code "[]"} 字符串按数组解析必然失败——本序列化器把合法 JSON 文本以
 * {@code writeRawValue} 原位嵌入响应。机制照 partner JsonTextSerializer 先例，差异：
 * hr 契约含对象形字段（taxProcess/beforeData/handover），null/blank 一律 {@code writeNull}
 * （不能照 partner 落空数组——对象形字段落 [] 仍是错形状；且 '' 不是合法 JSON，
 * writeRawValue('') 会产出残缺响应）。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）API</b>：Spring Boot 4.x HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 被静默忽略（JacksonConfig 口径）。
 */
public class JsonBlockSerializer extends ValueSerializer<String> {

    private static final JsonFactory FACTORY = new JsonFactory();

    @Override
    public Class<?> handledType() {
        return String.class;
    }

    @Override
    public void serialize(String value, JsonGenerator generator, SerializationContext provider) throws JacksonException {
        if (value == null || value.isBlank()) {
            // null/空白 → JSON null（'' 不是合法 JSON，直接 writeRawValue 会写坏整条响应）
            generator.writeNull();
            return;
        }
        if (!isValidJson(value)) {
            // 库里存的不是合法 JSON 时按普通字符串输出（partner 先例）：
            // 宁可让前端拿到一个异常值，也不要让整条响应序列化失败
            generator.writeString(value);
            return;
        }
        generator.writeRawValue(value);
    }

    /**
     * 整段文本是否是合法 JSON。必须逐 token 走完（partner 先例）：
     * 只看第一个 token 的话 {@code [1,]} 这种残缺文本会被判合法，写进响应后整条 JSON 解析失败。
     */
    private boolean isValidJson(String value) {
        try (JsonParser parser = FACTORY.createParser(value)) {
            while (parser.nextToken() != null) {
                // 逐 token 走完，确保整段文本可解析
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}