package org.flowengine.common.translation.core.handler;

import cn.hutool.core.util.ObjectUtil;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.common.core.utils.reflect.ReflectUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.core.TranslationInterface;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Jackson3 翻译序列化器
 *
 * <p>与 {@link TranslationHandler} 等价的 Jackson3 版本：HTTP 响应自 Spring Boot 4 起走 Jackson3，
 * 而 {@link Translation} 是 Jackson2 注解，Jackson3 不会触发其 JsonSerialize，需由此序列化器补上。
 * 翻译实现复用 {@link TranslationHandler#TRANSLATION_MAPPER}，与 Jackson2 路径共用同一份注册表。
 */
public class Translation3Handler extends ValueSerializer<Object> {

    private final Translation translation;

    public Translation3Handler(Translation translation) {
        this.translation = translation;
    }

    @Override
    public void serialize(Object value, JsonGenerator gen, SerializationContext ctx) throws JacksonException {
        TranslationInterface<?> trans = TranslationHandler.TRANSLATION_MAPPER.get(translation.type());
        if (ObjectUtil.isNull(trans)) {
            ctx.writeValue(gen, value);
            return;
        }
        // 字段本身恒为 null（如 SysUserVo.deptName），真实键在 mapper 指定的字段上，从当前 bean 取
        if (StringUtils.isNotBlank(translation.mapper())) {
            Object bean = gen.currentValue();
            if (ObjectUtil.isNotNull(bean)) {
                value = ReflectUtils.invokeGetter(bean, translation.mapper());
            }
        }
        if (ObjectUtil.isNull(value)) {
            gen.writeNull();
            return;
        }
        try {
            ctx.writeValue(gen, trans.translation(value, translation.other()));
        } catch (Exception e) {
            ctx.writeValue(gen, value);
        }
    }
}
