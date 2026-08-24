package org.flowengine.common.core.utils;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.DesensitizedUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * MapStruct工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class MapstructUtils {

    /**
     * 将对象转换为目标类型
     */
    public static <S, D> D convert(S source, Class<D> targetClass) {
        if (source == null) {
            return null;
        }
        try {
            D target = targetClass.getDeclaredConstructor().newInstance();
            copyProperties(source, target);
            return target;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 将对象属性复制到已存在的目标对象
     */
    public static <S, D> D convert(S source, D target) {
        if (source == null || target == null) {
            return target;
        }
        copyProperties(source, target);
        return target;
    }

    /**
     * 将对象列表转换为目标类型列表
     */
    public static <S, D> List<D> convert(List<S> sourceList, Class<D> targetClass) {
        if (sourceList == null || sourceList.isEmpty()) {
            return List.of();
        }
        return sourceList.stream()
            .map(source -> convert(source, targetClass))
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    /**
     * 复制属性
     */
    private static <S, D> void copyProperties(S source, D target) {
        if (source == null || target == null) {
            return;
        }
        Class<?> sourceClass = source.getClass();
        Class<?> targetClass = target.getClass();

        for (Field sourceField : sourceClass.getDeclaredFields()) {
            if (Modifier.isStatic(sourceField.getModifiers())) {
                continue;
            }
            sourceField.setAccessible(true);
            try {
                Object value = sourceField.get(source);
                Field targetField = getField(targetClass, sourceField.getName());
                if (targetField != null && !Modifier.isStatic(targetField.getModifiers())) {
                    targetField.setAccessible(true);
                    targetField.set(target, value);
                }
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    /**
     * 获取字段
     */
    private static Field getField(Class<?> clazz, String fieldName) {
        while (clazz != null && clazz != Object.class) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        return null;
    }

    /**
     * 判断对象是否为null
     */
    public static boolean isNotNull(Object obj) {
        return obj != null;
    }

    /**
     * 判断对象是否为null
     */
    public static boolean isNull(Object obj) {
        return obj == null;
    }

    /**
     * 判断两个对象是否相等
     */
    public static boolean equals(Object obj1, Object obj2) {
        if (obj1 == null && obj2 == null) {
            return true;
        }
        if (obj1 == null || obj2 == null) {
            return false;
        }
        return obj1.equals(obj2);
    }

    /**
     * 获取对象的类
     */
    public static Class<?> getClass(Object obj) {
        return obj == null ? null : obj.getClass();
    }

    /**
     * 将对象转换为字符串
     */
    public static String toString(Object obj) {
        return obj == null ? null : obj.toString();
    }

    /**
     * 将对象转换为字符串（带默认值）
     */
    public static String toStringSafe(Object obj, String defaultStr) {
        return obj == null ? defaultStr : obj.toString();
    }

    /**
     * 将对象转换为整数
     */
    public static Integer toInt(Object obj) {
        return toInt(obj, null);
    }

    /**
     * 将对象转换为整数（带默认值）
     */
    public static Integer toInt(Object obj, Integer defaultVal) {
        if (obj == null) {
            return defaultVal;
        }
        if (obj instanceof Number) {
            return ((Number) obj).intValue();
        }
        try {
            return Integer.parseInt(obj.toString());
        } catch (Exception e) {
            return defaultVal;
        }
    }

    /**
     * 将对象转换为长整数
     */
    public static Long toLong(Object obj) {
        return toLong(obj, null);
    }

    /**
     * 将对象转换为长整数（带默认值）
     */
    public static Long toLong(Object obj, Long defaultVal) {
        if (obj == null) {
            return defaultVal;
        }
        if (obj instanceof Number) {
            return ((Number) obj).longValue();
        }
        try {
            return Long.parseLong(obj.toString());
        } catch (Exception e) {
            return defaultVal;
        }
    }

    /**
     * 集合过滤
     */
    @SuppressWarnings("unchecked")
    public static <T> T[] filter(T[] array, UnaryOperator<T> editor) {
        if (array == null || array.length == 0) {
            return array;
        }
        return Arrays.stream(array).map(editor).filter(Objects::nonNull).toArray(size -> Arrays.copyOf(array, size));
    }
}
