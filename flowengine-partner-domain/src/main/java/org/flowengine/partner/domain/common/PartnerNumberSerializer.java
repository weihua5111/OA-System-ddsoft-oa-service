package org.flowengine.partner.domain.common;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * 伙伴契约数值序列化器：把金额 / 比率 / 评分 / 计数 / 版本号按 <b>JSON number</b> 输出。
 *
 * <p>20261117-mavis：项目全局 Jackson 配置（{@code flowengine-common-json} 的 {@code JacksonConfig}）
 * 把所有装箱 {@code Number} 统一序列化成<b>字符串</b>（雪花 ID 防精度丢失的历史口径）。
 * 但伙伴契约 00 卷 §3 明确要求「金额 number，单位万元」「比率 number，0–1」，
 * 前端 demo/data.ts 也把 registerCapital/annualAmount/riskScore 声明为 number 并直接做算术
 * （{@code annualAmount * 0.35}、{@code toLocaleString()}、NInputNumber 编辑框）。
 * 字符串会让求和变拼接、编辑框值类型不符。与 crm-domain {@code CrmNumberSerializer}、
 * indicator-domain {@code IndNumberSerializer} 同一模式：在金额/比率/评分/计数/版本字段上
 * 显式标注本序列化器，把它们从全局字符串口径里摘出回 number。
 *
 * <p><b>只摘 BigDecimal / Integer 字段</b>：伙伴的金额/比率是 BigDecimal，评分/计数/天数/数量/版本是
 * Integer，这些都不是 ID；ID 一律 Long 并保留 {@code ToStringSerializer}（字符串雪花），不受影响。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 会被完全忽略，静默不生效。
 */
public final class PartnerNumberSerializer extends ValueSerializer<Number> {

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
        // 用字符串形式写出以保留原始精度（writeNumber(BigDecimal) 在部分实现里会丢末位）
        gen.writeNumber(value.toString());
    }
}