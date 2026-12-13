package org.flowengine.infrastructure.studio.persistence.converter;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * M4 studio 转换器往返等价测试的反射工具箱（照 HrH1ConverterTestSupport 口径）。
 * 按字段类型生成互不相同的非空样本值（String 带字段名盐值），
 * 保证「字段串线 / 漏拷贝」一定能在往返比对中暴露，而不是被相同的默认值掩盖。
 */
final class StudioConverterTestSupport {

    private StudioConverterTestSupport() {
    }

    /** 声明的全部实例字段（排除 static / synthetic，如 serialVersionUID 与插桩字段）。 */
    static List<Field> instanceFields(Class<?> type) {
        List<Field> out = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                f.setAccessible(true);
                out.add(f);
            }
        }
        return out;
    }

    static Object get(Field f, Object target) {
        try {
            return f.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 给对象的所有实例字段填互不相同的样本值。 */
    static void fillAllFields(Object target) {
        int seq = 0;
        for (Field f : instanceFields(target.getClass())) {
            seq++;
            try {
                f.set(target, sampleValue(f, seq));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    static Object sampleValue(Field f, int seq) {
        Class<?> t = f.getType();
        if (t == String.class) {
            return f.getName() + "-v" + seq;
        }
        if (t == Long.class) {
            return 10_000L + seq;
        }
        if (t == Integer.class) {
            return seq;
        }
        if (t == Boolean.class) {
            return seq % 2 == 0;
        }
        if (t == BigDecimal.class) {
            return new BigDecimal(seq + ".25");
        }
        if (t == LocalDateTime.class) {
            return LocalDateTime.of(2026, 1, 1, 8, 0).plusMinutes(seq);
        }
        if (t == LocalDate.class) {
            return LocalDate.of(2026, 1, 1).plusDays(seq);
        }
        throw new IllegalStateException("未支持的字段类型: " + t + " (" + f.getName() + ")，请扩展样本值生成器");
    }
}
