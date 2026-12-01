package org.flowengine.common.translation.core.handler;

import org.flowengine.common.translation.annotation.Translation;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.introspect.AnnotatedField;
import tools.jackson.databind.introspect.AnnotatedMember;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Member;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Jackson3 翻译属性修改器
 *
 * <p>{@link Translation} 是 Jackson2 注解，Jackson3 不触发其 JsonSerialize。这里在构建属性写入器时
 * 反射读取该注解并显式挂上 {@link Translation3Handler}；同时覆盖 null 序列化器——翻译字段在 Java 层
 * 恒为 null（如 deptName 只声明不赋值），只挂普通序列化器仍会被 null 分支绕过。
 *
 * <p>注解通常标在私有字段上，而 Jackson 的属性写入器取的是 getter，故按属性名从类的字段列表里取注解。
 */
public class Translation3BeanSerializerModifier extends ValueSerializerModifier {

    @Override
    public List<BeanPropertyWriter> changeProperties(SerializationConfig config, BeanDescription.Supplier beanDesc,
                                                      List<BeanPropertyWriter> beanProperties) {
        Map<String, Translation> byName = new LinkedHashMap<>();
        for (BeanPropertyWriter writer : beanProperties) {
            Translation t = readFromMember(writer.getMember());
            if (t != null) {
                byName.put(writer.getName(), t);
            }
        }
        for (AnnotatedField field : beanDesc.getClassInfo().fields()) {
            Translation t = readFromMember(field);
            if (t != null) {
                byName.put(field.getName(), t);
            }
        }
        if (byName.isEmpty()) {
            return beanProperties;
        }
        for (BeanPropertyWriter writer : beanProperties) {
            Translation translation = byName.get(writer.getName());
            if (translation == null) {
                continue;
            }
            Translation3Handler handler = new Translation3Handler(translation);
            writer.assignSerializer(handler);
            writer.assignNullSerializer(handler);
        }
        return beanProperties;
    }

    private static Translation readFromMember(AnnotatedMember member) {
        if (member == null) {
            return null;
        }
        Member raw = member.getMember();
        return raw instanceof AnnotatedElement ? ((AnnotatedElement) raw).getAnnotation(Translation.class) : null;
    }
}
