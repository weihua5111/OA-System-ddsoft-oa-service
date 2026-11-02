package org.flowengine.common.json.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.BinaryNode;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.FloatNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ShortNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.fasterxml.jackson.databind.node.ValueNode;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalTimeSerializer;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.serializer.JsonNodeAsRawSerializer;
import org.flowengine.common.json.serializer.NumberAsStringSerializer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Jackson 全局序列化配置
 *
 * <p>同时适配 Jackson 2（{@code com.fasterxml.jackson}）与 Jackson 3（{@code tools.jackson}），
 * 统一所有 {@link java.time} 类型的序列化 / 反序列化格式为中文标准格式，
 * 避免默认 ISO 格式（如 {@code 2026-08-28T12:12:07.151238}）在接口中出现。
 *
 * <p>说明：
 * <ul>
 *     <li>Spring Boot 4.x 起，HTTP 响应 JSON 序列化默认使用 Jackson 3 的 {@code JsonMapper}，
 *         通过注册 {@link JsonMapperBuilderCustomizer} 进行定制。</li>
 *     <li>项目中仍有模块直接使用 Jackson 2 的 {@code ObjectMapper}，因此保留 Jackson 2 的
 *         {@link SimpleModule} 注册，两者并存、互不影响。</li>
 * </ul>
 *
 * @author 陈伟华
 */
@Slf4j
@AutoConfiguration
public class JacksonConfig {

    /** 日期时间格式：yyyy-MM-dd HH:mm:ss */
    public static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 日期格式（仅年月日）：yyyy-MM-dd */
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    /** 时间格式（仅时分秒）：HH:mm:ss */
    public static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * 需要交给 {@link JsonNodeAsRawSerializer} 处理的 Jackson 2 树节点类型。
     *
     * <p>逐个登记（而不是只登记 {@link JsonNode} 父类）的原因：Jackson 3 的 SimpleSerializers
     * 对抽象父类的层级回溯匹配不可靠，只按父类注册时 {@code ObjectNode}/{@code NullNode} 等
     * 具体实例仍会走默认的 Bean 反射序列化 —— 那正是本次要修的故障本身
     * （{@code StepSettingVO} 的 JSON 列被输出成 {@code {"array":false,...,"nodeType":"NULL"}}）。
     * 覆盖全部公开子类型 + 两个抽象中间类，一次性封死所有形态。
     */
    @SuppressWarnings("unchecked")
    private static final Class<? extends JsonNode>[] JACKSON2_NODE_TYPES = new Class[] {
            JsonNode.class,
            ObjectNode.class,
            ArrayNode.class,
            ValueNode.class,
            NullNode.class,
            TextNode.class,
            BooleanNode.class,
            BinaryNode.class,
            IntNode.class,
            LongNode.class,
            ShortNode.class,
            DoubleNode.class,
            FloatNode.class,
            DecimalNode.class,
            MissingNode.class
    };

    /* ========================= Jackson 2（com.fasterxml）兼容模块 ========================= */

