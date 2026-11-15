package org.flowengine.indicator.domain.support;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 指标契约里「Map 形态的数值字典」序列化器（预警阈值 thresholds、质量汇总 counts）。
 *
 * <p>项目全局 Jackson 配置（{@code flowengine-common-json} 的 {@code JacksonConfig}）把所有
 * {@code Number} 统一序列化成<b>字符串</b>。但指标契约要求这些数值是 JSON number ——
 * 前端 thresholds 用于比较阈值（字符串比较 "9" &lt; "10" 为真），counts 用于灯色统计。
 *
 * <p><b>为什么不能给 Map 加 {@code @JsonSerialize(contentUsing = ...)}</b>：属性级注解按
 * <b>声明类型</b>匹配，声明类型是 {@code Map} 而不是 {@code Number}，contentUsing 不命中；
 * 属性级 {@code using} 会命中整个 Map，但那样只能处理一层。
 * 因此这里整 Map 自定义写出，并递归支持嵌套 Map（质量汇总是「四性→灯色→数量」两层）。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的注解会被完全忽略，静默不生效。
 */
public final class IndNumberMapSerializer extends ValueSerializer<Map<String, Object>> {

    @Override
    public Class<?> handledType() {
        return Map.class;
    }

    @Override
    public void serialize(Map<String, Object> value, JsonGenerator gen, SerializationContext provider)
            throws JacksonException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        gen.writeStartObject();
        for (Map.Entry<String, Object> entry : value.entrySet()) {
            // Jackson 3 把 writeFieldName 改名成了 writeName
            gen.writeName(entry.getKey());
            writeValue(entry.getValue(), gen);
        }
        gen.writeEndObject();
    }

    /** 按值的运行时类型写出：数字写成 JSON number，嵌套 Map 递归，其余按文本写出 */
    private void writeValue(Object value, JsonGenerator gen) throws JacksonException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        if (value instanceof Number number) {
            // 用字符串形式写出以保留 BigDecimal 的原始精度
            gen.writeNumber(number.toString());
            return;
        }
        if (value instanceof Map<?, ?> nested) {
            gen.writeStartObject();
            for (Map.Entry<?, ?> entry : nested.entrySet()) {
                gen.writeName(String.valueOf(entry.getKey()));
                writeValue(entry.getValue(), gen);
            }
            gen.writeEndObject();
            return;
        }
        if (value instanceof Boolean bool) {
            gen.writeBoolean(bool);
            return;
        }
        gen.writeString(String.valueOf(value));
    }
}
