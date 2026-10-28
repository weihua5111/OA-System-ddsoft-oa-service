package org.flowengine.crm.application.export;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * 导出筛选条件 → 模块 Query 的映射器。
 *
 * <p>20261026-chenweihua：前端把列表页当前的筛选条件原样送过来（契约里它就是一个自由对象），
 * 服务端要把它落到各模块的 Query 上。二十来个模块各写一遍映射就是二十来份必然分叉的代码，
 * 故按「Query 的属性名 = 前端的筛选键名」这一条规则统一反射映射：
 *
 * <ul>
 *   <li>键名与 Query 属性名一致时写入（keyword / status / ownerId / dateStart …）；</li>
 *   <li>类型不匹配或该模块没有这个筛选项时**忽略**，不报错 ——
 *       前端可能带 pageNum 这类分页参数，也可能带该模块并不支持的筛选项，
 *       忽略掉比整份导出失败要合理；</li>
 *   <li>字符串按目标类型转换（"3" → Integer 3、"2026-10-26" → LocalDate）。</li>
 * </ul>
 */
@Slf4j
public final class CrmExportQueryMapper {

    /** 日期时间格式：前端传的 "2026-10-26 12:00:00" */
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 日期格式：前端传的 "2026-10-26" */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private CrmExportQueryMapper() {
    }

    /**
     * 把前端传来的筛选条件映射成指定模块的 Query 对象。
     *
     * @param raw      前端传来的筛选条件（可为 null）
     * @param queryType 模块 Query 类型
     * @return 填好条件的 Query 实例（永不为 null）
     */
    public static <Q> Q map(Map<String, Object> raw, Class<Q> queryType) {
        Q query = newInstance(queryType);
        if (raw == null || raw.isEmpty()) {
            return query;
        }
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            apply(query, entry.getKey(), entry.getValue());
        }
        return query;
    }

    /** 反射构造 Query 实例 */
    private static <Q> Q newInstance(Class<Q> queryType) {
        try {
            return queryType.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new ServiceException("查询条件构造失败：" + queryType.getSimpleName());
        }
    }

    /** 写入单个筛选条件 */
    private static <Q> void apply(Q query, String key, Object value) {
        if (StringUtils.isBlank(key) || value == null) {
            return;
        }
        Method setter = findSetter(query.getClass(), key);
        if (setter == null) {
            // 前端可能带 pageNum / pageSize 这类分页参数，或该模块没有这个筛选项 —— 忽略即可
            log.debug("[CMR·导出] 忽略未识别的筛选条件 key={} type={}", key, query.getClass().getSimpleName());
            return;
        }
        Object converted = convert(value, setter.getParameterTypes()[0]);
        if (converted == null) {
            log.debug("[CMR·导出] 筛选条件类型不匹配，跳过 key={} value={}", key, value);
            return;
        }
        try {
            setter.invoke(query, converted);
        } catch (IllegalAccessException | InvocationTargetException e) {
            log.warn("[CMR·导出] 写入筛选条件失败 key={} type={}", key, query.getClass().getSimpleName(), e);
        }
    }

    /** 按属性名找 setter */
    private static Method findSetter(Class<?> type, String key) {
        String setterName = "set" + key.substring(0, 1).toUpperCase(Locale.ROOT) + key.substring(1);
        for (Method method : type.getMethods()) {
            if (method.getParameterCount() == 1 && setterName.equals(method.getName())) {
                return method;
            }
        }
        return null;
    }

    /** 值转换成 setter 需要的类型；转不了返回 null（调用方跳过该条件） */
    private static Object convert(Object value, Class<?> target) {
        if (target.isInstance(value)) {
            return value;
        }
        if (target == String.class) {
            return String.valueOf(value);
        }
        if (value instanceof String text) {
            return convertText(text.trim(), target);
        }
        if (value instanceof Number number) {
            return convertNumber(number, target);
        }
        if (value instanceof Boolean flag) {
            if (target == Boolean.class || target == boolean.class) {
                return flag;
            }
        }
        return null;
    }

    /** 字符串 → 目标类型 */
    private static Object convertText(String text, Class<?> target) {
        if (text.isEmpty()) {
            return null;
        }
        try {
            if (target == Long.class || target == long.class) {
                return Long.valueOf(text);
            }
            if (target == Integer.class || target == int.class) {
                return Integer.valueOf(text);
            }
            if (target == Short.class || target == short.class) {
                return Short.valueOf(text);
            }
            if (target == Double.class || target == double.class) {
                return Double.valueOf(text);
            }
            if (target == Float.class || target == float.class) {
                return Float.valueOf(text);
            }
            if (target == BigDecimal.class) {
                return new BigDecimal(text);
            }
            if (target == Boolean.class || target == boolean.class) {
                return parseBoolean(text);
            }
            if (target == LocalDate.class) {
                return parseDate(text);
            }
            if (target == LocalDateTime.class) {
                return parseDateTime(text);
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }

    /** 数字 → 目标类型 */
    private static Object convertNumber(Number number, Class<?> target) {
        if (target == Long.class || target == long.class) {
            return number.longValue();
        }
        if (target == Integer.class || target == int.class) {
            return number.intValue();
        }
        if (target == Short.class || target == short.class) {
            return number.shortValue();
        }
        if (target == Double.class || target == double.class) {
            return number.doubleValue();
        }
        if (target == Float.class || target == float.class) {
            return number.floatValue();
        }
        if (target == BigDecimal.class) {
            return new BigDecimal(number.toString());
        }
        return null;
    }

    /** 布尔值解析：前端可能传 true/false，也可能传 1/0 */
    private static Boolean parseBoolean(String text) {
        if ("true".equalsIgnoreCase(text) || "1".equals(text)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(text) || "0".equals(text)) {
            return Boolean.FALSE;
        }
        return null;
    }

    /** 日期解析：先按 ISO，再按 yyyy-MM-dd */
    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text);
        } catch (RuntimeException e) {
            return LocalDate.parse(text, DATE);
        }
    }

    /** 日期时间解析：先按 ISO，再按 yyyy-MM-dd HH:mm:ss，最后按纯日期补零点 */
    private static LocalDateTime parseDateTime(String text) {
        try {
            return LocalDateTime.parse(text);
        } catch (RuntimeException e) {
            // 落到下面的固定格式解析
        }
        try {
            return LocalDateTime.parse(text, DATE_TIME);
        } catch (RuntimeException e) {
            // 落到下面的纯日期解析
        }
        return parseDate(text).atStartOfDay();
    }
}
