package org.flowengine.indicator.domain.support;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * 20261115-chenweihua
 * 指标契约数值序列化器：把序列/权重等按 <b>JSON number</b> 输出。
 *
 * <p>项目全局 Jackson 配置（{@code flowengine-common-json} 的 {@code JacksonConfig}）会把
 * 所有 {@code Number} 统一序列化成<b>字符串</b>（雪花 ID 防精度丢失的历史口径）。
 * 但指标契约（前端 types/api/indicator.ts）要求 TrendSeries/GrainResult/month 等
 * 数值序列是 JSON number —— 前端图表直接对元素做算术与 toFixed，
 * 字符串会让求和变拼接、null 断点判断失效。primitive double 字段不受全局配置影响，
 * 受影响的是 {@code List<Double>} 的装箱元素与可空 {@code Double} 字段，
 * 必须显式标注本序列化器摘出（与 crm-domain CrmNumberSerializer 同一模式）。
 *
 * <p><b>必须用 Jackson 3（tools.jackson）的 API</b>：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * Jackson 2（com.fasterxml.jackson.databind）的 {@code @JsonSerialize} 会被完全忽略，
 * 注解不报错也不警告，只是静默不生效。
 */
public final class IndNumberSerializer extends ValueSerializer<Number> {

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
