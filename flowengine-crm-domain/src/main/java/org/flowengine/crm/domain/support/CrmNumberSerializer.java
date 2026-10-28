package org.flowengine.crm.domain.support;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * CRM 数值序列化器：把金额 / 计数按 <b>JSON number</b> 输出。
 *
 * 20261026-chenweihua（契约附录 A.4）：
 * <p>项目全局 Jackson 配置（{@code flowengine-common-json} 的 {@code JacksonConfig}）会把
 * 所有 {@code Number} 统一序列化成<b>字符串</b>，那是存量模块的历史口径。
 * 但 CRM 契约要求金额 / 计数是 JSON number —— 前端表格要按金额排序，
 * 字符串排序会把 900 排到 1000 前面（"900" > "1000"），
 * 统计聚合的求和也会变成字符串拼接，页面上的数字全部对不上。
 *
 * <p>因此 CRM 的数值字段必须显式标注本序列化器，把它从全局的「数字→字符串」里摘出来。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 会被完全忽略，
 * 注解不报错也不警告，只是静默不生效。
 */
public final class CrmNumberSerializer extends ValueSerializer<Number> {

    @Override
    public Class<?> handledType() {
        return Number.class;
    }

    @Override
    public void serialize(Number value, JsonGenerator gen, SerializationContext provider) throws JacksonException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        // 用字符串形式写出以保留 BigDecimal 的原始精度（writeNumber(BigDecimal) 在部分实现里会丢末位）
        gen.writeNumber(value.toString());
    }
}
