package org.flowengine.hr.domain.common;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * HR 数值序列化器：把比率/金额/计数按 <b>JSON number</b> 输出（照 CrmNumberSerializer 先例）。
 * 20261117-chenweihua B4-T4：全局 JacksonConfig（NumberAsStringSerializer）把所有 Number 出成字符串
 * （雪花 id 防精度丢失的存量口径），但冻结 DTO HrSocialScheme（types/api/hr/payroll.ts L39-51）的
 * 嵌套比率/基数是 number——前端 source.ts AMOUNT_FIELDS 金额归一只覆盖顶层拍平键（pensionUnit…），
 * 嵌套出参（pension.unit…）归一失配会串型。故嵌套 VO 的数值字段显式标注本序列化器，
 * 从全局「数字→字符串」里摘出来，契约 number 口径在出参侧闭合（前端冻结不改）。
 *
 * <p>必须用 Jackson 3（tools.jackson）API：Spring Boot 4.x HTTP 响应走 Jackson 3，
 * Jackson 2 的 {@code @JsonSerialize} 会被静默忽略（CrmNumberSerializer 类注释同口径）。
 * 雪花 id 不适用本序列化器（仍走 ToStringSerializer 字符串出参防 JS 精度丢失）。
 */
public final class HrNumberSerializer extends ValueSerializer<Number> {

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
        // 字符串形式写 number 保留 BigDecimal 原始精度（writeNumber(BigDecimal) 部分实现丢末位，Crm 先例同口径）
        gen.writeNumber(value.toString());
    }
}