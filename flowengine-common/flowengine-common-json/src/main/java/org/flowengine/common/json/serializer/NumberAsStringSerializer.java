package org.flowengine.common.json.serializer;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * 数字序列化为字符串序列化器（Jackson 3 / tools.jackson 版）
 *
 * <p>背景：Spring Boot 4.x 起 HTTP 响应 JSON 默认使用 Jackson 3（{@code tools.jackson}），
 * 实体字段上的 {@code @JsonSerialize(using = ToStringSerializer.class)}（{@code com.fasterxml}
 * 包）在 Jackson 3 下完全失效，Long/雪花 ID 等超过 JS Number 安全整数（2^53≈16 位）的字段
 * 会以 Number 形式输出，前端 {@code Number(5649)} 转 double 后丢失精度，导致后端
 * {@code selectById(Long)} 查不到数据。
 *
 * <p>本序列化器由 {@link org.flowengine.common.json.config.JacksonConfig} 通过
 * {@code JsonMapperBuilderCustomizer} 全局注册，对 {@link Long}/{@link Integer}/
 * {@link java.math.BigInteger}/{@link java.math.BigDecimal} 及对应的 primitive 类型
 * 一律输出为字符串，从根上避免前端精度丢失。
 *
 * <p>兼容：升级 Jackson 3 大版本时只需确认 {@code ValueSerializer} 与
 * {@code SerializationContext} 包路径未变；本类无任何 Jackson 2 依赖。
 *
 * @author 陈伟华
 */
public class NumberAsStringSerializer extends ValueSerializer<Number> {

    /**
     * 返回本序列化器处理的原始类型
     * <p>Jackson 3 要求子类显式声明，避免对 {@code Number.class} 这种宽泛类型做匹配。
     */
    @Override
    public Class<?> handledType() {
        return Number.class;
    }

    /**
     * 将数字序列化为字符串写入 JSON 输出
     * <p>{@code null} 显式写 JSON null，保持与默认行为一致；
     * 非 null 调用 {@link Number#toString()} 保留完整精度（Long/BigInteger 无损）。
     */
    @Override
    public void serialize(Number value, JsonGenerator gen, SerializationContext provider) throws JacksonException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        gen.writeString(value.toString());
    }
}