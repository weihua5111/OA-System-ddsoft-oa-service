package org.flowengine.workai.infrastructure.capability;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiCapabilityParam;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.util.ReflectionUtils;

/** @AiCapability 注解方法的能力适配器：把 Map 入参按参数名转换后调用目标 Bean 方法。 */
public class AnnotatedCapabilityHandler implements WaCapabilityHandler, ApplicationContextAware, InitializingBean {

    private String targetBeanName;
    private String targetClassName;
    private String methodName;
    private String parameterTypeNames;
    private String code;
    private String name;
    private String description;
    private String category;
    private String sideEffect;
    private String schema;
    private ApplicationContext applicationContext;
    private Method method;
    private Class<?>[] parameterTypes;

    public void setTargetBeanName(String targetBeanName) {
        this.targetBeanName = targetBeanName;
    }

    public void setTargetClassName(String targetClassName) {
        this.targetClassName = targetClassName;
    }

    public void setMethodName(String methodName) {
        this.methodName = methodName;
    }

    public void setParameterTypeNames(String parameterTypeNames) {
        this.parameterTypeNames = parameterTypeNames;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public void setSideEffect(String sideEffect) {
        this.sideEffect = sideEffect;
    }

    public void setSchema(String schema) {
        this.schema = schema;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        Class<?> type = Class.forName(targetClassName);
        List<Class<?>> types = new ArrayList<>();
        if (parameterTypeNames != null && !parameterTypeNames.isBlank()) {
            for (String item : parameterTypeNames.split(",")) {
                if (!item.isBlank()) {
                    types.add(loadType(item.trim()));
                }
            }
        }
        parameterTypes = types.toArray(Class<?>[]::new);
        method = ReflectionUtils.findMethod(type, methodName, parameterTypes);
        if (method == null) {
            throw new IllegalStateException("能力方法不存在: " + targetClassName + "#" + methodName);
        }
        ReflectionUtils.makeAccessible(method);
    }

    private static Class<?> loadType(String name) throws ClassNotFoundException {
        return switch (name) {
            case "boolean" -> boolean.class;
            case "int" -> int.class;
            case "long" -> long.class;
            case "double" -> double.class;
            default -> Class.forName(name);
        };
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public String category() {
        return category;
    }

    @Override
    public String sideEffect() {
        return sideEffect;
    }

    @Override
    public String parametersSchema() {
        return schema;
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        Object bean = applicationContext.getBean(targetBeanName);
        Parameter[] params = method.getParameters();
        Object[] values = new Object[params.length];
        for (int i = 0; i < params.length; i++) {
            Parameter p = params[i];
            if (CapabilityContext.class.isAssignableFrom(p.getType())) {
                values[i] = ctx;
                continue;
            }
            AiCapabilityParam ann = p.getAnnotation(AiCapabilityParam.class);
            String key = ann != null ? ann.value() : p.getName();
            Object raw = args == null ? null : args.get(key);
            values[i] = convert(raw, p.getType(), p.getParameterizedType(), key);
        }
        Object result = ReflectionUtils.invokeMethod(method, bean, values);
        if (result == null) {
            return new LinkedHashMap<>();
        }
        if (result instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(String.valueOf(k), v));
            return out;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("result", result);
        return out;
    }

    static Object convert(Object raw, Class<?> type, Type genericType, String key) {
        if (raw == null) {
            if (type.isPrimitive()) {
                throw new IllegalArgumentException(key + " 不能为空");
            }
            return null;
        }
        if (type.isInstance(raw)) {
            if (Map.class.isAssignableFrom(type) && raw instanceof Map<?, ?> m) {
                Map<String, Object> copy = new LinkedHashMap<>();
                m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                return type.isAssignableFrom(copy.getClass()) ? copy : raw;
            }
            return raw;
        }
        if (type == String.class) {
            return String.valueOf(raw);
        }
        String s = String.valueOf(raw).trim();
        if (type == long.class || type == Long.class) {
            return Long.parseLong(s);
        }
        if (type == int.class || type == Integer.class) {
            return Integer.parseInt(s);
        }
        if (type == boolean.class || type == Boolean.class) {
            return Boolean.parseBoolean(s);
        }
        if (type == double.class || type == Double.class) {
            return Double.parseDouble(s);
        }
        if (type == BigDecimal.class) {
            return new BigDecimal(s);
        }
        if (type == LocalDate.class) {
            return LocalDate.parse(s);
        }
        if (type == LocalDateTime.class) {
            return LocalDateTime.parse(s.replace(' ', 'T'));
        }
        if (type == LocalTime.class) {
            return LocalTime.parse(s);
        }
        if (Map.class.isAssignableFrom(type)) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) raw).entrySet()) {
                m.put(String.valueOf(e.getKey()), e.getValue());
            }
            return m;
        }
        if (List.class.isAssignableFrom(type) && raw instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        if (genericType instanceof ParameterizedType pt && pt.getRawType() instanceof Class<?> rawClass
                && rawClass.isInstance(raw)) {
            return raw;
        }
        throw new IllegalArgumentException("参数 " + key + " 类型不支持：" + type.getSimpleName());
    }
}