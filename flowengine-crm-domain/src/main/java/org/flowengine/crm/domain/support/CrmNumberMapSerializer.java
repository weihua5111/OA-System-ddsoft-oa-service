package org.flowengine.crm.domain.support;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * CRM 报表行的 Map 序列化器。
 *
 * <p>20261030-chenweihua：项目全局 Jackson 配置（{@code flowengine-common-json} 的
 * {@code JacksonConfig}）把所有 {@code Number} 统一序列化成<b>字符串</b>，
 * 那是存量模块的历史口径。但 CRM 契约要求金额 / 计数是 JSON number ——
 * 前端表格要按金额排序，字符串排序会把 900 排到 1000 前面，
 * 统计聚合的求和也会变成字符串拼接。
 *
 * <p><b>为什么不能直接给 Map 加 {@code @JsonSerialize(using = CrmNumberSerializer.class)}</b>：
 * 属性级注解的序列化器按<b>声明类型</b>匹配，声明类型是 {@code Map} 而不是 {@code Number}，
 * 属性级注解不会命中全局的 Number 序列化器 —— 结果是 Map 里的数字仍然是字符串。
 * 所以这里给 Map 单独写一个序列化器，逐个值判断类型。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 会被完全忽略，
 * 注解不报错也不警告，只是静默不生效。
 */
public final class CrmNumberMapSerializer extends ValueSerializer<Map<String, Object>> {

    /** 日期时间格式：yyyy-MM-dd HH:mm:ss */
    private static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 日期格式：yyyy-MM-dd */
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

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

    /** 按值的运行时类型写出：数字写成 JSON number，其余按文本写出 */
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
        if (value instanceof Boolean bool) {
            gen.writeBoolean(bool);
            return;
        }
        if (value instanceof LocalDateTime dateTime) {
            gen.writeString(DATETIME_FORMAT.format(dateTime));
            return;
        }
        if (value instanceof LocalDate date) {
            gen.writeString(DATE_FORMAT.format(date));
            return;
        }
        gen.writeString(String.valueOf(value));
    }
}
