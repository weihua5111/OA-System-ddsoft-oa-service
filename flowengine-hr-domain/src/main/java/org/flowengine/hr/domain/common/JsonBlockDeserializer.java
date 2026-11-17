package org.flowengine.hr.domain.common;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/**
 * JSON 整块 text 列的入参反序列化器（B0/B1/B2 全域桥接，20261117-chenweihua）。
 *
 * <p>前端提交的 JSON 整块字段是对象/数组（契约形状），实体/Cmd 按 String 承接——
 * Jackson 默认无法把 object/array token 映射到 String，直接 400。本反序列化器三态收敛：
 * <ul>
 *     <li>object/array/数值等结构节点 → compact {@code toString()} 落库（去空白，整块文本口径）；</li>
 *     <li>textual 节点 → {@code asText()} 原样透传（前端已发字符串的兼容态，不再二次包引号）；</li>
 *     <li>JSON null → null（框架经 getNullValue 短路，落库 null 与空串语义由应用层互映射）。</li>
 * </ul>
 *
 * <p><b>必须用 Jackson 3（tools.jackson）API</b>：Spring Boot 4.x HTTP 入参走 Jackson 3，
 * Jackson 2 的 {@code @JsonDeserialize} 被静默忽略（JacksonConfig 口径）。
 * 与 {@link JsonBlockSerializer} 成对：出参嵌入对象/数组，入参收敛 compact 文本，往返闭合。
 */
public class JsonBlockDeserializer extends ValueDeserializer<String> {

    @Override
    public Class<?> handledType() {
        return String.class;
    }

    @Override
    public String deserialize(JsonParser parser, DeserializationContext context) throws JacksonException {
        JsonNode node = context.readTree(parser);
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isString()) {
            // 已是字符串：原样透传（三态守卫，防二次序列化包引号）
            return node.asText();
        }
        // 结构节点 → compact JSON 文本（JsonNode.toString 无空白，整块落库）
        return node.toString();
    }
}