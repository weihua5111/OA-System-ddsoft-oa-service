package org.flowengine.partner.domain.common;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * JSON text 列的出参序列化器。
 *
 * 20261115-chenweihua：契约 00 卷规定 partner 的 JSON 一律落 <b>text 列</b>（不是 jsonb），
 * 领域实体按 String 承接，但契约对外形状是数组 / 对象。若把 String 原样输出，
 * 响应里会多一层引号，前端拿到的是 {@code "[]"} 这种字符串，按数组解析必然失败。
 * 机制与 crm 的 JsonbTextSerializer 相同，仅列类型不同。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 会被完全忽略，
 * 注解不报错也不警告，只是静默不生效。
 */
public class JsonTextSerializer extends ValueSerializer<String> {

    private static final JsonFactory FACTORY = new JsonFactory();

    @Override
    public Class<?> handledType() {
        return String.class;
    }

    @Override
    public void serialize(String value, JsonGenerator generator, SerializationContext provider) throws JacksonException {
        if (value == null || value.isBlank()) {
            // 空文本按空数组输出：契约里这些字段的形状都是数组，
            // 输出 null 会让前端 forEach 直接抛错，整页白屏
            generator.writeStartArray();
            generator.writeEndArray();
            return;
        }
        if (!isValidJson(value)) {
            // 库里存的不是合法 JSON 时按普通字符串输出：
            // 宁可让前端拿到一个异常值，也不要让整条响应序列化失败
            generator.writeString(value);
            return;
        }
        generator.writeRawValue(value);
    }

    /**
     * 整段文本是否是合法 JSON。
     * 必须逐 token 走完，只看第一个 token 的话 {@code [1,]} 这种残缺文本会被判为合法，
     * 写进响应后整条 JSON 解析失败。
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