    /**
     * Jackson 2 全局 java.time 模块
     *
     * <p>供直接注入 {@code com.fasterxml.jackson.databind.ObjectMapper} 的场景使用，
     * 不影响 HTTP 响应（HTTP 使用 Jackson 3）。
     *
     * @return Jackson 2 模块实例
     */
    @Bean
    public SimpleModule jackson2JavaTimeModule() {
        SimpleModule module = new SimpleModule("CommonJavaTimeModule");
        // 日期 + 时间
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(DATETIME_FORMAT));
        module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(DATETIME_FORMAT));
        // 纯日期
        module.addSerializer(LocalDate.class, new LocalDateSerializer(DATE_FORMAT));
        module.addDeserializer(LocalDate.class, new LocalDateDeserializer(DATE_FORMAT));
        // 纯时间
        module.addSerializer(LocalTime.class, new LocalTimeSerializer(TIME_FORMAT));
        module.addDeserializer(LocalTime.class, new LocalTimeDeserializer(TIME_FORMAT));
        // 全局数字 → 字符串序列化器（双保险：虽然 application.yml 已配 write-numbers-as-strings，
        // 但部分中间件如 Redisson 序列化不读该属性，显式注册覆盖所有 Jackson 2 场景）
        // 使用无 class 重载，Jackson 2 自动按 handledType() 匹配所有 Number 子类型
        module.addSerializer(new StdSerializer<Number>(Number.class) {
            @Override
            public void serialize(Number value, JsonGenerator gen, SerializerProvider provider) throws IOException {
                if (value == null) {
                    gen.writeNull();
                    return;
                }
                gen.writeString(value.toString());
            }
        });
        log.info("初始化 Jackson 2 全局 java.time + Number→String 序列化模块");
        return module;
    }

    /**
     * Jackson 2 的 ObjectMapper Bean。
     *
     * <p>Spring Boot 4 起不再自动装配 {@code com.fasterxml.jackson.databind.ObjectMapper}，
     * 而项目中仍有多处直接注入 Jackson 2 的 ObjectMapper（如 Redis 序列化、各业务 Service）。
     * 此处显式注册一个 Bean，并挂载全局 java.time 序列化模块，保证日期格式统一。
     *
     * @param jackson2JavaTimeModule 全局 java.time 序列化模块（见 {@link #jackson2JavaTimeModule()}）
     * @return Jackson 2 ObjectMapper 实例
     */
    @Bean
    @Primary
    public ObjectMapper objectMapper(SimpleModule jackson2JavaTimeModule) {
        ObjectMapper objectMapper = new ObjectMapper();
        // 挂载全局日期序列化模块（yyyy-MM-dd HH:mm:ss 等）
        objectMapper.registerModule(jackson2JavaTimeModule);
        // 反序列化遇到未知字段时忽略，避免缓存 / 消息反序列化失败
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return objectMapper;
    }

    /* ========================= Jackson 3（tools.jackson）全局定制 ========================= */

    /**
     * Jackson 3 全局 java.time 定制器
     *
     * <p>Spring Boot 4.x 的 HTTP JSON 序列化使用 Jackson 3 的 {@code JsonMapper}（自动配置构建）。
     * 通过注册 {@link JsonMapperBuilderCustomizer} 向其注入自定义模块，使所有接口返回的
     * {@link LocalDateTime} / {@link LocalDate} / {@link LocalTime} 均为标准中文格式。
     *
     * @return Jackson 3 的 Mapper 构建定制器
     */
    @Bean
    public JsonMapperBuilderCustomizer jackson3JavaTimeCustomizer() {
        return builder -> {
            tools.jackson.databind.module.SimpleModule module =
                    new tools.jackson.databind.module.SimpleModule("Jackson3JavaTimeModule");
            // 日期 + 时间
            module.addSerializer(LocalDateTime.class,
                    new tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer(DATETIME_FORMAT));
            module.addDeserializer(LocalDateTime.class,
                    new tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer(DATETIME_FORMAT));
            // 纯日期
            module.addSerializer(LocalDate.class,
                    new tools.jackson.databind.ext.javatime.ser.LocalDateSerializer(DATE_FORMAT));
            module.addDeserializer(LocalDate.class,
                    new tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer(DATE_FORMAT));
            // 纯时间
            module.addSerializer(LocalTime.class,
                    new tools.jackson.databind.ext.javatime.ser.LocalTimeSerializer(TIME_FORMAT));
            module.addDeserializer(LocalTime.class,
                    new tools.jackson.databind.ext.javatime.deser.LocalTimeDeserializer(TIME_FORMAT));
            // 全局数字 → 字符串序列化器（解决 Spring Boot 4 Jackson 3 不认 application.yml 的
            // spring.jackson.serialization.write-numbers-as-strings，导致雪花 ID 丢精度问题）
            // 使用无 class 重载，Jackson 3 自动按 handledType()=Number.class 匹配所有 Number 子类型
            // （Long/Integer/BigInteger/BigDecimal/Double/Float 及对应 primitive），无需逐个注册
            module.addSerializer(new NumberAsStringSerializer());
            // 全局注册 Jackson 2 JsonNode → 原始 JSON 序列化器（20261102-chenweihua）
            // 背景：Jackson 3 不认识 com.fasterxml 的 JsonNode，会把 VO 里的 JSON 列
            // 按 JavaBean 反射输出成 {"array":false,...,"nodeType":"NULL"} 的内省垃圾，
            // 前端读到的是空配置，保存回去又会把库写坏（详见 JsonNodeAsRawSerializer 类注释）。
            // 逐个具体类型登记，确保 ObjectNode / ArrayNode / NullNode 等全部命中。
            JsonNodeAsRawSerializer jsonNodeSerializer = new JsonNodeAsRawSerializer();
            for (Class<? extends JsonNode> nodeType : JACKSON2_NODE_TYPES) {
                module.addSerializer(nodeType, jsonNodeSerializer);
            }
            builder.addModule(module);
            log.info("初始化 Jackson 3 全局 java.time + Number→String + Jackson2 JsonNode 序列化模块");
        };
    }

}
