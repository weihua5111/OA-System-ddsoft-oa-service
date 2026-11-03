package org.flowengine.crm.domain.common;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

import java.io.StringReader;

/**
 * jsonb 对象形状文本的出参序列化器。
 *
 * <p>20261102-chenweihua：{@link JsonbTextSerializer} 对空文本输出 {@code []}，
 * 那对数组形状的列是对的；但自动祝福配置的 {@code customer_filters} 是
 * <b>对象</b>形状（客户状态 / 类型 / 星级 / 来源 / 规模 / 关注状态 六个键），
 * 空值按 {@code []} 输出的话，前端 {@code Object.keys(filters)} 会拿到数组下标，
 * 读出来是 "0" / "1" 而不是属性名 —— 表现是「筛选条件全都不生效」，
 * 而且不会报任何错。
 *
 * <p>所以这里给对象形状单独一个序列化器：空文本输出 {@code {}}。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 会被完全忽略。
 */
public class JsonbObjectTextSerializer extends ValueSerializer<String> {

    private static final JsonFactory FACTORY = new JsonFactory();

    @Override
    public Class<?> handledType() {
        return String.class;
    }

    @Override
    public void serialize(String value, JsonGenerator generator, SerializationContext provider) throws JacksonException {
        if (!isJsonObject(value)) {
            // 空文本 / 非对象文本按空对象输出：契约里这一列的形状是对象
            generator.writeStartObject();
            generator.writeEndObject();
            return;
        }
        generator.writeRawValue(value);
    }

    /**
     * 整段文本是否是合法的 JSON 对象。
     *
     * <p>20261102-chenweihua：必须逐 token 走完，只看第一个 token 的话
     * {@code {1,}} 这种残缺文本会被判为合法，写进响应后整条 JSON 解析失败。
     *
     * <p>走 {@code createParser(Reader)} 而不是 {@code createParser(String)}：
     * 后者在 Jackson 3 里已废弃，编译时会刷一条 deprecation 警告。
     */
    private boolean isJsonObject(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try (JsonParser parser = FACTORY.createParser(new StringReader(value))) {
            if (parser.nextToken() != JsonToken.START_OBJECT) {
                return false;
            }
            while (parser.nextToken() != null) {
                // 逐 token 走完，确保整段文本可解析
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
