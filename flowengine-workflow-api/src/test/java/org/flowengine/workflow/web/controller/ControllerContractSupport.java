package org.flowengine.workflow.web.controller;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.flowengine.common.core.domain.R;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 控制器契约锁定测试的公共支撑（wfapi1，oaproject op1 同口径）。
 *
 * <p>绑定口径刻意复刻生产 JacksonConfig（yyyy-MM-dd HH:mm:ss 日期格式 +
 * Number→String 序列化 + 未知字段忽略），使「JSON → 绑定类型 → 服务入参」
 * 的锁定与生产 HTTP 语义一致。
 *
 * <p>绑定目标类型取自控制器方法签名（反射），不写死 PO/DTO 类名——
 * 替换 @RequestBody 绑定类型时本测试无需改动即可复验同一契约。
 */
final class ControllerContractSupport {

    /** 与 JacksonConfig.DATETIME_FORMAT 逐字一致 */
    static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ControllerContractSupport() {
    }

    /** 复刻 JacksonConfig.jackson2JavaTimeModule + objectMapper 的生产语义 */
    static ObjectMapper prodStyleMapper() {
        ObjectMapper om = new ObjectMapper();
        SimpleModule module = new SimpleModule("ContractLockModule");
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(DATETIME_FORMAT));
        module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(DATETIME_FORMAT));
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
        om.registerModule(module);
        om.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return om;
    }

    /** 按方法名取控制器上唯一同名方法（本批控制器无重载） */
    static Method method(Class<?> controllerType, String name) {
        Method found = null;
        for (Method m : controllerType.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                if (found != null) {
                    throw new IllegalStateException("方法名不唯一，无法按名定位: " + name);
                }
                found = m;
            }
        }
        if (found == null) {
            throw new IllegalStateException("控制器上不存在方法: " + name);
        }
        return found;
    }

    /** 把 JSON 按方法第 paramIndex 个参数的泛型类型反序列化 */
    static Object bind(ObjectMapper om, Method m, int paramIndex, String json) throws IOException {
        JavaType jt = om.getTypeFactory().constructType(m.getGenericParameterTypes()[paramIndex]);
        return om.readValue(json, jt);
    }

    /** 反射调用控制器方法，剥掉 InvocationTargetException 还原业务异常 */
    static R<?> invoke(Method m, Object controller, Object... args) throws Throwable {
        try {
            return (R<?>) m.invoke(controller, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** 反射读 getter（绑定类型 PO/DTO 替换时断言无需改动） */
    static Object prop(Object bean, String property) throws Exception {
        String suffix = Character.toUpperCase(property.charAt(0)) + property.substring(1);
        return bean.getClass().getMethod("get" + suffix).invoke(bean);
    }
}