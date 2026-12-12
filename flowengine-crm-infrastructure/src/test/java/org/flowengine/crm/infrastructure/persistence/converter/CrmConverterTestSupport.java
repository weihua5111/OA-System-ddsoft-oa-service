package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmTaskComment;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 转换器行为锁定测试的反射工具箱。
 *
 * <p>口径：按字段类型生成互不相同的非空样本值（String 带字段名盐值），
 * 保证「字段串线 / 漏拷贝」这类错误一定能在往返比对中暴露，而不是被相同的默认值掩盖。
 * targetIds / expenseIds 两个 jsonb 列在 PO 侧是 JSON 文本、领域侧是 List&lt;String&gt;，
 * 样本值取 hutool JSONUtil.toJsonStr 的紧凑输出格式，保证文本级往返相等。
 */
final class CrmConverterTestSupport {

    private CrmConverterTestSupport() {
    }

    /** 声明的全部实例字段（排除 static / synthetic，如 serialVersionUID 与 jacoco 插桩字段）。 */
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

    static void set(Object target, String fieldName, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object get(Object target, String fieldName) {
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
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
        String name = f.getName();
        if (t == String.class) {
            if (name.equals("targetIds") || name.equals("expenseIds")) {
                return "[\"1001\",\"1002\"]";
            }
            return name + "-v" + seq;
        }
        if (t == Long.class) {
            return 10_000L + seq;
        }
        if (t == Integer.class) {
            return seq;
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
        if (t == List.class) {
            String generic = f.getGenericType().getTypeName();
            if (generic.contains("java.lang.String")) {
                return new ArrayList<>(List.of("1001", "1002"));
            }
            if (generic.contains(FeCrmTaskComment.class.getName())) {
                // 仅出现在域侧 replyChildren（非持久化字段），填空列表即可锁定「往返后回默认值」
                return new ArrayList<FeCrmTaskComment>();
            }
        }
        throw new IllegalStateException("未支持的字段类型: " + t + " (" + name + ")，请扩展样本值生成器");
    }
}