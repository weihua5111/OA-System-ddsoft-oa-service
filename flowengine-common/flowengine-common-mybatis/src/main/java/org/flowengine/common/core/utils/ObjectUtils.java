package org.flowengine.common.core.utils;

import cn.hutool.core.util.ObjectUtil;

import java.util.function.Function;

/**
 * 对象工具类（ruoyi-common-mybatis 内部桩）
 *
 * @author 陈伟华
 */
public class ObjectUtils {

    private ObjectUtils() {
    }

    public static <T, E> E notNullGetter(T obj, Function<T, E> func) {
        if (ObjectUtil.isNotNull(obj) && ObjectUtil.isNotNull(func)) {
            return func.apply(obj);
        }
        return null;
    }

    public static <T, E> E notNullGetter(T obj, Function<T, E> func, E defaultValue) {
        if (ObjectUtil.isNotNull(obj) && ObjectUtil.isNotNull(func)) {
            return func.apply(obj);
        }
        return defaultValue;
    }

    public static <T> T notNull(T obj, T defaultValue) {
        if (ObjectUtil.isNotNull(obj)) {
            return obj;
        }
        return defaultValue;
    }
}
