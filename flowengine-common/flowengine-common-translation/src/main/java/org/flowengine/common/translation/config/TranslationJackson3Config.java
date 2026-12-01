package org.flowengine.common.translation.config;

import org.flowengine.common.translation.core.handler.Translation3BeanSerializerModifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.module.SimpleModule;

/**
 * Jackson3 翻译注册
 *
 * <p>HTTP 响应自 Spring Boot 4 起走 Jackson3，原 {@link TranslationConfig} 只把翻译器挂到 Jackson2 的
 * ObjectMapper，导致 {@code @Translation} 字段在接口响应中恒为原始值/null。此处把翻译属性修改器
 * 注册到 Jackson3 的 JsonMapper，与 Jackson2 路径共用同一份翻译实现注册表。
 */
@AutoConfiguration
public class TranslationJackson3Config {

    @Bean
    public JsonMapperBuilderCustomizer translationJackson3Customizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("TranslationJackson3Module");
            module.setSerializerModifier(new Translation3BeanSerializerModifier());
            builder.addModule(module);
        };
    }
}
