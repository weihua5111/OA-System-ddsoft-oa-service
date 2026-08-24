package org.dromara.common.json.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;

/**
 * Jackson 配置类
 *
 * @author 陈伟华
 */
@Slf4j
@AutoConfiguration
public class JacksonConfig {

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.setTimeZone(TimeZone.getDefault());
        objectMapper.setDateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));

        // 【修复20250622】JavaScript数字精度丢失问题
        // JavaScript的Number类型最大精确整数为 2^53-1（约9×10^15）
        // 而Long类型最大值约为9×10^18，超出精度范围
        // 将Long类型序列化为字符串，避免精度丢失
        SimpleModule longModule = new SimpleModule("LongToStringModule");
        // 同时注册 Long.class（包装类）和 long.TYPE（基本类型）
        longModule.addSerializer(Long.class, ToStringSerializer.instance);
        longModule.addSerializer(Long.TYPE, ToStringSerializer.instance);
        longModule.addSerializer(java.math.BigInteger.class, ToStringSerializer.instance);
        // 同时处理 Integer，因为超过 Integer.MAX_VALUE 的数也可能被当作 Integer
        longModule.addSerializer(Integer.class, ToStringSerializer.instance);
        longModule.addSerializer(Integer.TYPE, ToStringSerializer.instance);
        objectMapper.registerModule(longModule);

        // 配置LocalDateTime序列化
        JavaTimeModule javaTimeModule = new JavaTimeModule();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        javaTimeModule.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(formatter));
        javaTimeModule.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(formatter));
        objectMapper.registerModule(javaTimeModule);

        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        log.info("初始化 ObjectMapper 配置，修复JavaScript数字精度丢失问题（Long->String）");
        return objectMapper;
    }

}
