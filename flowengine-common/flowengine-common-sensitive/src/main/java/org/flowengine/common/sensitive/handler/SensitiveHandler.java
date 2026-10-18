package org.flowengine.common.sensitive.handler;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.sensitive.annotation.Sensitive;
import org.flowengine.common.sensitive.core.SensitiveService;
import org.flowengine.common.sensitive.core.SensitiveStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;

import java.io.IOException;
import java.util.Objects;

/**
 * 数据脱敏json序列化工具
 *
 * @author Yjoioooo
 */
@Slf4j
public class SensitiveHandler extends JsonSerializer<String> implements ContextualSerializer {

    private final SensitiveStrategy strategy;
    private final String[] roleKey;
    private final String[] perms;

    /**
     * 提供给 jackson 创建上下文序列化器时使用 不然会报错
     */
    public SensitiveHandler() {
        this.strategy = null;
        this.roleKey = null;
        this.perms = null;
    }

    public SensitiveHandler(SensitiveStrategy strategy, String[] strings, String[] perms) {
        this.strategy = strategy;
        this.roleKey = strings;
        this.perms = perms;
    }

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        try {
            SensitiveService sensitiveService = SpringUtils.getBean(SensitiveService.class);
            if (ObjectUtil.isNotNull(sensitiveService) && sensitiveService.isSensitive(roleKey, perms)) {
                gen.writeString(strategy.desensitizer().apply(value));
            } else {
                gen.writeString(value);
            }
        } catch (BeansException e) {
            // fail-closed：脱敏 Bean 缺失时按策略掩码输出，不再静默回落明文
            log.error("脱敏实现不存在, 按默认脱敏处理 => {}", e.getMessage());
            gen.writeString(strategy == null ? "" : strategy.desensitizer().apply(value));
        }
    }

    @Override
    public JsonSerializer<?> createContextual(SerializerProvider prov, BeanProperty property) throws JsonMappingException {
        Sensitive annotation = property.getAnnotation(Sensitive.class);
        // 链路边界（R3-023）：本序列化器只在 Jackson 序列化 Bean 的 String 字段时生效；
        // EasyExcel 导出、返回 Map/JSONObject、非 String 字段均不经过这里，
        // 这些出口必须在服务层/Converter 显式脱敏，不能依赖 @Sensitive 注解。
        if (Objects.nonNull(annotation) && Objects.equals(String.class, property.getType().getRawClass())) {
            return new SensitiveHandler(annotation.strategy(), annotation.roleKey(), annotation.perms());
        }
        return prov.findValueSerializer(property.getType(), property);
    }
}
