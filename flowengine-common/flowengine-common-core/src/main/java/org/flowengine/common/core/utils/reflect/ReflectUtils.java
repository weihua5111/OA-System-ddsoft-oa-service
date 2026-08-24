package org.flowengine.common.core.utils.reflect;

import cn.hutool.core.util.ReflectUtil;
import org.apache.commons.lang3.StringUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 反射工具类. 提供调用getter/setter方法, 访问私有变量, 调用私有方法, 获取泛型类型Class, 被AOP过的真实类等工具函数.
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class ReflectUtils {

    private static final String SETTER_PREFIX = "set";

    private static final String GETTER_PREFIX = "get";

    /**
     * 获取所有字段
     */
    public static Field[] getFields(Class<?> clazz) {
        return ReflectUtil.getFields(clazz);
    }

    /**
     * 获取所有字段（带过滤）
     *
     * @param clazz  类
     * @param filter 过滤器
     * @return 字段数组
     */
    public static Field[] getFields(Class<?> clazz, Predicate<Field> filter) {
        List<Field> fieldList = new ArrayList<>();
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (filter.test(field)) {
                    fieldList.add(field);
                }
            }
            current = current.getSuperclass();
        }
        return fieldList.toArray(new Field[0]);
    }

    /**
     * 获取对象的getter方法值
     */
    public static Object invokeGetter(Object obj, String propertyName) {
        Object object = obj;
        for (String name : StringUtils.split(propertyName, ".")) {
            String getterMethodName = GETTER_PREFIX + StringUtils.capitalize(name);
            object = invoke(object, getterMethodName);
        }
        return object;
    }

    /**
     * 调用Setter方法, 仅匹配方法名。
     * 支持多级，如：对象名.对象名.方法
     */
    public static <E> void invokeSetter(Object obj, String propertyName, E value) {
        Object object = obj;
        String[] names = StringUtils.split(propertyName, ".");
        for (int i = 0; i < names.length; i++) {
            if (i < names.length - 1) {
                String getterMethodName = GETTER_PREFIX + StringUtils.capitalize(names[i]);
                object = invoke(object, getterMethodName);
            } else {
                String setterMethodName = SETTER_PREFIX + StringUtils.capitalize(names[i]);
                Method method = getMethodByName(object.getClass(), setterMethodName);
                invoke(object, method, value);
            }
        }
    }

    /**
     * 调用getter方法
     */
    public static Object invoke(Object obj, String methodName) {
        return ReflectUtil.invoke(obj, methodName);
    }

    /**
     * 调用方法
     */
    public static Object invoke(Object obj, Method method, Object... args) {
        return ReflectUtil.invoke(obj, method, args);
    }

    /**
     * 根据方法名获取方法
     */
    public static Method getMethodByName(Class<?> clazz, String methodName) {
        return ReflectUtil.getMethodByName(clazz, methodName);
    }

    /**
     * 获取类的指定字段
     */
    public static Field getField(Class<?> clazz, String fieldName) {
        return ReflectUtil.getField(clazz, fieldName);
    }

    /**
     * 获取字段值
     */
    public static Object getFieldValue(Object obj, Field field) {
        return ReflectUtil.getFieldValue(obj, field);
    }

    /**
     * 获取字段值
     */
    public static Object getFieldValue(Object obj, String fieldName) {
        return ReflectUtil.getFieldValue(obj, fieldName);
    }

    /**
     * 设置字段值
     */
    public static void setFieldValue(Object obj, Field field, Object value) {
        ReflectUtil.setFieldValue(obj, field, value);
    }

    /**
     * 设置字段值（根据字段名）
     */
    public static void setFieldValue(Object obj, String fieldName, Object value) {
        Field field = getField(obj.getClass(), fieldName);
        if (field != null) {
            setFieldValue(obj, field, value);
        }
    }

    /**
     * 获取静态字段值
     */
    public static Object getStaticFieldValue(Field field) {
        if (field == null) {
            return null;
        }
        try {
            return field.get(null);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    /**
     * 调用方法
     */
    public static Object invokeMethod(Object obj, Method method, Object... args) {
        if (obj == null || method == null) {
            return null;
        }
        try {
            method.setAccessible(true);
            return method.invoke(obj, args);
        } catch (Exception e) {
            return null;
        }
    }
}
